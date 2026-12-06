package az.khazar.giftshop.order.saga;

import az.khazar.giftshop.order.client.NotificationClient;
import az.khazar.giftshop.order.client.PaymentClient;
import az.khazar.giftshop.order.client.PaymentResult;
import az.khazar.giftshop.order.domain.Order;
import az.khazar.giftshop.order.domain.OrderRepository;
import az.khazar.giftshop.order.dto.CreateOrderRequest;
import az.khazar.giftshop.order.dto.OrderResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

/**
 * Orchestrated saga: T1 save PENDING -> T2 charge -> T3 send code.
 * Compensations: C2 refund, C1 cancel (run in reverse order).
 *
 * NO @Transactional here: a database transaction must never stay open while we wait
 * for HTTP calls to other services (Module 3, Chapter 6). Every repository.save()
 * is its own short local transaction.
 */
@Service
@ConditionalOnProperty(name = "app.saga.mode", havingValue = "orchestration", matchIfMissing = true)
public class PlaceOrderSaga implements OrderPlacer {

    private static final Logger log = LoggerFactory.getLogger(PlaceOrderSaga.class);

    private final OrderRepository orders;
    private final PaymentClient paymentClient;
    private final NotificationClient notificationClient;

    public PlaceOrderSaga(OrderRepository orders, PaymentClient paymentClient, NotificationClient notificationClient) {
        this.orders = orders;
        this.paymentClient = paymentClient;
        this.notificationClient = notificationClient;
    }

    @Override
    public OrderResponse place(CreateOrderRequest request, String customer) {
        return run(request, customer);
    }

    public OrderResponse run(CreateOrderRequest request, String customer) {
        // T1: save as PENDING
        Order order = orders.save(new Order(customer, request.customerEmail(), request.amount()));
        Long id = order.getId();
        log.info("Order {}: created as PENDING (customer {}, amount {})", id, customer, order.getAmount());

        // T2: charge the payment
        PaymentResult payment;
        try {
            payment = paymentClient.charge(id, order.getAmount());
        } catch (ResourceAccessException e) {
            // Timeout or connection problem: we do NOT know if the payment was made.
            // Ask again with the same order id (payment-service is idempotent) - Subtask 6.2
            log.warn("Order {}: payment call timed out / unreachable ({}), retrying once in 1 second", id, e.getMessage());
            sleep(1500);
            try {
                payment = paymentClient.charge(id, order.getAmount());
                log.info("Order {}: retry succeeded, payment {}", id, payment.paymentId());
            } catch (RestClientException e2) {
                log.error("Order {}: retry failed too ({}), cancelling and refunding to be safe", id, e2.getMessage());
                safeRefundByOrder(id);
                return cancel(order, "Payment failed");
            }
        } catch (RestClientException e) {
            // e.g. 422 declined
            log.warn("Order {}: payment failed ({})", id, e.getMessage());
            return cancel(order, "Payment failed");   // C1
        }
        order.markPaid(payment.paymentId());
        order = orders.save(order);
        log.info("Order {}: payment charged, id {} -> PAID", id, payment.paymentId());

        // T3: send the gift card code. This step is the pivot - if it fails we compensate.
        try {
            notificationClient.sendCode(id, order.getCustomerEmail());
            log.info("Order {}: gift card code sent to {}", id, order.getCustomerEmail());
        } catch (RestClientException e) {
            log.warn("Order {}: sending the code failed ({}), compensating", id, e.getMessage());
            try {
                paymentClient.refund(payment.paymentId());           // C2 first ...
                log.info("Order {}: payment {} refunded (C2)", id, payment.paymentId());
            } catch (RestClientException refundError) {
                log.error("Order {}: REFUND FAILED for payment {} - needs manual action: {}",
                        id, payment.paymentId(), refundError.getMessage());
            }
            return cancel(order, "Gift card code could not be sent");  // ... then C1
        }

        order.complete();
        order = orders.save(order);
        log.info("Order {}: COMPLETED", id);
        return OrderResponse.from(order);
    }

    private OrderResponse cancel(Order order, String reason) {
        order.cancel(reason);
        order = orders.save(order);
        log.info("Order {}: CANCELLED ({})", order.getId(), reason);
        return OrderResponse.from(order);
    }

    private void safeRefundByOrder(Long orderId) {
        try {
            paymentClient.refundByOrder(orderId);
        } catch (RestClientException e) {
            log.error("Order {}: refund-by-order failed: {}", orderId, e.getMessage());
        }
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
