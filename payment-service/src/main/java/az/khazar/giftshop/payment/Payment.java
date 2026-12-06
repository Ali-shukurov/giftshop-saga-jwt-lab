package az.khazar.giftshop.payment;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payment")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The order id is our idempotency key: one order can have only one payment. */
    @Column(unique = true, nullable = false)
    private Long orderId;

    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status;

    private Instant createdAt = Instant.now();

    /** Who paid - taken from the validated JWT (Task 9). */
    private String payer;

    protected Payment() {}

    public Payment(Long orderId, BigDecimal amount, String payer) {
        this.orderId = orderId;
        this.amount = amount;
        this.payer = payer;
        this.status = PaymentStatus.CHARGED;
    }

    public void markRefunded() { this.status = PaymentStatus.REFUNDED; }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public BigDecimal getAmount() { return amount; }
    public PaymentStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public String getPayer() { return payer; }
}
