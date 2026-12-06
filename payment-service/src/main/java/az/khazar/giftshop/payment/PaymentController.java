package az.khazar.giftshop.payment;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse charge(@Valid @RequestBody ChargeRequest request, Authentication auth) {
        // the payer comes from the validated token, never from the body
        return PaymentResponse.from(service.charge(request.orderId(), request.amount(), auth.getName()));
    }

    @PostMapping("/{id}/refund")
    public PaymentResponse refund(@PathVariable Long id) {
        return PaymentResponse.from(service.refund(id));
    }

    @PostMapping("/by-order/{orderId}/refund")
    public void refundByOrder(@PathVariable Long orderId) {
        service.refundByOrder(orderId);
    }
}
