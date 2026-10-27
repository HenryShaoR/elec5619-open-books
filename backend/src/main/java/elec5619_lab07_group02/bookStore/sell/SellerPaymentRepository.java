package elec5619_lab07_group02.bookStore.sell;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Durable account identity and immutable seller transfer requests. */
@Repository
public class SellerPaymentRepository {
    private final JdbcTemplate jdbc;
    public SellerPaymentRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public record Account(long userId, UUID requestId, String accountId, boolean ready, Instant createdAt) {}
    public record Payment(UUID id, long ticketId, long sellerId, String destination, long cents, String currency,
            String transferId, String status, int attempts, Instant firstAttemptAt, String error) {}
    private Account mapAccount(ResultSet rs, int n) throws SQLException {
        return new Account(rs.getLong("user_id"), rs.getObject("request_id", UUID.class), rs.getString("account_id"),
                rs.getBoolean("ready"), rs.getTimestamp("created_at").toInstant());
    }
    public Optional<Account> account(long userId) {
        return jdbc.query("SELECT * FROM seller_connect_accounts WHERE user_id = ?", this::mapAccount, userId).stream().findFirst();
    }
    public Account prepareAccount(long userId) {
        jdbc.update("INSERT INTO seller_connect_accounts(user_id, request_id) VALUES (?, ?) ON CONFLICT (user_id) DO NOTHING", userId, UUID.randomUUID());
        return account(userId).orElseThrow();
    }
    @org.springframework.transaction.annotation.Transactional
    public Account restartUnpaidSetup(Account previous) {
        var current = jdbc.query("SELECT * FROM seller_connect_accounts WHERE user_id = ? FOR UPDATE",
                this::mapAccount, previous.userId()).stream().findFirst().orElseThrow();
        if (!Objects.equals(current.accountId(), previous.accountId())) return current;
        long payments = jdbc.queryForObject("SELECT COUNT(*) FROM seller_payments WHERE seller_id = ?", Long.class, current.userId());
        if (current.ready() || payments > 0) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
                    "This payout account has completed setup or recorded payments and cannot be restarted automatically. Contact the admin.");
        }
        jdbc.update("UPDATE seller_connect_accounts SET account_id = NULL, request_id = ?, ready = false, created_at = now() WHERE user_id = ?",
                UUID.randomUUID(), current.userId());
        return account(current.userId()).orElseThrow();
    }
    public void attachAccount(Account account, String providerId) {
        jdbc.update("UPDATE seller_connect_accounts SET account_id = ? WHERE user_id = ? AND request_id = ? AND account_id IS NULL",
                providerId, account.userId(), account.requestId());
    }
    public void ready(long userId, boolean ready) {
        jdbc.update("UPDATE seller_connect_accounts SET ready = ? WHERE user_id = ?", ready, userId);
    }
    public void enqueue(long ticketId, long sellerId, String destination, long cents) {
        jdbc.update("""
            INSERT INTO seller_payments(id, ticket_id, seller_id, destination_account, amount_cents, currency)
            VALUES (?, ?, ?, ?, ?, 'aud')
            """, UUID.randomUUID(), ticketId, sellerId, destination, cents);
    }
    private Payment payment(ResultSet rs, int n) throws SQLException {
        var attempted = rs.getTimestamp("first_attempt_at");
        return new Payment(rs.getObject("id", UUID.class), rs.getLong("ticket_id"), rs.getLong("seller_id"),
                rs.getString("destination_account"), rs.getLong("amount_cents"), rs.getString("currency"),
                rs.getString("stripe_transfer_id"), rs.getString("status"), rs.getInt("attempts"),
                attempted == null ? null : attempted.toInstant(), rs.getString("last_error"));
    }
    public Optional<Payment> forTicket(long ticketId) {
        return jdbc.query("SELECT * FROM seller_payments WHERE ticket_id = ?", this::payment, ticketId).stream().findFirst();
    }
    public List<Payment> claim(Long ticketId) {
        String filter = ticketId == null ? "" : " AND ticket_id = ?";
        Object[] args = ticketId == null ? new Object[0] : new Object[]{ticketId};
        return jdbc.query("""
            UPDATE seller_payments SET status = 'PROCESSING', attempts = attempts + 1,
                first_attempt_at = COALESCE(first_attempt_at, now()), next_attempt_at = now() + INTERVAL '5 minutes'
            WHERE id IN (SELECT id FROM seller_payments WHERE status IN ('REQUESTED', 'PROCESSING')
                AND next_attempt_at <= now()
            """ + filter + " ORDER BY created_at LIMIT 10 FOR UPDATE SKIP LOCKED) RETURNING *", this::payment, args);
    }
    public void completed(Payment payment, String transferId) {
        jdbc.update("""
            UPDATE seller_payments SET status = 'SUCCEEDED', stripe_transfer_id = ?, last_error = NULL
            WHERE id = ? AND attempts = ? AND status = 'PROCESSING'
            """, transferId, payment.id(), payment.attempts());
    }
    public void failed(Payment payment, String status, String error) {
        jdbc.update("""
            UPDATE seller_payments SET status = ?, last_error = ?, next_attempt_at = now() + INTERVAL '1 minute'
            WHERE id = ? AND attempts = ? AND status = 'PROCESSING'
            """, status, error, payment.id(), payment.attempts());
    }
}
