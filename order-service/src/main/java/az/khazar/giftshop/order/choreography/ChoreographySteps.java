package az.khazar.giftshop.order.choreography;

import az.khazar.giftshop.order.choreography.Events.*;
import az.khazar.giftshop.order.client.NotificationClient;
import az.khazar.giftshop.order.client.PaymentClient;
import az.khazar.giftshop.order.client.PaymentResult;
import az.khazar.giftshop.order.domain.Order;
import az.khazar.giftshop.order.domain.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

/** Each listener is one step. It reacts to one event and publishes the next one. */
@Component
@ConditionalOnProperty(name = "app.saga.mode", havingValue = "choreography")
public class ChoreographySteps {

    private static final Logger log = LoggerFactory.getLogger(ChoreographySteps.class);

    private final OrderRepository orders;
    private final PaymentClient paymentClient;
    private final NotificationClient notificationClient;
    private final ApplicationEventPublisher publisher;

    public ChoreographySteps(OrderRepository orders, PaymentClient paymentClient,
                             NotificationClient notificationClient, ApplicationEventPublisher publisher) {
        this.orders = orders;
        this.paymentClient = paymentClient;
        this.notificationClient = notificationClient;
        this.publisher = publisher;
    }

    // ---- payment step ----
    @EventListener
    public void onOrderCreated(OrderCreated e) {
        Order order = orders.findById(e.orderId()).orElseThrow();
        PaymentResult payment;
        try {
            payment = paymentClient.charge(order.getId(), order.getAmount());
        } catch (ResourceAccessException timeout) {
            log.warn("Order {}: payment timed out, retrying once", order.getId());
            sleep(1000);
            try {
                payment = paymentClient.charge(order.getId(), order.getAmount());
            } catch (RestClientException again) {
                try { paymentClient.refundByOrder(order.getId()); } catch (RestClientException ignored) { }
                publisher.publishEvent(new PaymentFailed(order.getId(), "Payment failed"));
                return;
            }
        } catch (RestClientException ex) {
            publisher.publishEvent(new PaymentFailed(order.getId(), "Payment failed"));
            return;
        }
        log.info("Order {}: payment charged, id {}", order.getId(), payment.paymentId());
        publisher.publishEvent(new PaymentCompleted(order.getId(), payment.paymentId()));
    }

    // ---- notification step ----
    @EventListener
    public void onPaymentCompleted(PaymentCompleted e) {
        Order order = orders.findById(e.orderId()).orElseThrow();
        order.markPaid(e.paymentId());
        order = orders.save(order);
        try {
            notificationClient.sendCode(order.getId(), order.getCustomerEmail());
            publisher.publishEvent(new CodeSent(order.getId()));
        } catch (RestClientException ex) {
            log.warn("Order {}: sending the code failed ({})", order.getId(), ex.getMessage());
            publisher.publishEvent(new CodeFailed(order.getId(), e.paymentId()));
        }
    }

    // ---- order reacts to the outcome ----
    @EventListener
    public void onCodeSent(CodeSent e) {
        Order order = orders.findById(e.orderId()).orElseThrow();
        order.complete();
        orders.save(order);
        log.info("Order {}: COMPLETED", e.orderId());
    }

    @EventListener
    public void onPaymentFailed(PaymentFailed e) {
        cancel(e.orderId(), e.reason());
    }

    @EventListener
    public void onCodeFailed(CodeFailed e) {
        try {
            paymentClient.refund(e.paymentId());     // compensation C2
            log.info("Order {}: payment {} refunded", e.orderId(), e.paymentId());
        } catch (RestClientException ex) {
            log.error("Order {}: REFUND FAILED for payment {}: {}", e.orderId(), e.paymentId(), ex.getMessage());
        }
        cancel(e.orderId(), "Gift card code could not be sent");   // compensation C1
    }

    private void cancel(Long orderId, String reason) {
        Order order = orders.findById(orderId).orElseThrow();
        order.cancel(reason);
        orders.save(order);
        log.info("Order {}: CANCELLED ({})", orderId, reason);
    }

    private void sleep(long millis) {
        try { Thread.sleep(millis); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
    }
}
