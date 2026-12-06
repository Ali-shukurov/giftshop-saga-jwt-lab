package az.khazar.giftshop.order.saga;

import az.khazar.giftshop.order.dto.CreateOrderRequest;
import az.khazar.giftshop.order.dto.OrderResponse;

/** Two implementations: orchestration (PlaceOrderSaga) and choreography (bonus). */
public interface OrderPlacer {
    OrderResponse place(CreateOrderRequest request, String customer);
}
