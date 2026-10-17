package elec5619_lab07_group02.bookStore.model;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;

/** Automatic recovery for duplicate or late payments; no public refund endpoint. */
@Entity
@Table(name = "payment_refunds")
@DynamicUpdate
public class PaymentRefund {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attempt_id", nullable = false)
    private PaymentAttempt attempt;

    @Column(name = "session_id", nullable = false, unique = true)
    private String sessionId;

    @Column(name = "payment_intent_id", nullable = false, unique = true)
    private String paymentIntentId;

    @Column(name = "amount_cents", nullable = false)
    private long amountCents;

    @Column(nullable = false, length = 80)
    private String reason;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "stripe_refund_id", unique = true)
    private String stripeRefundId;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    protected PaymentRefund() {
        // Required by JPA.
    }

    public UUID getId() {
        return id;
    }

    public PaymentAttempt getAttempt() {
        return attempt;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getPaymentIntentId() {
        return paymentIntentId;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public String getReason() {
        return reason;
    }

    public String getStatus() {
        return status;
    }

    public String getStripeRefundId() {
        return stripeRefundId;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getLastError() {
        return lastError;
    }

    public void claim(Instant now) {
        status = "PROCESSING";
        attempts++;
        nextAttemptAt = now.plusSeconds(300);
    }

    public void finish(String providerId, String status) {
        stripeRefundId = providerId;
        this.status = status;
        lastError = null;
    }

    public void fail(Instant now) {
        status = attempts >= 12 ? "REVIEW" : "REQUESTED";
        lastError = "Stripe refund requires retry or investigation";
        nextAttemptAt = now.plusSeconds(300);
    }
}
