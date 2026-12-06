package az.khazar.giftshop.order.web;

import az.khazar.giftshop.order.domain.Order;
import az.khazar.giftshop.order.domain.OrderRepository;
import az.khazar.giftshop.order.dto.CreateOrderRequest;
import az.khazar.giftshop.order.dto.OrderResponse;
import az.khazar.giftshop.order.saga.OrderPlacer;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderPlacer placer;
    private final OrderRepository orders;

    public OrderController(OrderPlacer placer, OrderRepository orders) {
        this.placer = placer;
        this.orders = orders;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@Valid @RequestBody CreateOrderRequest request, Authentication auth) {
        // the owner is the logged-in user from the token, never a value from the body
        return placer.place(request, auth.getName());
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable Long id, Authentication auth) {
        Order order = orders.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        boolean owner = order.getCustomer().equals(auth.getName());
        if (!owner && !admin) {
            throw new AccessDeniedException("You are not allowed to see this order");   // -> 403
        }
        return OrderResponse.from(order);
    }
}
