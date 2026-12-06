package az.khazar.giftshop.notification;

import jakarta.persistence.*;
import java.time.Instant;

/** One sent gift card code. The order id is the idempotency key (unique). */
@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private Long orderId;

    private String email;
    private String code;
    private Instant createdAt = Instant.now();

    protected Notification() {}

    public Notification(Long orderId, String email, String code) {
        this.orderId = orderId;
        this.email = email;
        this.code = code;
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public String getEmail() { return email; }
    public String getCode() { return code; }
    public Instant getCreatedAt() { return createdAt; }
}
