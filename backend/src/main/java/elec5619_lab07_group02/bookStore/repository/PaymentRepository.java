package elec5619_lab07_group02.bookStore.repository;

import elec5619_lab07_group02.bookStore.dto.response.CheckoutResponse;
import elec5619_lab07_group02.bookStore.dto.response.PurchaseHistoryResponse;
import elec5619_lab07_group02.bookStore.payments.StripeGateway;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Durable payment operations share the order transaction's PostgreSQL connection. */
@Repository
public class PaymentRepository {
    private final JdbcTemplate jdbc;

    public PaymentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Attempt(UUID id, long orderId, long userId, String status, long amount,
            String currency, boolean livemode, String key, String sessionId, String intentId,
            String url, String successUrl, String cancelUrl, Instant expiresAt, Instant createdAt,
            String orderStatus, long subtotal, long shipping, long tax) {}
    public record Inbox(String id, String type, String payload, int attempts) {}
    public record Refund(UUID id, UUID attemptId, String sessionId, String intentId, long amount,
            String providerId, int attempts, Instant createdAt) {}

    private static final String ATTEMPT_SQL = """
        SELECT p.*, o.user_id, o.order_status, o.subtotal_cents, o.shipping_cents, o.tax_cents
        FROM payment_attempts p JOIN orders o ON o.order_id = p.order_id
        """;

    private Attempt mapAttempt(ResultSet rs, int row) throws SQLException {
        return new Attempt(rs.getObject("id", UUID.class), rs.getLong("order_id"), rs.getLong("user_id"),
                rs.getString("status"), rs.getLong("amount_cents"), rs.getString("currency"), rs.getBoolean("livemode"),
                rs.getString("idempotency_key"), rs.getString("session_id"), rs.getString("payment_intent_id"),
                rs.getString("checkout_url"), rs.getString("success_url"), rs.getString("cancel_url"),
                rs.getTimestamp("expires_at").toInstant(), rs.getTimestamp("created_at").toInstant(),
                rs.getString("order_status"), rs.getLong("subtotal_cents"), rs.getLong("shipping_cents"), rs.getLong("tax_cents"));
    }

    public Attempt get(UUID id) {
        return jdbc.queryForObject(ATTEMPT_SQL + " WHERE p.id = ?", this::mapAttempt, id);
    }

    public Attempt forOrder(long orderId, long buyerId) {
        return findForOrder(orderId, buyerId).orElseThrow(() ->
                new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Payment not found"));
    }

    public Optional<Attempt> findForOrder(long orderId, long buyerId) {
        var rows = jdbc.query(ATTEMPT_SQL + " WHERE p.order_id = ? AND o.user_id = ?", this::mapAttempt, orderId, buyerId);
        return rows.stream().findFirst();
    }

    public List<PurchaseHistoryResponse> booksForOrder(long orderId) {
        return jdbc.query("""
            SELECT e.title, COALESCE(e.isbn13, '') AS isbn13, o.created_time, ob.actual_price,
                   o.order_status, ob.transaction_mode,
                   CASE WHEN ob.transaction_mode = 'borrow'
                        THEN COALESCE(ob.borrow_rent_price, c.rent_price)
                        ELSE NULL END AS rent_price,
                   c.copy_id, ob.return_time, e.edition_id, e.cover_image, e.book_type
            FROM order_books ob
            JOIN orders o ON o.order_id = ob.order_id
            JOIN book_copies c ON c.copy_id = ob.book_id
            JOIN book_edition e ON e.edition_id = c.edition_id
            WHERE ob.order_id = ?
            UNION ALL
            SELECT e.title, COALESCE(e.isbn13, '') AS isbn13, o.created_time, odi.actual_price,
                   o.order_status, 'buy' AS transaction_mode,
                   NULL AS rent_price,
                   NULL AS copy_id, NULL AS return_time, e.edition_id, e.cover_image, odi.format AS book_type
            FROM order_digital_items odi
            JOIN orders o ON o.order_id = odi.order_id
            JOIN book_edition e ON e.edition_id = odi.edition_id
            WHERE odi.order_id = ?
            ORDER BY edition_id
            """, (rs, row) -> new PurchaseHistoryResponse(
                    rs.getString("title"),
                    rs.getString("isbn13"),
                    rs.getTimestamp("created_time").toInstant(),
                    rs.getBigDecimal("actual_price"),
                    rs.getString("order_status"),
                    rs.getString("transaction_mode"),
                    rs.getBigDecimal("rent_price"),
                    rs.getObject("copy_id", Long.class),
                    rs.getTimestamp("return_time") != null ? rs.getTimestamp("return_time").toInstant() : null,
                    rs.getObject("edition_id", Long.class),
                    rs.getString("cover_image"),
                    rs.getString("book_type")
            ), orderId, orderId);
    }

    public CheckoutResponse legacyOrder(long orderId, long buyerId) {
        var books = booksForOrder(orderId);
        var rows = jdbc.query("""
            SELECT order_id, total_amount, order_status, status, currency,
                   subtotal_cents, shipping_cents, tax_cents, amount
            FROM orders WHERE order_id = ? AND user_id = ?
            """, (rs, row) -> {
                var totalAmount = rs.getBigDecimal("total_amount");
                var orderStatus = rs.getString("order_status");
                var paymentStatus = rs.getString("status");
                if (paymentStatus == null) {
                    paymentStatus = "PAID".equals(orderStatus) || "COMPLETED".equals(orderStatus)
                            ? "SUCCEEDED"
                            : orderStatus;
                }
                long totalCents = rs.getObject("amount", Long.class) != null
                        ? rs.getLong("amount")
                        : totalAmount.movePointRight(2).longValue();
                long booksSubtotalCents = books.stream()
                        .map(PurchaseHistoryResponse::paymentAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .movePointRight(2)
                        .longValue();
                long subtotalCents = rs.getObject("subtotal_cents", Long.class) != null
                        ? rs.getLong("subtotal_cents")
                        : (booksSubtotalCents > 0 ? booksSubtotalCents : totalCents);
                long shippingCents = rs.getObject("shipping_cents", Long.class) != null
                        ? rs.getLong("shipping_cents")
                        : 0L;
                long taxCents = rs.getObject("tax_cents", Long.class) != null
                        ? rs.getLong("tax_cents")
                        : 0L;
                String currency = rs.getString("currency") != null ? rs.getString("currency") : "aud";
                return new CheckoutResponse(
                        rs.getLong("order_id"),
                        totalAmount,
                        orderStatus,
                        paymentStatus,
                        null,
                        currency,
                        subtotalCents,
                        shippingCents,
                        taxCents,
                        totalCents,
                        null,
                        books);
            }, orderId, buyerId);
        if (rows.isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND, "Payment not found");
        }
        return rows.getFirst();
    }

    public Attempt lock(UUID id) {
        // A single lock order is used by confirmations, expiry, and API responses.
        jdbc.queryForList("SELECT order_id FROM orders WHERE order_id = (SELECT order_id FROM payment_attempts WHERE id = ?) FOR UPDATE", id);
        return jdbc.queryForObject(ATTEMPT_SQL + " WHERE p.id = ? FOR UPDATE OF p", this::mapAttempt, id);
    }

    public UUID existing(long buyerId, String key, String cartHash) {
        var rows = jdbc.queryForList("""
            SELECT o.order_id, o.checkout_key, o.cart_hash, p.id FROM orders o
            JOIN payment_attempts p ON p.order_id = o.order_id
            WHERE o.user_id = ? AND (o.checkout_key = ? OR o.order_status = 'PENDING')
            ORDER BY (o.checkout_key = ?) DESC
            """, buyerId, key, key);
        if (rows.isEmpty()) {
            return null;
        }
        var row = rows.getFirst();
        if (!cartHash.equals(row.get("cart_hash"))) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
                    "A different checkout is awaiting payment. Return to your original cart or wait for its reservation to expire before starting another checkout.");
        }
        return (UUID) row.get("id");
    }

    public UUID create(
            long orderId,
            String key,
            String hash,
            long subtotal,
            long shipping,
            long tax,
            boolean live,
            String frontendBase) {
        UUID id = UUID.randomUUID();
        Instant expiry = Instant.now().plusSeconds(3600).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        long amount = Math.addExact(Math.addExact(subtotal, shipping), tax);
        jdbc.update("""
            UPDATE orders SET checkout_key = ?, cart_hash = ?, currency = 'aud', subtotal_cents = ?,
            shipping_cents = ?, tax_cents = ?, reservation_until = ?, payment_id = ?,
            amount = ?, status = 'CREATING', created_at = now() WHERE order_id = ?
            """, key, hash, subtotal, shipping, tax, java.sql.Timestamp.from(expiry), id.toString(), amount, orderId);
        String returnUrl = frontendBase.replaceAll("/+$", "") + "/order-detail?order_id=" + orderId;
        jdbc.update("""
            INSERT INTO payment_attempts(id, order_id, amount_cents, currency, livemode, idempotency_key,
            success_url, cancel_url, expires_at) VALUES (?, ?, ?, 'aud', ?, ?, ?, ?, ?)
            """, id, orderId, amount, live, "checkout-" + id,
                returnUrl, returnUrl + "&cancelled=true", java.sql.Timestamp.from(expiry));
        return id;
    }

    public void attach(Attempt a, StripeGateway.Checkout s) {
        jdbc.update("""
            UPDATE payment_attempts SET session_id = ?, payment_intent_id = COALESCE(payment_intent_id, ?),
            checkout_url = COALESCE(?, checkout_url), status = CASE WHEN status = 'CREATING' THEN 'OPEN' ELSE status END,
            last_error = NULL WHERE id = ?
            """, s.id(), s.intentId(), s.url(), a.id());
        jdbc.update(
                "UPDATE orders SET status = 'OPEN' WHERE payment_id = ? AND status = 'CREATING'",
                a.id().toString());
    }

    public boolean recordCharge(Attempt a, StripeGateway.Checkout s) {
        return jdbc.update("""
            UPDATE orders SET stripe_charger_id = COALESCE(stripe_charger_id, ?), paid_at = COALESCE(paid_at, ?)
            WHERE payment_id = ? AND (stripe_charger_id IS NULL OR stripe_charger_id = ?)
            """, s.chargeId(), java.sql.Timestamp.from(s.paidAt()), a.id().toString(), s.chargeId()) == 1;
    }

    public void state(UUID id, String status) {
        jdbc.update("UPDATE payment_attempts SET status = ?, last_error = NULL WHERE id = ?", status, id);
        jdbc.update(
                "UPDATE orders SET status = ? WHERE payment_id = ?",
                status,
                id.toString());
    }

    public void paid(Attempt a, String intentId) {
        jdbc.update(
                """
                UPDATE payment_attempts SET status = 'SUCCEEDED',
                    payment_intent_id = ?, last_error = NULL WHERE id = ?
                """,
                intentId,
                a.id());
        jdbc.update(
                "UPDATE orders SET order_status = 'PAID', status = 'SUCCEEDED' WHERE order_id = ?",
                a.orderId());
        jdbc.update("""
                INSERT INTO user_digital_licenses (user_id, edition_id, order_id, format, status, granted_at)
                SELECT o.user_id, odi.edition_id, odi.order_id, odi.format, 'ACTIVE', now()
                FROM order_digital_items odi
                JOIN orders o ON o.order_id = odi.order_id
                WHERE odi.order_id = ?
                ON CONFLICT (user_id, edition_id) DO UPDATE SET status = 'ACTIVE', order_id = EXCLUDED.order_id, granted_at = now()
                """, a.orderId());
        jdbc.update("""
                INSERT INTO user_bookshelf (user_id, edition_id, added_at)
                SELECT DISTINCT o.user_id, c.edition_id, now()
                FROM order_books ob
                JOIN orders o ON o.order_id = ob.order_id
                JOIN book_copies c ON c.copy_id = ob.book_id
                WHERE ob.order_id = ?
                UNION
                SELECT DISTINCT o.user_id, odi.edition_id, now()
                FROM order_digital_items odi
                JOIN orders o ON o.order_id = odi.order_id
                WHERE odi.order_id = ?
                ON CONFLICT (user_id, edition_id) DO NOTHING
                """, a.orderId(), a.orderId());
    }

    public void cancelAndRelease(Attempt a) {
        // Lock copy rows by primary key before changing availability.
        jdbc.queryForList("""
            SELECT copy_id FROM book_copies WHERE copy_id IN
            (SELECT book_id FROM order_books WHERE order_id = ?) ORDER BY copy_id FOR UPDATE
            """, a.orderId());
        jdbc.update("""
            UPDATE book_copies SET status = 'AVAILABLE' WHERE copy_id IN
            (SELECT book_id FROM order_books WHERE order_id = ?)
            """, a.orderId());
        jdbc.update("UPDATE orders SET order_status = 'CANCELLED' WHERE order_id = ? AND order_status = 'PENDING'", a.orderId());
        jdbc.update("UPDATE user_digital_licenses SET status = 'REVOKED' WHERE order_id = ?", a.orderId());
        state(a.id(), "EXPIRED");
    }

    public void review(UUID id, String reason) {
        jdbc.update("UPDATE payment_attempts SET status = 'REVIEW', last_error = ? WHERE id = ?", reason, id);
        jdbc.update(
                "UPDATE orders SET status = 'REVIEW' WHERE payment_id = ?",
                id.toString());
    }

    public void ingest(String id, String type, String payload) {
        jdbc.update("INSERT INTO stripe_webhook_events(event_id, event_type, payload) VALUES (?, ?, ?) ON CONFLICT DO NOTHING", id, type, payload);
    }

    public List<Inbox> claimEvents() {
        return jdbc.query("""
            UPDATE stripe_webhook_events SET status = 'PROCESSING', attempts = attempts + 1,
                next_attempt_at = now() + INTERVAL '5 minutes'
            WHERE event_id IN (SELECT event_id FROM stripe_webhook_events
                WHERE status IN ('PENDING', 'PROCESSING') AND next_attempt_at <= now()
                ORDER BY received_at LIMIT 10 FOR UPDATE SKIP LOCKED)
            RETURNING event_id, event_type, payload, attempts
            """, (rs, n) -> new Inbox(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4)));
    }

    public void completeEvent(String id) {
        jdbc.update("UPDATE stripe_webhook_events SET status = 'PROCESSED', processed_at = now(), last_error = NULL WHERE event_id = ?", id);
    }

    public void failEvent(Inbox e) {
        jdbc.update("""
            UPDATE stripe_webhook_events SET status = ?, last_error = 'Processing failed; inspect application logs',
            next_attempt_at = now() + (? * INTERVAL '1 second') WHERE event_id = ? AND status = 'PROCESSING' AND attempts = ?
            """, e.attempts() >= 12 ? "FAILED" : "PENDING", Math.min(3600, 15L << Math.min(e.attempts(), 8)), e.id(), e.attempts());
    }

    public List<UUID> claimReconciliation() {
        return jdbc.query("""
            UPDATE payment_attempts SET next_check_at = now() + INTERVAL '5 minutes'
            WHERE id IN (SELECT a.id FROM payment_attempts a WHERE
                (a.status IN ('CREATING', 'OPEN', 'PROCESSING') OR
                 (a.status IN ('SUCCEEDED', 'REFUND_PENDING', 'REFUNDED') AND EXISTS
                  (SELECT 1 FROM orders o WHERE o.order_id = a.order_id
                   AND (o.stripe_charger_id IS NULL OR o.paid_at IS NULL))))
                AND a.next_check_at <= now() ORDER BY a.next_check_at LIMIT 10 FOR UPDATE SKIP LOCKED)
            RETURNING id
            """, (rs, n) -> rs.getObject(1, UUID.class));
    }

    public boolean claimStatusRefresh(UUID id) {
        // Separate from the worker schedule: a background lease must not delay
        // the buyer's first confirmation. Atomic across tabs and app instances.
        return jdbc.update("""
            UPDATE payment_attempts SET next_status_refresh_at = now() + INTERVAL '10 seconds'
            WHERE id = ? AND session_id IS NOT NULL AND status IN ('OPEN', 'PROCESSING')
                AND next_status_refresh_at <= now()
            """, id) == 1;
    }

    public void refund(Attempt a, StripeGateway.Checkout s, String reason) {
        jdbc.update("""
            INSERT INTO payment_refunds(id, attempt_id, session_id, payment_intent_id, amount_cents, reason)
            VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING
            """, UUID.randomUUID(), a.id(), s.id(), s.intentId(), s.amount(), reason);
    }

    public List<Refund> claimRefunds() {
        return jdbc.query("""
            UPDATE payment_refunds SET status = 'PROCESSING', attempts = attempts + 1,
                next_attempt_at = now() + INTERVAL '5 minutes'
            WHERE id IN (SELECT id FROM payment_refunds WHERE status IN ('REQUESTED', 'PROCESSING', 'PENDING')
                AND next_attempt_at <= now() ORDER BY created_at LIMIT 10 FOR UPDATE SKIP LOCKED)
            RETURNING *
            """, (rs, n) -> new Refund(rs.getObject("id", UUID.class), rs.getObject("attempt_id", UUID.class),
                rs.getString("session_id"), rs.getString("payment_intent_id"), rs.getLong("amount_cents"),
                rs.getString("stripe_refund_id"), rs.getInt("attempts"), rs.getTimestamp("created_at").toInstant()));
    }

    public void refundResult(Refund r, String providerId, String status) {
        lock(r.attemptId());
        int updated = jdbc.update("UPDATE payment_refunds SET stripe_refund_id = ?, status = ?, last_error = NULL WHERE id = ? AND attempts = ? AND status = 'PROCESSING'", providerId, status, r.id(), r.attempts());
        if (updated == 1 && "SUCCEEDED".equals(status)) {
            jdbc.update("UPDATE payment_attempts SET status = 'REFUNDED' WHERE id = ? AND session_id = ? AND status = 'REFUND_PENDING'", r.attemptId(), r.sessionId());
            jdbc.update("""
                UPDATE orders SET status = 'REFUNDED' WHERE payment_id = ? AND status = 'REFUND_PENDING'
                AND EXISTS (SELECT 1 FROM payment_attempts WHERE id = ? AND session_id = ?)
                """, r.attemptId().toString(), r.attemptId(), r.sessionId());
            jdbc.update("""
                UPDATE user_digital_licenses SET status = 'REVOKED'
                WHERE order_id = (SELECT order_id FROM payment_attempts WHERE id = ?)
                """, r.attemptId());
        }
    }

    public void refundError(Refund r) {
        // Never blindly re-create a refund after Stripe's idempotency retention window.
        jdbc.update("""
            UPDATE payment_refunds SET status = ?, last_error = 'Stripe refund requires retry or investigation',
            next_attempt_at = now() + INTERVAL '5 minutes' WHERE id = ? AND status = 'PROCESSING' AND attempts = ?
            """, r.attempts() >= 12 ? "REVIEW" : "REQUESTED", r.id(), r.attempts());
    }
}
