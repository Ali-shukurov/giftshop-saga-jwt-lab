package az.khazar.giftshop.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final BigDecimal DECLINE_LIMIT = BigDecimal.valueOf(1000);
    private static final BigDecimal SLOW_AMOUNT = BigDecimal.valueOf(777);

    private final PaymentRepository repository;

    public PaymentService(PaymentRepository repository) {
        this.repository = repository;
    }

    /**
     * Idempotent charge. NOT @Transactional on purpose: the payment must be committed
     * before the slow part (Subtask 6.1), so that a retry can already see it.
     */
    public Payment charge(Long orderId, BigDecimal amount, String payer) {
        // Subtask 1.3: look for an existing payment first
        var existing = repository.findByOrderId(orderId);
        if (existing.isPresent()) {
            log.info("Order {}: payment {} already exists, returning it (idempotent)",
                    orderId, existing.get().getId());
            return existing.get();
        }
        // Subtask 1.2: test rule - amounts above 1000 are declined
        if (amount.compareTo(DECLINE_LIMIT) > 0) {
            log.warn("Order {}: payment of {} declined", orderId, amount);
            throw new PaymentDeclinedException("Payment declined: amount " + amount + " is above the limit");
        }
        Payment saved;
        try {
            saved = repository.save(new Payment(orderId, amount, payer));
        } catch (DataIntegrityViolationException e) {
            // parallel request for the same order: unique constraint on order_id protects us
            return repository.findByOrderId(orderId).orElseThrow(() -> e);
        }
        log.info("Order {}: charged {} (payment {}, payer {})", orderId, amount, saved.getId(), payer);

        // Subtask 6.1: simulate a slow payment provider AFTER the payment is saved
        if (amount.compareTo(SLOW_AMOUNT) == 0) {
            log.info("Order {}: amount 777 -> sleeping 3 seconds", orderId);
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return saved;
    }

    /** Subtask 1.4: refund. Refunding twice does nothing. */
    @Transactional
    public Payment refund(Long paymentId) {
        Payment p = repository.findById(paymentId).orElseThrow(() -> new PaymentNotFoundException(paymentId));
        doRefund(p);
        return p;
    }

    /** Refund by order id - used by the saga "to be safe" after a failed retry. Never fails. */
    @Transactional
    public void refundByOrder(Long orderId) {
        repository.findByOrderId(orderId).ifPresentOrElse(this::doRefund,
                () -> log.info("Order {}: no payment to refund", orderId));
    }

    private void doRefund(Payment p) {
        if (p.getStatus() == PaymentStatus.REFUNDED) {
            log.info("Payment {} is already refunded, nothing to do", p.getId());
            return;
        }
        p.markRefunded();
        log.info("Payment {} refunded", p.getId());
    }
}
