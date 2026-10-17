package elec5619_lab07_group02.bookStore.model;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;

/** Signed Stripe event inbox with a renewable processing lease. */
@Entity
@Table(name = "stripe_webhook_events")
@DynamicUpdate
public class StripeWebhookEvent {
    @Id
    @Column(name = "event_id")
    private String id;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(nullable = false, columnDefinition = "text")
    private String payload;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    protected StripeWebhookEvent() {
        // Required by JPA.
    }

    public String getId() {
        return id;
    }

    public String getEventType() {
        return eventType;
    }

    public String getPayload() {
        return payload;
    }

    public String getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }

    public void claim(Instant now) {
        status = "PROCESSING";
        attempts++;
        nextAttemptAt = now.plusSeconds(300);
    }

    public void complete(Instant now) {
        status = "PROCESSED";
        processedAt = now;
        lastError = null;
    }

    public void fail(Instant now) {
        status = attempts >= 12 ? "FAILED" : "PENDING";
        lastError = "Processing failed; inspect application logs";
        nextAttemptAt = now.plusSeconds(Math.min(3600, 15L << Math.min(attempts, 8)));
    }
}
