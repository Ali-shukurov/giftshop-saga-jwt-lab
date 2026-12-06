package az.khazar.giftshop.order.choreography;

import az.khazar.giftshop.order.choreography.Events.OrderCreated;
import az.khazar.giftshop.order.domain.Order;
import az.khazar.giftshop.order.domain.OrderRepository;
import az.khazar.giftshop.order.dto.CreateOrderRequest;
import az.khazar.giftshop.order.dto.OrderResponse;
import az.khazar.giftshop.order.saga.OrderPlacer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/** Start of the choreography: save the order and publish OrderCreated. Nobody "runs" the flow. */
@Service
@ConditionalOnProperty(name = "app.saga.mode", havingValue = "choreography")
public class ChoreographyOrderPlacer implements OrderPlacer {

    private static final Logger log = LoggerFactory.getLogger(ChoreographyOrderPlacer.class);
    private final OrderRepository orders;
    private final ApplicationEventPublisher publisher;

    public ChoreographyOrderPlacer(OrderRepository orders, ApplicationEventPublisher publisher) {
        this.orders = orders;
        this.publisher = publisher;
    }

    @Override
    public OrderResponse place(CreateOrderRequest request, String customer) {
        Order order = orders.save(new Order(customer, request.customerEmail(), request.amount()));
        log.info("Order {}: created as PENDING, publishing OrderCreated", order.getId());
        publisher.publishEvent(new OrderCreated(order.getId()));   // listeners run synchronously
        return OrderResponse.from(orders.findById(order.getId()).orElseThrow());
    }
}
