package az.khazar.giftshop.order.dto;

import az.khazar.giftshop.order.domain.Order;
import az.khazar.giftshop.order.domain.OrderStatus;
import java.math.BigDecimal;

public record OrderResponse(Long id, BigDecimal amount, OrderStatus status, String failureReason) {
    public static OrderResponse from(Order o) {
        return new OrderResponse(o.getId(), o.getAmount(), o.getStatus(), o.getFailureReason());
    }
}
