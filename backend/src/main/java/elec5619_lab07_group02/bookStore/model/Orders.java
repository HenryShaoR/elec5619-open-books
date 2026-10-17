package elec5619_lab07_group02.bookStore.model;

import java.math.BigDecimal;
import java.time.Instant;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
public class Orders {

    public enum Status {
        PENDING, PAID, COMPLETED, CANCELLED
    }

    public enum PaymentStatus {
        CREATING, OPEN, PROCESSING, SUCCEEDED, EXPIRED, REFUND_PENDING, REFUNDED, REVIEW
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "order_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_time", nullable = false, insertable = false, updatable = false)
    private Instant createdTime;

    @Column(name = "checkout_key", length = 128)
    private String checkoutKey;

    @Column(name = "cart_hash", length = 64)
    private String cartHash;

    @Column(name = "subtotal_cents")
    private Long subtotalCents;

    @Column(name = "shipping_cents")
    private Long shippingCents;

    @Column(name = "tax_cents")
    private Long taxCents;

    @Column(name = "reservation_until")
    private Instant reservationUntil;

    @Column(name = "payment_id")
    private String paymentId;

    @Column(name = "stripe_charger_id")
    private String stripeChargerId;

    /** Payment amount in integer minor units (AUD cents). */
    @Column(name = "amount")
    private Long amount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "aud";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 24)
    private PaymentStatus paymentStatus;

    /** Payment creation time; createdTime remains the original order timestamp. */
    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_status", nullable = false, length = 20)
    private Status orderStatus;

    protected Orders() {
        // required by JPA
    }

    public Orders(User user, BigDecimal totalAmount, Status orderStatus) {
        this.user = user;
        this.totalAmount = totalAmount;
        this.orderStatus = orderStatus;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Instant getCreatedTime() {
        return createdTime;
    }

    public boolean isStripeCheckout() {
        return checkoutKey != null;
    }

    public String getCartHash() {
        return cartHash;
    }

    public long getSubtotalCents() {
        return subtotalCents == null ? 0 : subtotalCents;
    }

    public long getShippingCents() {
        return shippingCents == null ? 0 : shippingCents;
    }

    public long getTaxCents() {
        return taxCents == null ? 0 : taxCents;
    }

    public void initializeCheckout(String key, String hash, String paymentId, long subtotal,
            long shipping, long tax, Instant expiry, Instant now) {
        this.checkoutKey = key;
        this.cartHash = hash;
        this.paymentId = paymentId;
        this.subtotalCents = subtotal;
        this.shippingCents = shipping;
        this.taxCents = tax;
        this.reservationUntil = expiry;
        this.amount = Math.addExact(Math.addExact(subtotal, shipping), tax);
        this.currency = "aud";
        this.paymentStatus = PaymentStatus.CREATING;
        this.createdAt = now;
    }

    public void setPaymentStatus(PaymentStatus paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public boolean recordCharge(String chargeId, Instant paidAt) {
        if (stripeChargerId != null && !stripeChargerId.equals(chargeId)) {
            return false;
        }
        if (stripeChargerId == null) {
            stripeChargerId = chargeId;
        }
        if (this.paidAt == null) {
            this.paidAt = paidAt;
        }
        return true;
    }

    public String getPaymentId() {
        return paymentId;
    }

    public String getStripeChargerId() {
        return stripeChargerId;
    }

    public Long getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public void setPaymentId(String paymentId) {
        this.paymentId = paymentId;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Status getOrderStatus() {
        return orderStatus;
    }

    public void setOrderStatus(Status orderStatus) {
        this.orderStatus = orderStatus;
    }
}
