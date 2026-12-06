package az.khazar.giftshop.notification;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> send(@Valid @RequestBody SendCodeRequest request) {
        Notification n = service.send(request.orderId(), request.email());
        return Map.of("orderId", n.getOrderId(), "code", n.getCode());
    }
}
