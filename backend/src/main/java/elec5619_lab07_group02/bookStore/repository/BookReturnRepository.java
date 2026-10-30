package elec5619_lab07_group02.bookStore.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class BookReturnRepository {
    private final JdbcTemplate jdbc;

    public BookReturnRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record OrderPayment(long orderId, String orderStatus, String paymentStatus,
            Instant paidAt, Instant createdAt, String chargeId, String currency, Long amount, Boolean livemode) {}
    public record ReturnRefund(UUID id, long orderId, long bookCopyId, Instant borrowedAt, Instant returnedAt,
            BigDecimal bookPrice, BigDecimal rentPrice, long weeks, long refundCents, String currency,
            String chargeId, String providerId, String status, int attempts, Instant createdAt, Instant firstAttemptAt) {}

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }

    public Optional<OrderPayment> order(long orderId, boolean lock) {
        return jdbc.query("""
            SELECT o.*, p.livemode FROM orders o
            LEFT JOIN payment_attempts p ON p.order_id = o.order_id WHERE o.order_id = ?
            """ + (lock ? " FOR UPDATE OF o" : ""), (rs, n) -> new OrderPayment(
                rs.getLong("order_id"), rs.getString("order_status"), rs.getString("status"),
                instant(rs, "paid_at"), instant(rs, "created_time"), rs.getString("stripe_charger_id"),
                rs.getString("currency"), rs.getObject("amount", Long.class), rs.getObject("livemode", Boolean.class)),
                orderId).stream().findFirst();
    }

    private ReturnRefund map(ResultSet rs, int n) throws SQLException {
        return new ReturnRefund(rs.getObject("id", UUID.class), rs.getLong("order_id"), rs.getLong("book_id"),
                instant(rs, "borrowed_at"), instant(rs, "returned_at"), rs.getBigDecimal("book_price"),
                rs.getBigDecimal("rent_price"), rs.getLong("borrowed_weeks"), rs.getLong("refund_cents"),
                rs.getString("currency"), rs.getString("stripe_charge_id"), rs.getString("stripe_refund_id"),
                rs.getString("status"), rs.getInt("attempts"), instant(rs, "created_at"), instant(rs, "first_attempt_at"));
    }

    public Optional<ReturnRefund> find(long orderId, long copyId) {
        return jdbc.query("SELECT * FROM book_returns WHERE order_id = ? AND book_id = ?", this::map, orderId, copyId)
                .stream().findFirst();
    }

    public void record(ReturnRefund r, long adminId) {
        jdbc.update("""
            INSERT INTO book_returns(id, order_id, book_id, returned_by, borrowed_at, returned_at,
                book_price, rent_price, borrowed_weeks, refund_cents, currency, stripe_charge_id, status)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """, r.id(), r.orderId(), r.bookCopyId(), adminId, Timestamp.from(r.borrowedAt()), Timestamp.from(r.returnedAt()),
                r.bookPrice(), r.rentPrice(), r.weeks(), r.refundCents(), r.currency(), r.chargeId(), r.status());
        jdbc.update("UPDATE order_books SET return_time = ? WHERE order_id = ? AND book_id = ?",
                Timestamp.from(r.returnedAt()), r.orderId(), r.bookCopyId());
        jdbc.update("UPDATE book_copies SET status = 'AVAILABLE' WHERE copy_id = ?", r.bookCopyId());
        jdbc.update("DELETE FROM user_borrowed_books WHERE order_id = ? AND book_copy_id = ?", r.orderId(), r.bookCopyId());
    }

    public List<ReturnRefund> claimRefunds() {
        return jdbc.query("""
            UPDATE book_returns SET status = 'PROCESSING', attempts = attempts + 1,
                first_attempt_at = COALESCE(first_attempt_at, now()),
                next_attempt_at = now() + INTERVAL '5 minutes'
            WHERE id IN (SELECT id FROM book_returns WHERE status IN ('REQUESTED', 'PROCESSING', 'PENDING')
                AND next_attempt_at <= now() ORDER BY created_at LIMIT 10 FOR UPDATE SKIP LOCKED)
            RETURNING *
            """, this::map);
    }

    public void refundResult(ReturnRefund r, String providerId, String status) {
        jdbc.update("""
            UPDATE book_returns SET stripe_refund_id = ?, status = ?, last_error = NULL
            WHERE id = ? AND attempts = ? AND status = 'PROCESSING'
            """, providerId, status, r.id(), r.attempts());
    }

    public void refundError(ReturnRefund r) {
        jdbc.update("""
            UPDATE book_returns SET status = ?, last_error = 'Refund requires retry or investigation',
                next_attempt_at = now() + INTERVAL '5 minutes'
            WHERE id = ? AND attempts = ? AND status = 'PROCESSING'
            """, r.attempts() >= 12 ? "REVIEW" : "REQUESTED", r.id(), r.attempts());
    }
}
