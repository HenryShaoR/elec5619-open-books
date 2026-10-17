package elec5619_lab07_group02.bookStore.payments;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;
import elec5619_lab07_group02.bookStore.dto.request.CheckoutRequest;
import elec5619_lab07_group02.bookStore.model.Orders;
import elec5619_lab07_group02.bookStore.repository.OrdersRepository;
import elec5619_lab07_group02.bookStore.service.CheckoutService;

/** Runs every Flyway migration and actual JPA/JDBC locks against isolated PostgreSQL. */
@SpringBootTest(classes = PaymentIntegrationTest.TestApp.class, properties = {
    "spring.config.location=optional:classpath:payment-test.properties",
    "spring.jpa.hibernate.ddl-auto=validate", "spring.jpa.open-in-view=false",
    "spring.data.redis.repositories.enabled=false"
})
@EnabledIf("postgresAvailable")
class PaymentIntegrationTest {
    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = Orders.class)
    @EnableJpaRepositories(basePackageClasses = OrdersRepository.class)
    @Import({PaymentStore.class, PaymentService.class, CheckoutService.class})
    static class TestApp {}

    static PostgreSQLContainer<?> postgres;
    static final String schema = "payment_test_" + UUID.randomUUID().toString().replace("-", "");
    static boolean postgresAvailable() {
        return System.getenv("PAYMENTS_TEST_DB_URL") != null || DockerClientFactory.instance().isDockerAvailable();
    }
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        String url = System.getenv("PAYMENTS_TEST_DB_URL");
        String user = System.getenv().getOrDefault("PAYMENTS_TEST_DB_USER", "postgres");
        String password = System.getenv().getOrDefault("PAYMENTS_TEST_DB_PASSWORD", "");
        if (url == null) {
            postgres = new PostgreSQLContainer<>("postgres:17-alpine");
            postgres.start(); url = postgres.getJdbcUrl(); user = postgres.getUsername(); password = postgres.getPassword();
        }
        String isolatedUrl = url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema;
        String dbUser = user, dbPassword = password;
        registry.add("spring.datasource.url", () -> isolatedUrl);
        registry.add("spring.datasource.username", () -> dbUser);
        registry.add("spring.datasource.password", () -> dbPassword);
        registry.add("spring.flyway.schemas", () -> schema);
        registry.add("spring.flyway.default-schema", () -> schema);
        registry.add("spring.flyway.create-schemas", () -> true);
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired CheckoutService checkout;
    @Autowired PaymentService payments;
    @Autowired PaymentStore store;
    @Autowired TransactionTemplate tx;
    @MockitoBean StripeGateway stripe;

    @AfterAll static void stopContainer() { if (postgres != null) postgres.stop(); }

    @BeforeEach void seed() {
        jdbc.execute("TRUNCATE users, book_edition, authors, stripe_webhook_events RESTART IDENTITY CASCADE");
        jdbc.update("INSERT INTO users(email, username) VALUES ('buyer@example.com', 'buyer'), ('other@example.com', 'other')");
        jdbc.update("INSERT INTO book_edition(title) VALUES ('Dune')");
        jdbc.update("INSERT INTO book_copies(edition_id, uploaded_by, buy_price, rent_price, is_new) VALUES (1, 2, 20, 5, true)");
    }
    CheckoutRequest cart(String price) {
        return new CheckoutRequest(List.of(new CheckoutRequest.CheckoutItem(1L, true, 1, "buy", new BigDecimal(price))));
    }
    UUID reserve() { return checkout.reserve(1L, cart("20.00"), "request-123"); }
    StripeGateway.Checkout session(UUID id, String providerId, boolean paid) {
        var a = store.get(id);
        return new StripeGateway.Checkout(providerId, "https://checkout.stripe.com/test", paid ? "complete" : "open",
                paid ? "paid" : "unpaid", a.amount(), "aud", false, paid ? "pi_" + providerId : null,
                Long.toString(a.orderId()), id.toString(), a.expiresAt().getEpochSecond(), Long.toString(a.orderId()), "payment");
    }
    String string(String sql) { return jdbc.queryForObject(sql, String.class); }
    long count(String table) { return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class); }

    @Test void retriesAndDifferentKeysForSameCartReuseOneAttempt() {
        UUID id = reserve();
        assertThat(checkout.reserve(1L, cart("20"), "request-456")).isEqualTo(id);
        assertThat(checkout.reserve(1L, cart("20.00"), "request-123")).isEqualTo(id);
        assertThat(count("orders")).isEqualTo(1);
        assertThat(store.get(id).amount()).isEqualTo(2659);
        assertThat(store.get(id).orderStatus()).isEqualTo("PENDING");
        assertThatThrownBy(() -> checkout.reserve(1L, cart("0.01"), "request-123"))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }
    @Test void browserCannotChooseAPriceThatIsNotAListingPrice() {
        assertThatThrownBy(() -> checkout.reserve(1L, cart("0.01"), "request-123"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(count("orders")).isZero();
        assertThat(jdbc.queryForObject("SELECT available FROM book_copies", Boolean.class)).isTrue();
    }
    @Test void duplicateAndReorderedEventsCannotFulfillTwiceOrReleasePaidStock() {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", true), null);
        payments.apply(session(id, "cs_first", true), null);
        var a = store.get(id);
        var expired = new StripeGateway.Checkout("cs_first", null, "expired", "unpaid", a.amount(), "aud", false, null,
                "1", id.toString(), a.expiresAt().getEpochSecond(), "1", "payment");
        payments.apply(expired, null);
        assertThat(store.get(id).status()).isEqualTo("SUCCEEDED");
        assertThat(store.get(id).orderStatus()).isEqualTo("PAID");
        assertThat(jdbc.queryForObject("SELECT available FROM book_copies", Boolean.class)).isFalse();
        assertThat(count("payment_refunds")).isZero();
    }
    @Test void additionalSuccessfulSessionCreatesOneDurableRefundWithoutChangingAcceptedPayment() {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", true), null);
        var second = session(id, "cs_second", true);
        var differentExpiry = new StripeGateway.Checkout(second.id(), second.url(), second.status(), second.paymentStatus(),
                second.amount(), second.currency(), second.livemode(), second.intentId(), second.orderId(), second.attemptId(),
                second.expiresAt() + 60, second.referenceId(), second.mode());
        payments.apply(differentExpiry, null);
        payments.apply(differentExpiry, null);
        assertThat(count("payment_refunds")).isEqualTo(1);
        assertThat(store.get(id).intentId()).isEqualTo("pi_cs_first");
        assertThat(string("SELECT reason FROM payment_refunds")).contains("Additional");
    }
    @Test void amountMismatchGoesToReviewAndDoesNotFulfill() {
        UUID id = reserve(); var s = session(id, "cs_first", true);
        payments.apply(new StripeGateway.Checkout(s.id(), s.url(), s.status(), s.paymentStatus(), 1L, s.currency(),
                s.livemode(), s.intentId(), s.orderId(), s.attemptId(), s.expiresAt(), s.referenceId(), s.mode()), null);
        assertThat(store.get(id).status()).isEqualTo("REVIEW");
        assertThat(store.get(id).orderStatus()).isEqualTo("PENDING");
    }
    @Test void expiryReleasesInventoryAndLatePaymentQueuesRefund() {
        UUID id = reserve(); var a = store.get(id);
        payments.apply(new StripeGateway.Checkout("cs_first", null, "expired", "unpaid", a.amount(), "aud", false, null,
                "1", id.toString(), a.expiresAt().getEpochSecond(), "1", "payment"), null);
        assertThat(store.get(id).orderStatus()).isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT available FROM book_copies", Boolean.class)).isTrue();
        payments.apply(session(id, "cs_first", true), null);
        assertThat(store.get(id).status()).isEqualTo("REFUND_PENDING");
        assertThat(count("payment_refunds")).isEqualTo(1);
    }
    @Test void concurrentBuyersCannotReserveTheSamePhysicalCopy() throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            var tasks = List.of(pool.submit(() -> compete(1, start)), pool.submit(() -> compete(2, start)));
            start.countDown();
            assertThat(tasks.get(0).get(10, TimeUnit.SECONDS) + tasks.get(1).get(10, TimeUnit.SECONDS)).isEqualTo(1);
        }
        assertThat(count("orders")).isEqualTo(1);
        assertThat(count("order_books")).isEqualTo(1);
    }
    int compete(long buyer, CountDownLatch start) throws Exception {
        start.await();
        try { checkout.reserve(buyer, cart("20"), "request-" + buyer); return 1; }
        catch (IllegalArgumentException outOfStock) { return 0; }
    }
    @Test void concurrentRequestsFromSameBuyerReuseLogicalAttempt() throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            var first = pool.submit(() -> { start.await(); return checkout.reserve(1L, cart("20"), "request-first"); });
            var second = pool.submit(() -> { start.await(); return checkout.reserve(1L, cart("20"), "request-second"); });
            start.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(second.get(10, TimeUnit.SECONDS));
        }
        assertThat(count("payment_attempts")).isEqualTo(1);
    }
    @Test void crashAfterStripeSuccessRetriesFrozenIntentOutsideDatabaseTransaction() throws Exception {
        UUID id = reserve();
        var received = new java.util.ArrayList<PaymentStore.Attempt>();
        when(stripe.create(any())).thenAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            received.add(call.getArgument(0));
            if (received.size() == 1) throw new com.stripe.exception.ApiConnectionException("Simulated lost response");
            return session(id, "cs_recovered", false);
        });
        assertThatThrownBy(() -> payments.ensureSession(id)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        assertThat(store.get(id).status()).isEqualTo("CREATING");
        payments.ensureSession(id);
        assertThat(received.get(0).key()).isEqualTo(received.get(1).key());
        assertThat(received.get(0).expiresAt()).isEqualTo(received.get(1).expiresAt());
        assertThat(store.get(id).sessionId()).isEqualTo("cs_recovered");
        assertThat(count("orders")).isEqualTo(1);
    }
    @Test void duplicateInboxEventsAndExpiredWorkerLeasesAreRecoverable() {
        store.ingest("evt_one", "checkout.session.completed", "{}");
        store.ingest("evt_one", "checkout.session.completed", "{}");
        assertThat(count("stripe_webhook_events")).isEqualTo(1);
        assertThat(store.claimEvents()).hasSize(1);
        assertThat(store.claimEvents()).isEmpty();
        jdbc.update("UPDATE stripe_webhook_events SET next_attempt_at = now() - INTERVAL '1 minute'");
        assertThat(store.claimEvents().getFirst().attempts()).isEqualTo(2);
    }
    @Test void failedLocalCommitRollsBackPaymentAndEventTogether() {
        UUID id = reserve();
        store.ingest("evt_one", "checkout.session.completed", "{}");
        assertThatThrownBy(() -> tx.executeWithoutResult(t -> {
            payments.apply(session(id, "cs_first", true), "evt_one");
            throw new IllegalStateException("Simulated crash before commit");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(store.get(id).orderStatus()).isEqualTo("PENDING");
        assertThat(string("SELECT status FROM stripe_webhook_events")).isEqualTo("PENDING");
        payments.apply(session(id, "cs_first", true), "evt_one");
        assertThat(store.get(id).orderStatus()).isEqualTo("PAID");
        assertThat(string("SELECT status FROM stripe_webhook_events")).isEqualTo("PROCESSED");
    }
    @Test void durableWorkerConfirmsAndRefundWorkerTracksPendingUntilSucceeded() throws Exception {
        UUID id = reserve();
        store.ingest("evt_one", "checkout.session.completed", "{\"data\":{\"object\":{\"id\":\"cs_first\"}}}");
        when(stripe.configured()).thenReturn(true);
        when(stripe.retrieve("cs_first")).thenReturn(session(id, "cs_first", true));
        var worker = new PaymentWorker(store, stripe, payments, tx);
        worker.processEvents();
        assertThat(store.get(id).orderStatus()).isEqualTo("PAID");
        assertThat(string("SELECT status FROM stripe_webhook_events")).isEqualTo("PROCESSED");
        payments.apply(session(id, "cs_second", true), null);
        when(stripe.refund(any())).thenAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            var refund = (PaymentStore.Refund) call.getArgument(0);
            return new StripeGateway.RefundResult("re_one", refund.providerId() == null ? "pending" : "succeeded");
        });
        worker.refunds();
        assertThat(string("SELECT status FROM payment_refunds")).isEqualTo("PENDING");
        jdbc.update("UPDATE payment_refunds SET next_attempt_at = now() - INTERVAL '1 minute'");
        worker.refunds();
        assertThat(string("SELECT status FROM payment_refunds")).isEqualTo("SUCCEEDED");
        assertThat(store.get(id).intentId()).isEqualTo("pi_cs_first");
    }
    @Test void concurrentExpiryAndPaymentEitherKeepsPaidStockOrTracksARefund() throws Exception {
        UUID id = reserve(); var a = store.get(id);
        var expired = new StripeGateway.Checkout("cs_first", null, "expired", "unpaid", a.amount(), "aud", false, null,
                "1", id.toString(), a.expiresAt().getEpochSecond(), "1", "payment");
        try (var pool = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            var payment = pool.submit(() -> { start.await(); payments.apply(session(id, "cs_first", true), null); return true; });
            var expiry = pool.submit(() -> { start.await(); payments.apply(expired, null); return true; });
            start.countDown(); payment.get(10, TimeUnit.SECONDS); expiry.get(10, TimeUnit.SECONDS);
        }
        var result = store.get(id);
        if ("PAID".equals(result.orderStatus())) {
            assertThat(result.status()).isEqualTo("SUCCEEDED");
            assertThat(jdbc.queryForObject("SELECT available FROM book_copies", Boolean.class)).isFalse();
            assertThat(count("payment_refunds")).isZero();
        } else {
            assertThat(result.orderStatus()).isEqualTo("CANCELLED");
            assertThat(result.status()).isEqualTo("REFUND_PENDING");
            assertThat(jdbc.queryForObject("SELECT available FROM book_copies", Boolean.class)).isTrue();
            assertThat(count("payment_refunds")).isEqualTo(1);
        }
    }
    @Test void returningBuyerConfirmsPaidSessionWithoutWebhookOrCancellation() throws Exception {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", false), null);
        assertThat(count("stripe_webhook_events")).isZero();
        assertThat(store.get(id).orderStatus()).isEqualTo("PENDING");
        when(stripe.retrieve("cs_first")).thenAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return session(id, "cs_first", true);
        });

        var result = payments.status(1L, store.get(id).orderId());

        assertThat(result.paymentStatus()).isEqualTo("SUCCEEDED");
        assertThat(result.orderStatus()).isEqualTo("PAID");
        assertThat(jdbc.queryForObject("SELECT available FROM book_copies", Boolean.class)).isFalse();
        verify(stripe, never()).expire(any());
        // A later webhook and another page visit reuse the confirmed payment.
        payments.apply(session(id, "cs_first", true), null);
        payments.status(1L, store.get(id).orderId());
        verify(stripe, times(1)).retrieve("cs_first");
        assertThat(count("payment_refunds")).isZero();
    }
    @Test void statusPollingThrottlesProviderReadsAndNeverMarksUnpaidSessionsPaid() throws Exception {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", false), null);
        when(stripe.retrieve("cs_first")).thenReturn(session(id, "cs_first", false));
        long orderId = store.get(id).orderId();

        assertThat(payments.status(1L, orderId).orderStatus()).isEqualTo("PENDING");
        assertThat(payments.status(1L, orderId).paymentStatus()).isEqualTo("OPEN");
        verify(stripe, times(1)).retrieve("cs_first");
        jdbc.update("UPDATE payment_attempts SET next_status_refresh_at = now() - INTERVAL '1 second'");
        payments.status(1L, orderId);
        verify(stripe, times(2)).retrieve("cs_first");
        verify(stripe, never()).expire(any());
    }
    @Test void failedReturnPageVerificationKeepsSavedStatusAndRetriesSafely() throws Exception {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", false), null);
        when(stripe.retrieve("cs_first")).thenThrow(new com.stripe.exception.ApiConnectionException("Temporary outage"))
                .thenReturn(session(id, "cs_first", true));
        long orderId = store.get(id).orderId();
        assertThat(payments.status(1L, orderId).orderStatus()).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("SELECT available FROM book_copies", Boolean.class)).isFalse();
        jdbc.update("UPDATE payment_attempts SET next_status_refresh_at = now() - INTERVAL '1 second'");
        assertThat(payments.status(1L, orderId).orderStatus()).isEqualTo("PAID");
        assertThat(count("orders")).isEqualTo(1);
    }
    @Test void statusRefreshDoesNotTrustAChangedProviderAssociation() throws Exception {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", false), null);
        var paid = session(id, "cs_first", true);
        when(stripe.retrieve("cs_first")).thenReturn(new StripeGateway.Checkout(paid.id(), paid.url(), paid.status(),
                paid.paymentStatus(), paid.amount(), paid.currency(), paid.livemode(), paid.intentId(), paid.orderId(),
                UUID.randomUUID().toString(), paid.expiresAt(), paid.referenceId(), paid.mode()));
        var result = payments.status(1L, store.get(id).orderId());
        assertThat(result.paymentStatus()).isEqualTo("REVIEW");
        assertThat(result.orderStatus()).isEqualTo("PENDING");
    }
    @Test void paymentStatusAndResumeEnforceOwnership() throws Exception {
        UUID id = reserve();
        assertThatThrownBy(() -> payments.status(2L, store.get(id).orderId()))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("404");
        assertThatThrownBy(() -> payments.resume(2L, store.get(id).orderId()))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        verify(stripe, never()).create(any());
    }
}
