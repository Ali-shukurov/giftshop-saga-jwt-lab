package az.khazar.giftshop.order.web;

import az.khazar.giftshop.order.client.PaymentClient;
import az.khazar.giftshop.order.domain.Order;
import az.khazar.giftshop.order.domain.OrderRepository;
import az.khazar.giftshop.order.dto.OrderResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/orders")
public class AdminController {

    private static final Logger log = LoggerFactory.getLogger(AdminController.class);
    private final OrderRepository orders;
    private final PaymentClient paymentClient;

    public AdminController(OrderRepository orders, PaymentClient paymentClient) {
        this.orders = orders;
        this.paymentClient = paymentClient;
    }

    /** Protected by the URL rule /api/admin/** in SecurityConfig. */
    @GetMapping
    public List<OrderResponse> list() {
        return orders.findAll().stream().map(OrderResponse::from).toList();
    }

    /** Protected by the method rule (and also by the URL rule). */
    @PostMapping("/{id}/refund")
    @PreAuthorize("hasRole('ADMIN')")
    public OrderResponse refund(@PathVariable Long id) {
        Order order = orders.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
        if (order.getPaymentId() == null) {
            throw new IllegalStateException("Order " + id + " has no payment to refund");
        }
        paymentClient.refund(order.getPaymentId());   // refund is idempotent in payment-service
        order.cancel("Refunded by admin");
        order = orders.save(order);
        log.info("Order {}: manually refunded by admin", id);
        return OrderResponse.from(order);
    }
}
