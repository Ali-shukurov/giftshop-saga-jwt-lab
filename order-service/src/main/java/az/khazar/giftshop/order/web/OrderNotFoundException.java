package az.khazar.giftshop.order.web;

public class OrderNotFoundException extends RuntimeException {
    public OrderNotFoundException(Long id) { super("Order " + id + " not found"); }
}
