package az.khazar.giftshop.payment;

public record PaymentResponse(Long paymentId, PaymentStatus status) {
    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getStatus());
    }
}
