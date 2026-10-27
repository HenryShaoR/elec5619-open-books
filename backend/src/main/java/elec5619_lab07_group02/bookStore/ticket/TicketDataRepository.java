package elec5619_lab07_group02.bookStore.ticket;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TicketDataRepository {
    private final JdbcTemplate jdbc;
    public TicketDataRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public record Item(long ownerId, String title, String isbn, String format, String mode,
            String orderStatus, BigDecimal paid, BigDecimal rent, Instant returnedAt) {}
    public record Refund(UUID id, long orderId, long copyId, long amount, String currency,
            String chargeId, String providerId, String status, int attempts, Instant createdAt, Instant firstAttemptAt) {}

    public Item item(long orderId, long copyId, boolean lock) {
        return jdbc.query("""
            SELECT o.user_id, o.order_status, e.title, e.isbn13, e.book_type, ob.transaction_mode,
                ob.actual_price, ob.borrow_rent_price, ob.return_time
            FROM orders o JOIN order_books ob ON ob.order_id = o.order_id
            JOIN book_copies c ON c.copy_id = ob.book_id
            JOIN book_edition e ON e.edition_id = c.edition_id
            WHERE o.order_id = ? AND ob.book_id = ?
            """ + (lock ? " FOR UPDATE OF o, ob, c" : ""), (rs, n) -> new Item(
                rs.getLong("user_id"), rs.getString("title"), rs.getString("isbn13"), rs.getString("book_type"),
                rs.getString("transaction_mode"), rs.getString("order_status"), rs.getBigDecimal("actual_price"),
                rs.getBigDecimal("borrow_rent_price"), instant(rs.getTimestamp("return_time"))), orderId, copyId)
            .stream().findFirst().orElseThrow(TicketErrors::missing);
    }
    public BigDecimal itemRefunds(long orderId, long copyId) {
        Long cents = jdbc.queryForObject("""
            SELECT COALESCE((SELECT SUM(refund_cents) FROM ticket_refunds WHERE order_id = ? AND book_id = ?), 0)
                 + COALESCE((SELECT SUM(refund_cents) FROM book_returns WHERE order_id = ? AND book_id = ?), 0)
            """, Long.class, orderId, copyId, orderId, copyId);
        return BigDecimal.valueOf(cents, 2);
    }
    public long orderRefunds(long orderId) {
        return jdbc.queryForObject("""
            SELECT COALESCE((SELECT SUM(refund_cents) FROM ticket_refunds WHERE order_id = ?), 0)
                 + COALESCE((SELECT SUM(refund_cents) FROM book_returns WHERE order_id = ?), 0)
                 + COALESCE((SELECT SUM(amount_cents) FROM payment_refunds
                       WHERE payment_intent_id = (SELECT payment_intent_id FROM payment_attempts WHERE order_id = ?)), 0)
            """, Long.class, orderId, orderId, orderId);
    }
    public void queue(UUID id, long ticketId, long orderId, long copyId, long cents, String currency, String charge) {
        jdbc.update("""
            INSERT INTO ticket_refunds(id, ticket_id, order_id, book_id, refund_cents, currency, stripe_charge_id)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """, id, ticketId, orderId, copyId, cents, currency, charge);
    }
    public String refundStatus(UUID id) {
        return jdbc.queryForObject("SELECT status FROM ticket_refunds WHERE id = ?", String.class, id);
    }
    public List<Refund> claimRefunds() {
        return jdbc.query("""
            UPDATE ticket_refunds SET status = 'PROCESSING', attempts = attempts + 1,
                first_attempt_at = COALESCE(first_attempt_at, now()),
                next_attempt_at = now() + INTERVAL '5 minutes'
            WHERE id IN (SELECT id FROM ticket_refunds WHERE status IN ('REQUESTED', 'PROCESSING', 'PENDING')
                AND next_attempt_at <= now() ORDER BY created_at LIMIT 10 FOR UPDATE SKIP LOCKED)
            RETURNING *
            """, (rs, n) -> new Refund(rs.getObject("id", UUID.class), rs.getLong("order_id"), rs.getLong("book_id"),
                rs.getLong("refund_cents"), rs.getString("currency"), rs.getString("stripe_charge_id"),
                rs.getString("stripe_refund_id"), rs.getString("status"), rs.getInt("attempts"),
                instant(rs.getTimestamp("created_at")), instant(rs.getTimestamp("first_attempt_at"))));
    }
    public void refundResult(Refund r, String providerId, String status) {
        jdbc.update("""
            UPDATE ticket_refunds SET stripe_refund_id = ?, status = ?, last_error = NULL
            WHERE id = ? AND attempts = ? AND status = 'PROCESSING'
            """, providerId, status, r.id(), r.attempts());
    }
    public void refundError(Refund r) {
        jdbc.update("""
            UPDATE ticket_refunds SET status = ?, last_error = 'Refund requires retry or investigation',
                next_attempt_at = now() + INTERVAL '5 minutes'
            WHERE id = ? AND attempts = ? AND status = 'PROCESSING'
            """, r.attempts() >= 12 ? "REVIEW" : "REQUESTED", r.id(), r.attempts());
    }
    private static Instant instant(Timestamp value) { return value == null ? null : value.toInstant(); }
}
