package elec5619_lab07_group02.bookStore.model;

import java.time.Instant;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Application payment record. Monetary amounts are integer currency minor units (AUD cents). */
@Entity
@Table(name = "payments")
public class Payment {
    public enum Status {
        CREATING, OPEN, PROCESSING, SUCCEEDED, EXPIRED, REFUND_PENDING, REFUNDED, REVIEW
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "payment_id")
    private String id;

    // The schema spelling is intentional: stores a Stripe Charge ID (ch_...), not a PaymentIntent ID.
    @Column(name = "stripe_charger_id", unique = true)
    private String stripeChargerId;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private Status status = Status.CREATING;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    protected Payment() {}

    public Payment(long amount, String currency) {
        if (amount <= 0) throw new IllegalArgumentException("Payment amount must be positive");
        if (currency == null || !currency.matches("[a-z]{3}"))
            throw new IllegalArgumentException("Payment currency must be a lowercase ISO currency code");
        this.amount = amount;
        this.currency = currency;
    }

    public String getId() { return id; }
    public String getStripeChargerId() { return stripeChargerId; }
    public long getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPaidAt() { return paidAt; }
}
