package az.khazar.giftshop.order.choreography;

/** Events of the choreographed version (bonus Task 10). */
public final class Events {
    private Events() {}

    public record OrderCreated(Long orderId) {}
    public record PaymentCompleted(Long orderId, Long paymentId) {}
    public record PaymentFailed(Long orderId, String reason) {}
    public record CodeSent(Long orderId) {}
    public record CodeFailed(Long orderId, Long paymentId) {}
}
