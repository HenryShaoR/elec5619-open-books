package elec5619_lab07_group02.bookStore.payments;

import elec5619_lab07_group02.bookStore.repository.PaymentRepository;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Clock;
import java.time.ZoneOffset;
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
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository;
import elec5619_lab07_group02.bookStore.config.TimeConfig;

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
    @Import({PaymentRepository.class, PaymentService.class, CheckoutService.class, BookReturnRepository.class, TimeConfig.class})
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
    @Autowired PaymentRepository paymentRepository;
    @Autowired OrdersRepository orderRepository;
    @Autowired TransactionTemplate tx;
    @MockitoBean StripeGateway stripe;
    @Autowired BookReturnRepository returnRepository;
    @MockitoBean Clock clock;
    @Autowired elec5619_lab07_group02.bookStore.repository.UserBookshelfRepository shelves;
    @Autowired elec5619_lab07_group02.bookStore.repository.BookEditionRepository editions;
    private static final Instant RETURN_NOW = Instant.now();

    @AfterAll static void stopContainer() { if (postgres != null) postgres.stop(); }

    @BeforeEach void seed() {
        when(clock.instant()).thenReturn(RETURN_NOW);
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
        var a = paymentRepository.get(id);
        return new StripeGateway.Checkout(providerId, "https://checkout.stripe.com/test", paid ? "complete" : "open",
                paid ? "paid" : "unpaid", a.amount(), "aud", false, paid ? "pi_" + providerId : null,
                Long.toString(a.orderId()), id.toString(), a.expiresAt().getEpochSecond(), Long.toString(a.orderId()), "payment",
                paid ? "ch_" + providerId : null, paid ? Instant.parse("2026-10-17T07:00:00Z") : null);
    }
    Orders order(UUID attemptId) {
        return orderRepository.findById(paymentRepository.get(attemptId).orderId()).orElseThrow();
    }

    String string(String sql) { return jdbc.queryForObject(sql, String.class); }
    long count(String table) { return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class); }

    @Test void bookshelfRepositoryChecksBothBuyerAndEdition() {
        jdbc.update("INSERT INTO user_bookshelf(user_id, edition_id) VALUES (1, 1)");
        assertThat(shelves.existsByUserIdAndEditionId(1L, 1L)).isTrue();
        assertThat(shelves.existsByUserIdAndEditionId(2L, 1L)).isFalse();
        assertThat(shelves.findEditionIdsByUserIdAndEditionIdIn(1L, List.of(1L, 2L))).containsExactly(1L);
    }

    @Test void isbnLookupNormalizesIsbn10AndRejectsBlankInput() {
        jdbc.update("UPDATE book_edition SET isbn13 = '9780441172719'");
        assertThat(editions.findByIsbnAny(null)).isEmpty();
        assertThat(editions.findByIsbnAny(" ")).isEmpty();
        assertThat(editions.findByIsbnAny("---")).isEmpty();
        assertThat(editions.findByIsbnAny("0-441-17271-7")).get().extracting(e -> e.getTitle()).isEqualTo("Dune");
    }

    @Test void legacyOrderStatusKeepsHistoricalAmountsAndEnforcesOwnership() {
        jdbc.update("INSERT INTO orders(user_id,total_amount,order_status) VALUES (1,21.60,'PAID')");
        jdbc.update("INSERT INTO order_books(order_id,book_id,actual_price) VALUES (1,1,20)");
        var result = payments.status(1L, 1L);
        assertThat(result.paymentStatus()).isEqualTo("SUCCEEDED");
        assertThat(result.totalCents()).isEqualTo(2160);
        assertThat(result.subtotalCents()).isEqualTo(2000);
        assertThat(result.taxCents()).isZero();
        assertThat(result.currency()).isEqualTo("aud");
        assertThat(result.books()).singleElement().extracting(b -> b.bookTitle()).isEqualTo("Dune");
        assertThatThrownBy(() -> payments.status(2L, 1L)).hasMessageContaining("404");
    }

    @Test void checkoutAndResumeReuseSavedProviderSession() throws Exception {
        when(stripe.create(any())).thenAnswer(call -> session(((PaymentRepository.Attempt)call.getArgument(0)).id(), "cs_saved", false));
        var created = payments.checkout(1L, cart("20.00"), "checkout-test");
        var resumed = payments.resume(1L, created.orderId());
        assertThat(resumed.orderId()).isEqualTo(created.orderId());
        assertThat(resumed.checkoutUrl()).isEqualTo("https://checkout.stripe.com/test");
        verify(stripe, times(1)).create(any());
    }

    @Test void cancelBeforeSessionCreationReleasesReservedCopies() {
        UUID id = reserve();
        var result = payments.cancel(1L, paymentRepository.get(id).orderId());
        assertThat(result.orderStatus()).isEqualTo("CANCELLED");
        assertThat(string("SELECT status FROM book_copies")).isEqualTo("AVAILABLE");
    }

    @Test void unresolvedOldSessionCreationRequiresReviewInsteadOfReleasingInventory() throws Exception {
        UUID id = reserve();
        jdbc.update("UPDATE payment_attempts SET expires_at = now() + INTERVAL '20 minutes' WHERE id = ?", id);
        payments.ensureSession(id);
        assertThat(paymentRepository.get(id).status()).isEqualTo("REVIEW");
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("PENDING");
        verify(stripe, never()).create(any());
    }

    @Test void cancellationRetrievesCurrentSessionIfProviderExpiryRaces() throws Exception {
        UUID id = reserve();
        payments.apply(session(id, "cs_saved", false), null);
        when(stripe.configured()).thenReturn(true);
        when(stripe.expire("cs_saved")).thenThrow(new com.stripe.exception.ApiConnectionException("Race"));
        when(stripe.retrieve("cs_saved")).thenReturn(session(id, "cs_saved", true));
        assertThat(payments.cancel(1L, paymentRepository.get(id).orderId()).orderStatus()).isEqualTo("PAID");
        assertThat(string("SELECT status FROM book_copies")).isEqualTo("SOLD");
    }

    @Test void cancellationOutagePreservesReservationForSafeRetry() throws Exception {
        UUID id = reserve();
        payments.apply(session(id, "cs_saved", false), null);
        when(stripe.configured()).thenReturn(true);
        when(stripe.expire("cs_saved")).thenThrow(new com.stripe.exception.ApiConnectionException("Outage"));
        when(stripe.retrieve("cs_saved")).thenThrow(new com.stripe.exception.ApiConnectionException("Outage"));
        assertThatThrownBy(() -> payments.cancel(1L, paymentRepository.get(id).orderId())).hasMessageContaining("503");
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("PENDING");
    }

    @Test void completeUnpaidSessionWaitsForAsynchronousPayment() {
        UUID id = reserve();
        var s = session(id, "cs_async", false);
        payments.apply(new StripeGateway.Checkout(s.id(), s.url(), "complete", "unpaid", s.amount(), s.currency(),
                s.livemode(), s.intentId(), s.orderId(), s.attemptId(), s.expiresAt(), s.referenceId(), s.mode(), null, null), null);
        assertThat(paymentRepository.get(id).status()).isEqualTo("PROCESSING");
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("PENDING");
    }

    @Test void workerRetriesFailedWebhookAndMarksUnrelatedEventsComplete() {
        paymentRepository.ingest("evt_bad", "checkout.session.completed", "malformed json");
        paymentRepository.ingest("evt_other", "customer.created", "{}");
        when(stripe.configured()).thenReturn(true);
        new PaymentWorker(paymentRepository, stripe, payments, tx).processEvents();
        assertThat(string("SELECT status FROM stripe_webhook_events WHERE event_id='evt_bad'")).isEqualTo("PENDING");
        assertThat(string("SELECT status FROM stripe_webhook_events WHERE event_id='evt_other'")).isEqualTo("PROCESSED");
    }

    @Test void workerReconcilesAttemptWithoutSession() throws Exception {
        UUID id = reserve();
        jdbc.update("UPDATE payment_attempts SET next_check_at = now() - INTERVAL '1 minute'");
        when(stripe.configured()).thenReturn(true);
        when(stripe.create(any())).thenReturn(session(id, "cs_recovered", false));
        new PaymentWorker(paymentRepository, stripe, payments, tx).reconcile();
        assertThat(paymentRepository.get(id).sessionId()).isEqualTo("cs_recovered");
    }

    @Test void oldUnconfirmedRefundRequiresReviewWithoutCallingStripe() throws Exception {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", true), null);
        payments.apply(session(id, "cs_duplicate", true), null);
        jdbc.update("UPDATE payment_refunds SET created_at = now() - INTERVAL '24 hours'");
        when(stripe.configured()).thenReturn(true);
        new PaymentWorker(paymentRepository, stripe, payments, tx).refunds();
        assertThat(string("SELECT status FROM payment_refunds")).isEqualTo("REVIEW");
        verify(stripe, never()).refund(any());
    }

    @Test void refundProviderFailureLeavesDurableRetryState() throws Exception {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", true), null);
        payments.apply(session(id, "cs_duplicate", true), null);
        when(stripe.configured()).thenReturn(true);
        when(stripe.refund(any())).thenThrow(new com.stripe.exception.ApiConnectionException("Outage"));
        new PaymentWorker(paymentRepository, stripe, payments, tx).refunds();
        assertThat(string("SELECT status FROM payment_refunds")).isEqualTo("REQUESTED");
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("PAID");
    }

    @Test void retriesAndDifferentKeysForSameCartReuseOneAttempt() {
        UUID id = reserve();
        assertThat(checkout.reserve(1L, cart("20"), "request-456")).isEqualTo(id);
        assertThat(checkout.reserve(1L, cart("20.00"), "request-123")).isEqualTo(id);
        assertThat(count("orders")).isEqualTo(1);
        assertThat(paymentRepository.get(id).amount()).isEqualTo(2160);
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("PENDING");
        assertThatThrownBy(() -> checkout.reserve(1L, cart("0.01"), "request-123"))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }
    @Test void browserCannotChooseAPriceThatIsNotAListingPrice() {
        assertThatThrownBy(() -> checkout.reserve(1L, cart("0.01"), "request-123"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(count("orders")).isZero();
        assertThat(string("SELECT status FROM book_copies")).isEqualTo("AVAILABLE");
    }
    @Test void duplicateAndReorderedEventsCannotFulfillTwiceOrReleasePaidStock() {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", true), null);
        payments.apply(session(id, "cs_first", true), null);
        var a = paymentRepository.get(id);
        var expired = new StripeGateway.Checkout("cs_first", null, "expired", "unpaid", a.amount(), "aud", false, null,
                "1", id.toString(), a.expiresAt().getEpochSecond(), "1", "payment", null, null);
        payments.apply(expired, null);
        assertThat(paymentRepository.get(id).status()).isEqualTo("SUCCEEDED");
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("PAID");
        assertThat(string("SELECT status FROM book_copies")).isEqualTo("SOLD");
        assertThat(count("payment_refunds")).isZero();
    }
    @Test void additionalSuccessfulSessionCreatesOneDurableRefundWithoutChangingAcceptedPayment() {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", true), null);
        var second = session(id, "cs_second", true);
        var differentExpiry = new StripeGateway.Checkout(second.id(), second.url(), second.status(), second.paymentStatus(),
                second.amount(), second.currency(), second.livemode(), second.intentId(), second.orderId(), second.attemptId(),
                second.expiresAt() + 60, second.referenceId(), second.mode(), second.chargeId(), second.paidAt());
        payments.apply(differentExpiry, null);
        payments.apply(differentExpiry, null);
        assertThat(count("payment_refunds")).isEqualTo(1);
        assertThat(paymentRepository.get(id).intentId()).isEqualTo("pi_cs_first");
        assertThat(string("SELECT reason FROM payment_refunds")).contains("Additional");
    }
    @Test void amountMismatchGoesToReviewAndDoesNotFulfill() {
        UUID id = reserve(); var s = session(id, "cs_first", true);
        payments.apply(new StripeGateway.Checkout(s.id(), s.url(), s.status(), s.paymentStatus(), 1L, s.currency(),
                s.livemode(), s.intentId(), s.orderId(), s.attemptId(), s.expiresAt(), s.referenceId(), s.mode(), s.chargeId(), s.paidAt()), null);
        assertThat(paymentRepository.get(id).status()).isEqualTo("REVIEW");
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("PENDING");
    }
    @Test void expiryReleasesInventoryAndLatePaymentQueuesRefund() {
        UUID id = reserve(); var a = paymentRepository.get(id);
        payments.apply(new StripeGateway.Checkout("cs_first", null, "expired", "unpaid", a.amount(), "aud", false, null,
                "1", id.toString(), a.expiresAt().getEpochSecond(), "1", "payment", null, null), null);
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("CANCELLED");
        assertThat(string("SELECT status FROM book_copies")).isEqualTo("AVAILABLE");
        payments.apply(session(id, "cs_first", true), null);
        assertThat(paymentRepository.get(id).status()).isEqualTo("REFUND_PENDING");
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
        var received = new java.util.ArrayList<PaymentRepository.Attempt>();
        when(stripe.create(any())).thenAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            received.add(call.getArgument(0));
            if (received.size() == 1) throw new com.stripe.exception.ApiConnectionException("Simulated lost response");
            return session(id, "cs_recovered", false);
        });
        assertThatThrownBy(() -> payments.ensureSession(id)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        assertThat(paymentRepository.get(id).status()).isEqualTo("CREATING");
        payments.ensureSession(id);
        assertThat(received.get(0).key()).isEqualTo(received.get(1).key());
        assertThat(received.get(0).expiresAt()).isEqualTo(received.get(1).expiresAt());
        assertThat(paymentRepository.get(id).sessionId()).isEqualTo("cs_recovered");
        assertThat(count("orders")).isEqualTo(1);
    }
    @Test void duplicateInboxEventsAndExpiredWorkerLeasesAreRecoverable() {
        paymentRepository.ingest("evt_one", "checkout.session.completed", "{}");
        paymentRepository.ingest("evt_one", "checkout.session.completed", "{}");
        assertThat(count("stripe_webhook_events")).isEqualTo(1);
        assertThat(paymentRepository.claimEvents()).hasSize(1);
        assertThat(paymentRepository.claimEvents()).isEmpty();
        jdbc.update("UPDATE stripe_webhook_events SET next_attempt_at = now() - INTERVAL '1 minute'");
        assertThat(paymentRepository.claimEvents().getFirst().attempts()).isEqualTo(2);
    }
    @Test void failedLocalCommitRollsBackPaymentAndEventTogether() {
        UUID id = reserve();
        paymentRepository.ingest("evt_one", "checkout.session.completed", "{}");
        assertThatThrownBy(() -> tx.executeWithoutResult(t -> {
            payments.apply(session(id, "cs_first", true), "evt_one");
            throw new IllegalStateException("Simulated crash before commit");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("PENDING");
        assertThat(string("SELECT status FROM stripe_webhook_events")).isEqualTo("PENDING");
        payments.apply(session(id, "cs_first", true), "evt_one");
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("PAID");
        assertThat(string("SELECT status FROM stripe_webhook_events")).isEqualTo("PROCESSED");
    }
    @Test void durableWorkerConfirmsAndRefundWorkerTracksPendingUntilSucceeded() throws Exception {
        UUID id = reserve();
        paymentRepository.ingest("evt_one", "checkout.session.completed", "{\"data\":{\"object\":{\"id\":\"cs_first\"}}}");
        when(stripe.configured()).thenReturn(true);
        when(stripe.retrieve("cs_first")).thenReturn(session(id, "cs_first", true));
        var worker = new PaymentWorker(paymentRepository, stripe, payments, tx);
        worker.processEvents();
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("PAID");
        assertThat(string("SELECT status FROM stripe_webhook_events")).isEqualTo("PROCESSED");
        payments.apply(session(id, "cs_second", true), null);
        when(stripe.refund(any())).thenAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            var refund = (PaymentRepository.Refund) call.getArgument(0);
            return new StripeGateway.RefundResult("re_one", refund.providerId() == null ? "pending" : "succeeded");
        });
        worker.refunds();
        assertThat(string("SELECT status FROM payment_refunds")).isEqualTo("PENDING");
        jdbc.update("UPDATE payment_refunds SET next_attempt_at = now() - INTERVAL '1 minute'");
        worker.refunds();
        assertThat(string("SELECT status FROM payment_refunds")).isEqualTo("SUCCEEDED");
        assertThat(paymentRepository.get(id).intentId()).isEqualTo("pi_cs_first");
    }
    @Test void concurrentExpiryAndPaymentEitherKeepsPaidStockOrTracksARefund() throws Exception {
        UUID id = reserve(); var a = paymentRepository.get(id);
        var expired = new StripeGateway.Checkout("cs_first", null, "expired", "unpaid", a.amount(), "aud", false, null,
                "1", id.toString(), a.expiresAt().getEpochSecond(), "1", "payment", null, null);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            var payment = pool.submit(() -> { start.await(); payments.apply(session(id, "cs_first", true), null); return true; });
            var expiry = pool.submit(() -> { start.await(); payments.apply(expired, null); return true; });
            start.countDown(); payment.get(10, TimeUnit.SECONDS); expiry.get(10, TimeUnit.SECONDS);
        }
        var result = paymentRepository.get(id);
        if ("PAID".equals(result.orderStatus())) {
            assertThat(result.status()).isEqualTo("SUCCEEDED");
            assertThat(string("SELECT status FROM book_copies")).isEqualTo("SOLD");
            assertThat(count("payment_refunds")).isZero();
        } else {
            assertThat(result.orderStatus()).isEqualTo("CANCELLED");
            assertThat(result.status()).isEqualTo("REFUND_PENDING");
            assertThat(string("SELECT status FROM book_copies")).isEqualTo("AVAILABLE");
            assertThat(count("payment_refunds")).isEqualTo(1);
        }
    }
    @Test void returningBuyerConfirmsPaidSessionWithoutWebhookOrCancellation() throws Exception {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", false), null);
        assertThat(count("stripe_webhook_events")).isZero();
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("PENDING");
        when(stripe.retrieve("cs_first")).thenAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return session(id, "cs_first", true);
        });

        var result = payments.status(1L, paymentRepository.get(id).orderId());

        assertThat(result.paymentStatus()).isEqualTo("SUCCEEDED");
        assertThat(result.orderStatus()).isEqualTo("PAID");
        assertThat(string("SELECT status FROM book_copies")).isEqualTo("SOLD");
        verify(stripe, never()).expire(any());
        // A later webhook and another page visit reuse the confirmed payment.
        payments.apply(session(id, "cs_first", true), null);
        payments.status(1L, paymentRepository.get(id).orderId());
        verify(stripe, times(1)).retrieve("cs_first");
        assertThat(count("payment_refunds")).isZero();
    }
    @Test void statusPollingThrottlesProviderReadsAndNeverMarksUnpaidSessionsPaid() throws Exception {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", false), null);
        when(stripe.retrieve("cs_first")).thenReturn(session(id, "cs_first", false));
        long orderId = paymentRepository.get(id).orderId();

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
        long orderId = paymentRepository.get(id).orderId();
        assertThat(payments.status(1L, orderId).orderStatus()).isEqualTo("PENDING");
        assertThat(string("SELECT status FROM book_copies")).isEqualTo("SOLD");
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
                UUID.randomUUID().toString(), paid.expiresAt(), paid.referenceId(), paid.mode(), paid.chargeId(), paid.paidAt()));
        var result = payments.status(1L, paymentRepository.get(id).orderId());
        assertThat(result.paymentStatus()).isEqualTo("REVIEW");
        assertThat(result.orderStatus()).isEqualTo("PENDING");
    }
    @Test void orderStoresPaymentFieldsWithoutDuplicatingRows() {
        UUID id = reserve();
        Orders pending = order(id);
        assertThat(pending.getPaymentStatus()).isEqualTo(Orders.PaymentStatus.CREATING);
        assertThat(pending.getAmount()).isEqualTo(2160);
        assertThat(pending.getCurrency()).isEqualTo("aud");
        assertThat(pending.getCreatedAt()).isNotNull();
        assertThat(pending.getPaidAt()).isNull();
        assertThat(pending.getStripeChargerId()).isNull();
        assertThat(orderRepository.findById(paymentRepository.get(id).orderId()).orElseThrow().getPaymentId()).isEqualTo(id.toString());

        payments.apply(session(id, "cs_first", false), null);
        assertThat(order(id).getPaymentStatus()).isEqualTo(Orders.PaymentStatus.OPEN);
        payments.apply(session(id, "cs_first", true), null);
        payments.apply(session(id, "cs_first", true), null);

        Orders paid = orderRepository.findByStripeChargerId("ch_cs_first").getFirst();
        assertThat(paid.getPaymentId()).isEqualTo(id.toString());
        assertThat(paid.getPaymentStatus()).isEqualTo(Orders.PaymentStatus.SUCCEEDED);
        assertThat(paid.getPaidAt()).isEqualTo(Instant.parse("2026-10-17T07:00:00Z"));
        assertThat(paid.getCreatedAt()).isEqualTo(pending.getCreatedAt());
        assertThat(count("orders")).isEqualTo(1);
        tx.executeWithoutResult(t -> assertThat(orderRepository.findById(paymentRepository.get(id).orderId()).orElseThrow()
                .getStripeChargerId()).isEqualTo("ch_cs_first"));
    }
    @Test void orderPaymentExpiresAndLateRefundPreservesOriginalChargeFacts() throws Exception {
        UUID id = reserve(); var a = paymentRepository.get(id);
        payments.apply(new StripeGateway.Checkout("cs_first", null, "expired", "unpaid", a.amount(), "aud", false, null,
                "1", id.toString(), a.expiresAt().getEpochSecond(), "1", "payment", null, null), null);
        assertThat(order(id).getPaymentStatus()).isEqualTo(Orders.PaymentStatus.EXPIRED);
        payments.apply(session(id, "cs_first", true), null);
        assertThat(order(id).getPaymentStatus()).isEqualTo(Orders.PaymentStatus.REFUND_PENDING);
        when(stripe.configured()).thenReturn(true);
        when(stripe.refund(any())).thenReturn(new StripeGateway.RefundResult("re_one", "succeeded"));
        new PaymentWorker(paymentRepository, stripe, payments, tx).refunds();
        Orders refunded = order(id);
        assertThat(refunded.getPaymentStatus()).isEqualTo(Orders.PaymentStatus.REFUNDED);
        assertThat(refunded.getStripeChargerId()).isEqualTo("ch_cs_first");
        assertThat(refunded.getPaidAt()).isEqualTo(Instant.parse("2026-10-17T07:00:00Z"));
    }
    @Test void orderPaymentFieldsRollBackWhenConfirmationCannotCommit() {
        UUID id = reserve();
        assertThatThrownBy(() -> tx.executeWithoutResult(t -> {
            payments.apply(session(id, "cs_first", true), null);
            throw new IllegalStateException("Simulated commit failure");
        })).isInstanceOf(IllegalStateException.class);
        Orders payment = order(id);
        assertThat(payment.getPaymentStatus()).isEqualTo(Orders.PaymentStatus.CREATING);
        assertThat(payment.getPaidAt()).isNull();
        assertThat(payment.getStripeChargerId()).isNull();
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("PENDING");
    }
    @Test void existingSuccessfulPaymentCanReconcileMissingHistoricalChargeInformation() throws Exception {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", true), null);
        jdbc.update("UPDATE orders SET stripe_charger_id = NULL, paid_at = NULL");
        jdbc.update("UPDATE payment_attempts SET next_check_at = now() - INTERVAL '1 minute'");
        when(stripe.retrieve("cs_first")).thenReturn(session(id, "cs_first", true));
        var claimed = paymentRepository.claimReconciliation();
        assertThat(claimed).containsExactly(id);
        payments.reconcile(id);
        assertThat(order(id).getStripeChargerId()).isEqualTo("ch_cs_first");
        assertThat(order(id).getPaidAt()).isNotNull();
        assertThat(count("orders")).isEqualTo(1);
        assertThat(paymentRepository.get(id).orderStatus()).isEqualTo("PAID");
    }
    @Test void migrationBackfillsExistingAttemptsAndPreservesLegacyReferences() throws Exception {
        String legacySchema = "payment_migration_" + UUID.randomUUID().toString().replace("-", "");
        jdbc.execute("CREATE SCHEMA " + legacySchema);
        try (var connection = jdbc.getDataSource().getConnection()) {
            String originalSchema = connection.getSchema();
            try {
                connection.setSchema(legacySchema);
                var dataSource = new org.springframework.jdbc.datasource.SingleConnectionDataSource(connection, true);
                var old = new JdbcTemplate(dataSource);
                org.flywaydb.core.Flyway.configure().dataSource(dataSource).schemas(legacySchema).defaultSchema(legacySchema)
                        .target("11").load().migrate();
                old.update("INSERT INTO users(email, username) VALUES ('migration@example.com', 'buyer')");
                old.update("INSERT INTO orders(user_id,total_amount,order_status,payment_id) VALUES (1,20,'PAID','pi_existing'), (1,15,'PAID','pi_legacy'), (1,10,'PAID',NULL), (1,15,'PAID','pi_legacy')");
                UUID attemptId = UUID.randomUUID();
                old.update("""
                    INSERT INTO payment_attempts(id,order_id,status,amount_cents,currency,livemode,idempotency_key,
                    payment_intent_id,session_id,success_url,cancel_url,expires_at)
                    VALUES (?,1,'SUCCEEDED',2000,'aud',false,'migration-key','pi_existing','cs_existing','https://example.test/success','https://example.test/cancel',now())
                    """, attemptId);
                org.flywaydb.core.Flyway.configure().dataSource(dataSource).schemas(legacySchema).defaultSchema(legacySchema)
                        .target("12").load().migrate();
                assertThat(old.queryForObject("SELECT count(*) FROM payments", Long.class)).isEqualTo(2);
                assertThat(old.queryForObject("SELECT payment_id FROM orders WHERE order_id=1", String.class)).isEqualTo(attemptId.toString());
                assertThat(old.queryForObject("SELECT payment_id FROM orders WHERE order_id=2", String.class)).isEqualTo("pi_legacy");
                assertThat(old.queryForObject("SELECT payment_id FROM orders WHERE order_id=3", String.class)).isNull();
                assertThat(old.queryForObject("SELECT payment_intent_id FROM payment_attempts", String.class)).isEqualTo("pi_existing");
                assertThat(old.queryForObject("SELECT amount FROM payments WHERE payment_id=?", Long.class, attemptId.toString())).isEqualTo(2000);
                assertThat(old.queryForObject("SELECT count(*) FROM payments WHERE paid_at IS NOT NULL OR stripe_charger_id IS NOT NULL", Long.class)).isZero();
                assertThat(old.queryForList("SELECT column_name FROM information_schema.columns WHERE table_schema=? AND table_name='payments' ORDER BY ordinal_position", String.class, legacySchema))
                        .containsExactly("payment_id", "stripe_charger_id", "amount", "currency", "status", "created_at", "paid_at");

                old.update("""
                        UPDATE payments SET stripe_charger_id = 'ch_migrated',
                            paid_at = '2026-10-17T07:00:00Z', created_at = '2026-10-17T06:59:00Z'
                        WHERE payment_id = ?
                        """, attemptId.toString());
                old.update("UPDATE payments SET stripe_charger_id = 'ch_legacy' WHERE payment_id = 'pi_legacy'");

                // An unlinked payment must abort the move instead of silently losing data.
                old.update("INSERT INTO payments(payment_id,amount,currency,status) VALUES ('orphan',100,'aud','CREATING')");
                assertThatThrownBy(() -> org.flywaydb.core.Flyway.configure()
                        .dataSource(dataSource)
                        .schemas(legacySchema)
                        .defaultSchema(legacySchema)
                        .load()
                        .migrate())
                        .hasStackTraceContaining("Cannot migrate unlinked payments into orders");
                assertThat(old.queryForObject("SELECT count(*) FROM payments", Long.class)).isEqualTo(3);
                old.update("DELETE FROM payments WHERE payment_id = 'orphan'");

                org.flywaydb.core.Flyway.configure()
                        .dataSource(dataSource)
                        .schemas(legacySchema)
                        .defaultSchema(legacySchema)
                        .load()
                        .migrate();

                assertThat(old.queryForObject("SELECT to_regclass(?)", String.class, legacySchema + ".payments"))
                        .isNull();
                assertThat(old.queryForList("""
                        SELECT column_name FROM information_schema.columns
                        WHERE table_schema = ? AND table_name = 'orders'
                        """, String.class, legacySchema))
                        .contains("payment_id", "stripe_charger_id", "amount", "currency", "status", "created_at", "paid_at");
                var moved = old.queryForMap("""
                        SELECT payment_id, stripe_charger_id, amount, currency, status,
                               created_at, paid_at, order_status
                        FROM orders WHERE order_id = 1
                        """);
                assertThat(moved.get("payment_id")).isEqualTo(attemptId.toString());
                assertThat(moved.get("stripe_charger_id")).isEqualTo("ch_migrated");
                assertThat(moved.get("amount")).isEqualTo(2000L);
                assertThat(moved.get("currency")).isEqualTo("aud");
                assertThat(moved.get("status")).isEqualTo("SUCCEEDED");
                assertThat(moved.get("order_status")).isEqualTo("PAID");
                assertThat(((java.sql.Timestamp) moved.get("created_at")).toInstant())
                        .isEqualTo(Instant.parse("2026-10-17T06:59:00Z"));
                assertThat(((java.sql.Timestamp) moved.get("paid_at")).toInstant())
                        .isEqualTo(Instant.parse("2026-10-17T07:00:00Z"));
                assertThat(old.queryForObject("SELECT count(*) FROM orders WHERE stripe_charger_id = 'ch_legacy'", Long.class))
                        .isEqualTo(2);
                assertThat(old.queryForObject("SELECT payment_id FROM orders WHERE order_id = 3", String.class))
                        .isNull();
                assertThat(old.queryForObject("SELECT status FROM orders WHERE order_id = 3", String.class))
                        .isNull();
                assertThat(old.queryForObject("SELECT payment_intent_id FROM payment_attempts", String.class))
                        .isEqualTo("pi_existing");
            } finally {
                connection.setSchema(originalSchema);
            }
        } finally {
            jdbc.execute("DROP SCHEMA " + legacySchema + " CASCADE");
        }
    }
    @Test void paymentStatusAndResumeEnforceOwnership() throws Exception {
        UUID id = reserve();
        assertThatThrownBy(() -> payments.status(2L, paymentRepository.get(id).orderId()))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("404");
        assertThatThrownBy(() -> payments.resume(2L, paymentRepository.get(id).orderId()))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        assertThatThrownBy(() -> payments.cancel(2L, paymentRepository.get(id).orderId()))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("404");
        verify(stripe, never()).create(any());
    }

    @Test void buyerCanCancelPendingOrderAndReleaseInventory() throws Exception {
        UUID id = reserve();
        payments.apply(session(id, "cs_first", false), null);
        long orderId = paymentRepository.get(id).orderId();
        var a = paymentRepository.get(id);
        when(stripe.configured()).thenReturn(true);
        when(stripe.expire("cs_first")).thenReturn(new StripeGateway.Checkout("cs_first", null, "expired", "unpaid",
                a.amount(), "aud", false, null, Long.toString(orderId), id.toString(),
                a.expiresAt().getEpochSecond(), Long.toString(orderId), "payment", null, null));

        var result = payments.cancel(1L, orderId);

        assertThat(result.orderStatus()).isEqualTo("CANCELLED");
        assertThat(result.paymentStatus()).isEqualTo("EXPIRED");
        assertThat(result.books()).hasSize(1);
        assertThat(result.books().getFirst().bookTitle()).isEqualTo("Dune");
        assertThat(string("SELECT status FROM book_copies WHERE copy_id = 1")).isEqualTo("AVAILABLE");
        assertThatThrownBy(() -> payments.cancel(1L, orderId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Only pending orders can be cancelled");
    }
}
