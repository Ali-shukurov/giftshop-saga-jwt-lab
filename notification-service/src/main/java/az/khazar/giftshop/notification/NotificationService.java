package az.khazar.giftshop.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final SecureRandom random = new SecureRandom();
    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    public Notification send(Long orderId, String email) {
        // Subtask 2.2: simulated broken mail server. Nothing is saved.
        if (email.toLowerCase().endsWith("@fail.test")) {
            log.warn("Order {}: mail server is down for {}", orderId, email);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Mail server unavailable");
        }
        // Subtask 2.1: idempotent - same order id returns the same code.
        var existing = repository.findByOrderId(orderId);
        if (existing.isPresent()) {
            log.info("Order {}: code already sent, returning the same code", orderId);
            return existing.get();
        }
        String code = "GIFT-" + part() + "-" + part();
        try {
            Notification saved = repository.save(new Notification(orderId, email, code));
            log.info("Code {} sent to {}", code, email);
            return saved;
        } catch (DataIntegrityViolationException e) {
            // two parallel requests for the same order: the unique constraint protects us
            return repository.findByOrderId(orderId).orElseThrow(() -> e);
        }
    }

    private String part() {
        StringBuilder sb = new StringBuilder(4);
        for (int i = 0; i < 4; i++) sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return sb.toString();
    }
}
