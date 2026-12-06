package az.khazar.giftshop.order.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Username of the owner - taken from the JWT, never from the request body (Subtask 8.1). */
    private String customer;

    private String customerEmail;
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    private Long paymentId;
    private String failureReason;
    private Instant updatedAt;

    protected Order() {}

    public Order(String customer, String customerEmail, BigDecimal amount) {
        this.customer = customer;
        this.customerEmail = customerEmail;
        this.amount = amount;
        this.status = OrderStatus.PENDING;
        this.updatedAt = Instant.now();
    }

    // ---- state transitions (Module 3, Chapter 6) ----

    public void markPaid(Long paymentId) {
        if (status != OrderStatus.PENDING) {
            throw new IllegalStateException("Order " + id + " cannot be paid in status " + status);
        }
        this.paymentId = paymentId;
        this.status = OrderStatus.PAID;
        touch();
    }

    public void complete() {
        if (status != OrderStatus.PAID) {
            throw new IllegalStateException("Order " + id + " cannot be completed in status " + status);
        }
        this.status = OrderStatus.COMPLETED;
        touch();
    }

    /** Compensation C1. Cancelling twice is harmless. */
    public void cancel(String reason) {
        if (status == OrderStatus.CANCELLED) {
            return;
        }
        this.status = OrderStatus.CANCELLED;
        this.failureReason = reason;
        touch();
    }

    private void touch() { this.updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public String getCustomer() { return customer; }
    public String getCustomerEmail() { return customerEmail; }
    public BigDecimal getAmount() { return amount; }
    public OrderStatus getStatus() { return status; }
    public Long getPaymentId() { return paymentId; }
    public String getFailureReason() { return failureReason; }
    public Instant getUpdatedAt() { return updatedAt; }
}
