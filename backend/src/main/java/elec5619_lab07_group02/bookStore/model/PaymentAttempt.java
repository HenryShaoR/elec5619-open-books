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

/** Durable Checkout attempt; public payment details remain on Orders. */
@Entity
@Table(name = "payment_attempts")
@DynamicUpdate
public class PaymentAttempt {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private Orders order;

    @Column(nullable = false, length = 24)
    private String status;

    @Column(name = "amount_cents", nullable = false)
    private long amountCents;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private boolean livemode;

    @Column(name = "idempotency_key", nullable = false, length = 128, unique = true)
    private String idempotencyKey;

    @Column(name = "session_id", unique = true)
    private String sessionId;

    @Column(name = "payment_intent_id", unique = true)
    private String paymentIntentId;

    @Column(name = "checkout_url", columnDefinition = "text")
    private String checkoutUrl;

    @Column(name = "success_url", nullable = false, columnDefinition = "text")
    private String successUrl;

    @Column(name = "cancel_url", nullable = false, columnDefinition = "text")
    private String cancelUrl;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "next_check_at", nullable = false)
    private Instant nextCheckAt;

    @Column(name = "next_status_refresh_at", nullable = false)
    private Instant nextStatusRefreshAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    protected PaymentAttempt() {
        // Required by JPA.
    }

    public PaymentAttempt(UUID id, Orders order, boolean live, String successUrl,
            String cancelUrl, Instant expiresAt, Instant now) {
        this.id = id;
        this.order = order;
        this.status = "CREATING";
        this.amountCents = order.getAmount();
        this.currency = order.getCurrency();
        this.livemode = live;
        this.idempotencyKey = "checkout-" + id;
        this.successUrl = successUrl;
        this.cancelUrl = cancelUrl;
        this.expiresAt = expiresAt;
        this.createdAt = now;
        this.nextCheckAt = now.plusSeconds(120);
        this.nextStatusRefreshAt = now;
    }

    public UUID getId() {
        return id;
    }

    public Orders getOrder() {
        return order;
    }

    public String getStatus() {
        return status;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public String getCurrency() {
        return currency;
    }

    public boolean getLivemode() {
        return livemode;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getPaymentIntentId() {
        return paymentIntentId;
    }

    public String getCheckoutUrl() {
        return checkoutUrl;
    }

    public String getSuccessUrl() {
        return successUrl;
    }

    public String getCancelUrl() {
        return cancelUrl;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getNextCheckAt() {
        return nextCheckAt;
    }

    public Instant getNextStatusRefreshAt() {
        return nextStatusRefreshAt;
    }

    public String getLastError() {
        return lastError;
    }

    public void attach(String sessionId, String intentId, String url) {
        this.sessionId = sessionId;
        if (paymentIntentId == null) {
            paymentIntentId = intentId;
        }
        if (url != null) {
            checkoutUrl = url;
        }
        if ("CREATING".equals(status)) {
            status = "OPEN";
        }
        lastError = null;
    }

    public void changeState(String status, String error) {
        this.status = status;
        this.lastError = error;
    }

    public void markPaid(String intentId) {
        paymentIntentId = intentId;
        changeState("SUCCEEDED", null);
    }

    public void scheduleReconciliation(Instant nextCheckAt) {
        this.nextCheckAt = nextCheckAt;
    }

    public boolean claimStatusRefresh(Instant now) {
        if (sessionId == null || !("OPEN".equals(status) || "PROCESSING".equals(status))
                || nextStatusRefreshAt.isAfter(now)) {
            return false;
        }
        nextStatusRefreshAt = now.plusSeconds(10);
        return true;
    }
}
