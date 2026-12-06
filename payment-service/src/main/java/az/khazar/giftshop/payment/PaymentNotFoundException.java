package az.khazar.giftshop.payment;

public class PaymentNotFoundException extends RuntimeException {
    public PaymentNotFoundException(Long id) { super("Payment " + id + " not found"); }
}
