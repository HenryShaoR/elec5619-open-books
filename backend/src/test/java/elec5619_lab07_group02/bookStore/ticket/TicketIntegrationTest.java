package elec5619_lab07_group02.bookStore.ticket;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.*;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.*;
import elec5619_lab07_group02.bookStore.service.*;
import elec5619_lab07_group02.bookStore.sell.*;
import elec5619_lab07_group02.bookStore.payments.*;
import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;
import elec5619_lab07_group02.bookStore.exception.LoginException;

/** Every migration plus real joined inheritance, transactions, and concurrent decisions. */
@SpringBootTest(classes = TicketIntegrationTest.TestApp.class, properties = {
    "spring.config.location=optional:classpath:ticket-test.properties",
    "spring.jpa.hibernate.ddl-auto=validate", "spring.jpa.open-in-view=false",
    "spring.data.redis.repositories.enabled=false"
})
@EnabledIf("postgresAvailable")
class TicketIntegrationTest {
    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = {User.class, Ticket.class})
    @EnableJpaRepositories(basePackageClasses = {UserRepository.class, TicketRepository.class, SellListingRepository.class})
    @Import({TicketService.class, TicketDataRepository.class, BookReturnRepository.class,
        BookReturnTicketHandler.class, BookRefundTicketHandler.class, SellBookTicketHandler.class,
        GeneralTicketHandler.class, SellService.class, SellerConnectService.class, SellerPaymentRepository.class})
    static class TestApp {}

    static PostgreSQLContainer<?> postgres;
    static final String schema = "ticket_test_" + UUID.randomUUID().toString().replace("-", "");
    static boolean postgresAvailable() {
        return System.getenv("PAYMENTS_TEST_DB_URL") != null || DockerClientFactory.instance().isDockerAvailable();
    }
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) {
        String url = System.getenv("PAYMENTS_TEST_DB_URL");
        String user = System.getenv().getOrDefault("PAYMENTS_TEST_DB_USER", "postgres");
        String password = System.getenv().getOrDefault("PAYMENTS_TEST_DB_PASSWORD", "");
        if (url == null) {
            postgres = new PostgreSQLContainer<>("postgres:17-alpine"); postgres.start();
            url = postgres.getJdbcUrl(); user = postgres.getUsername(); password = postgres.getPassword();
        }
        String isolated = url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema;
        String dbUser = user, dbPassword = password;
        registry.add("spring.datasource.url", () -> isolated);
        registry.add("spring.datasource.username", () -> dbUser);
        registry.add("spring.datasource.password", () -> dbPassword);
        registry.add("spring.flyway.schemas", () -> schema);
        registry.add("spring.flyway.default-schema", () -> schema);
        registry.add("spring.flyway.create-schemas", () -> true);
    }
    @AfterAll static void stopContainer() { if (postgres != null) postgres.stop(); }

    @Autowired TicketService service;
    @Autowired TicketDataRepository data;
    @Autowired BookReturnRepository returns;
    @Autowired TicketRepository tickets;
    @Autowired UserRepository users;
    @Autowired BookEditionRepository editions;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean LoginService accounts;
    @MockitoBean StripeGateway stripe;
    @MockitoBean StripeConnectGateway connect;
    @Autowired SellerPaymentRepository sellerPayments;
    @Autowired SellerConnectService connectService;
    @MockitoBean BookAdminService catalogue;
    @MockitoBean BookFormatService formats;
    @MockitoBean Clock clock;
    static final Instant NOW = Instant.now();
    User admin;

    @BeforeEach void seed() throws Exception {
        when(clock.instant()).thenReturn(NOW);
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        jdbc.execute("TRUNCATE users, book_edition, authors, stripe_webhook_events RESTART IDENTITY CASCADE");
        jdbc.update("INSERT INTO users(email, username, role) VALUES ('buyer@test.com','Buyer','USER'), ('other@test.com','Other','USER'), ('admin@test.com','Admin','ADMIN')");
        jdbc.update("INSERT INTO book_edition(title, isbn13, book_type) VALUES ('Dune','9780441172719','PHYSICAL'), ('Digital','9781234567897','EBOOK'), ('Audio','9781234567804','AUDIOBOOK')");
        jdbc.update("INSERT INTO book_copies(edition_id, uploaded_by, buy_price, rent_price, status) VALUES (1,2,30,4,'RENTED'), (1,2,30,4,'SOLD'), (2,2,10,NULL,'SOLD'), (3,2,10,NULL,'SOLD')");
        UUID attempt = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO orders(user_id, total_amount, order_status, payment_id, stripe_charger_id,
                amount, currency, status, created_at, paid_at)
            VALUES (1,80,'PAID',?,'ch_paid',8000,'aud','SUCCEEDED',now(),?)
            """, attempt.toString(), Timestamp.from(NOW.minusSeconds(8 * 86400)));
        jdbc.update("""
            INSERT INTO payment_attempts(id, order_id, status, amount_cents, currency, livemode,
                idempotency_key, payment_intent_id, success_url, cancel_url, expires_at)
            VALUES (?,1,'SUCCEEDED',8000,'aud',false,'ticket-test-payment','pi_paid','http://localhost/ok','http://localhost/cancel',now())
            """, attempt);
        jdbc.update("""
            INSERT INTO order_books(book_id, order_id, actual_price, transaction_mode, borrow_rent_price)
            VALUES (1,1,30,'borrow',4),(2,1,30,'buy',NULL),(3,1,10,'buy',NULL),(4,1,10,'buy',NULL)
            """);
        when(accounts.requireAccount(anyLong())).thenAnswer(invocation -> {
            User user = users.findById(invocation.getArgument(0, Long.class)).orElseThrow(LoginException::notSignedIn);
            if (user.getStatus() != User.Status.ACTIVE) throw LoginException.accountSuspended();
            return user;
        });
        admin = users.findById(3L).orElseThrow();
        jdbc.update("INSERT INTO seller_connect_accounts(user_id,request_id,account_id,ready) VALUES (1,?,'acct_seller',true)", UUID.randomUUID());
        when(connect.enabled()).thenReturn(true);
        when(connect.ready("acct_seller",1)).thenReturn(true);
        when(formats.classifyIsbn(anyString())).thenReturn("PAPER");
        when(catalogue.lookupCandidateByIsbn(anyString())).thenReturn(Optional.of(new BookCandidateDto(
            "Dune", List.of("Frank Herbert"), "9780441172719", 400, "A book", null, "1965", "Publisher", "local")));
    }
    TicketResponse draft(Ticket.Type type, long copy) {
        return service.create(1, new TicketRequests.Create(type, "Request", null, 1L, copy,
                type == Ticket.Type.REFUND ? new BigDecimal("20.00") : null, null, null));
    }
    TicketResponse open(Ticket.Type type, long copy) {
        var draft = draft(type, copy); return service.submit(1, draft.id(), draft.version());
    }
    TicketResponse approve(TicketResponse ticket, String amount, boolean received) {
        return service.resolve(ticket.id(), admin, new TicketRequests.Resolve(ticket.version(), Ticket.Resolution.APPROVED,
                "Reviewed", amount == null ? null : new BigDecimal(amount), received,
                ticket.type() == Ticket.Type.SELL ? new elec5619_lab07_group02.bookStore.dto.request.CopyRequest(false, new BigDecimal("24.50"), new BigDecimal("3.50"), 1) : null));
    }
    long count(String table) { return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class); }
    String string(String sql) { return jdbc.queryForObject(sql, String.class); }

    @Test void upgradesMainV21WithoutRepairAndPreservesTagsAndHistoricalRefunds(
            @org.junit.jupiter.api.io.TempDir java.nio.file.Path baseline) throws Exception {
        // Freeze main's V21 independently of the current migration numbering.
        // Replacing its file with a different V21 must fail this upgrade test.
        var resources = new org.springframework.core.io.support.PathMatchingResourcePatternResolver();
        for (var resource : resources.getResources("classpath:db/migration/V*.sql")) {
            String name = resource.getFilename();
            int version = Integer.parseInt(name.substring(1, name.indexOf("__")));
            if (version <= 20) try (var input = resource.getInputStream()) {
                java.nio.file.Files.copy(input, baseline.resolve(name));
            }
        }
        try (var input = resources.getResource("classpath:migration/main-v21/V21__book_tags.sql").getInputStream()) {
            java.nio.file.Files.copy(input, baseline.resolve("V21__book_tags.sql"));
        }
        String legacySchema = "ticket_upgrade_" + UUID.randomUUID().toString().replace("-", "");
        jdbc.execute("CREATE SCHEMA " + legacySchema);
        try (var connection = jdbc.getDataSource().getConnection()) {
            String originalSchema = connection.getSchema();
            try {
                connection.setSchema(legacySchema);
                var source = new org.springframework.jdbc.datasource.SingleConnectionDataSource(connection, true);
                var old = new JdbcTemplate(source);
                org.flywaydb.core.Flyway.configure().dataSource(source).schemas(legacySchema).defaultSchema(legacySchema)
                        .locations("filesystem:" + baseline).load().migrate();
                old.update("INSERT INTO users(email,username) VALUES ('legacy@test.com','Legacy')");
                old.update("INSERT INTO book_edition(title,isbn13,book_type) VALUES ('Legacy book','9780441172719','PHYSICAL')");
                old.update("INSERT INTO book_tags(edition_id,tag) VALUES (1,'FICTION')");
                old.update("INSERT INTO book_copies(edition_id,uploaded_by,buy_price,rent_price) VALUES (1,1,30,4),(1,1,30,4)");
                old.update("INSERT INTO orders(user_id,total_amount,order_status) VALUES (1,60,'PAID')");
                old.update("INSERT INTO order_books(book_id,order_id,actual_price,transaction_mode,borrow_rent_price) VALUES (1,1,30,'borrow',4),(2,1,30,'borrow',4)");
                for (int copy = 1; copy <= 2; copy++) old.update("""
                    INSERT INTO book_returns(id,order_id,book_id,returned_by,borrowed_at,returned_at,
                        book_price,rent_price,borrowed_weeks,refund_cents,currency,stripe_charge_id,status,attempts,created_at)
                    VALUES (?,1,?,1,now()-interval '3 days',now()-interval '2 days',30,4,1,2600,'aud','ch_legacy','REQUESTED',?,now()-interval '2 days')
                    """, UUID.randomUUID(), copy, copy == 1 ? 0 : 2);

                org.flywaydb.core.Flyway.configure().dataSource(source).schemas(legacySchema).defaultSchema(legacySchema)
                        .load().migrate();

                assertThat(old.queryForObject("SELECT description FROM flyway_schema_history WHERE version='21'", String.class))
                        .isEqualTo("book tags");
                assertThat(old.queryForObject("SELECT tag FROM book_tags", String.class)).isEqualTo("FICTION");
                assertThat(old.queryForObject("SELECT count(*) FROM tickets", Long.class)).isZero();
                assertThat(old.queryForObject("SELECT count(*) FROM seller_payments", Long.class)).isZero();
                assertThat(old.queryForObject("SELECT count(*) FROM book_returns", Long.class)).isEqualTo(2);
                assertThat(old.queryForObject("SELECT first_attempt_at IS NULL FROM book_returns WHERE book_id=1", Boolean.class)).isTrue();
                assertThat(old.queryForObject("SELECT first_attempt_at = created_at FROM book_returns WHERE book_id=2", Boolean.class)).isTrue();
            } finally {
                connection.setSchema(originalSchema);
            }
        } finally {
            jdbc.execute("DROP SCHEMA " + legacySchema + " CASCADE");
        }
    }

    @Test void delayedFirstRefundAndReturnAttemptsUseClaimTimeAndKeepItOnRetry() throws Exception {
        var refund = approve(open(Ticket.Type.REFUND, 2), "12.34", false);
        var returned = approve(open(Ticket.Type.RETURN, 1), "22", true);
        jdbc.update("UPDATE ticket_refunds SET created_at = now() - interval '2 days'");
        jdbc.update("UPDATE book_returns SET created_at = now() - interval '2 days'");
        when(stripe.configured()).thenReturn(true);
        when(stripe.refundTicket(any())).thenReturn(new StripeGateway.RefundResult("re_delayed_ticket", "pending"));
        when(stripe.refundBookReturn(any())).thenReturn(new StripeGateway.RefundResult("re_delayed_return", "pending"));
        var refundWorker = new TicketRefundWorker(data, stripe, clock);
        var returnWorker = new BookReturnRefundWorker(returns, stripe, clock);
        refundWorker.refunds();
        returnWorker.refunds();
        assertThat(service.get(1, refund.id()).refundStatus()).isEqualTo("PENDING");
        assertThat(service.get(1, returned.id()).refundStatus()).isEqualTo("PENDING");
        for (String table : List.of("ticket_refunds", "book_returns")) {
            assertThat(jdbc.queryForObject("SELECT first_attempt_at > created_at + interval '1 day' FROM " + table, Boolean.class)).isTrue();
            jdbc.update("UPDATE " + table + " SET next_attempt_at = now() - interval '1 second'");
        }
        var refundFirst = jdbc.queryForObject("SELECT first_attempt_at FROM ticket_refunds", Timestamp.class);
        var returnFirst = jdbc.queryForObject("SELECT first_attempt_at FROM book_returns", Timestamp.class);
        refundWorker.refunds();
        returnWorker.refunds();
        assertThat(jdbc.queryForObject("SELECT first_attempt_at FROM ticket_refunds", Timestamp.class)).isEqualTo(refundFirst);
        assertThat(jdbc.queryForObject("SELECT first_attempt_at FROM book_returns", Timestamp.class)).isEqualTo(returnFirst);
        verify(stripe, times(2)).refundTicket(any());
        verify(stripe, times(2)).refundBookReturn(any());
    }

    @Test void simultaneousApprovalsForDifferentItemsCannotExceedTheOrderBalance() throws Exception {
        var refund = open(Ticket.Type.REFUND, 2);
        var returned = open(Ticket.Type.RETURN, 1);
        // Each approval fits by itself; their combined amount does not.
        jdbc.update("UPDATE orders SET amount=3000 WHERE order_id=1");
        var pool = Executors.newFixedThreadPool(2);
        try {
            var start = new CountDownLatch(1);
            var a = pool.submit(() -> { start.await(); try { approve(refund, "20", false); return true; }
                catch (ResponseStatusException conflict) { return false; } });
            var b = pool.submit(() -> { start.await(); try { approve(returned, "22", true); return true; }
                catch (ResponseStatusException conflict) { return false; } });
            start.countDown();
            assertThat(List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS))).containsExactlyInAnyOrder(true, false);
            assertThat(data.orderRefunds(1)).isLessThanOrEqualTo(3000);
            assertThat(count("ticket_refunds") + count("book_returns")).isEqualTo(1);
        } finally { pool.shutdownNow(); }
    }

    @Test void approvalRacingCancellationClosesOnceWithoutDuplicatePayment() throws Exception {
        var open = open(Ticket.Type.REFUND, 2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var start = new CountDownLatch(1);
            var a = pool.submit(() -> { start.await(); try { approve(open, "20", false); return true; }
                catch (ResponseStatusException conflict) { return false; } });
            var b = pool.submit(() -> { start.await(); try { service.cancel(1, open.id(), open.version()); return true; }
                catch (ResponseStatusException conflict) { return false; } });
            start.countDown();
            assertThat(List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS))).containsExactlyInAnyOrder(true, false);
            var closed = service.get(1, open.id());
            assertThat(closed.state()).isEqualTo(Ticket.State.CLOSED);
            assertThat(count("ticket_refunds")).isEqualTo(closed.resolution() == Ticket.Resolution.APPROVED ? 1 : 0);
        } finally { pool.shutdownNow(); }
    }

    @Test void draftIsPrivateOpenCanBeEditedAndCancelledButClosedCannotReopen() {
        var draft = service.create(1, new TicketRequests.Create(Ticket.Type.GENERAL, "Help", "Question", null,null,null,null,null));
        assertThat(draft.state()).isEqualTo(Ticket.State.DRAFT);
        assertThat(service.adminList(Ticket.Type.GENERAL, Ticket.State.OPEN)).isEmpty();
        assertThatThrownBy(() -> service.adminGet(draft.id())).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.get(2, draft.id())).isInstanceOf(ResponseStatusException.class);
        var opened = service.submit(1, draft.id(), draft.version());
        var edited = service.edit(1, opened.id(), new TicketRequests.Edit(opened.version(), "Updated", "More details", null,null,null));
        assertThat(edited.version()).isGreaterThan(opened.version());
        assertThatThrownBy(() -> service.resolve(opened.id(), admin, new TicketRequests.Resolve(opened.version(), Ticket.Resolution.RESOLVED, null,null,null)))
            .hasMessageContaining("changed");
        var closed = service.cancel(1, edited.id(), edited.version());
        assertThat(closed.resolution()).isEqualTo(Ticket.Resolution.CANCELLED);
        assertThatThrownBy(() -> service.edit(1, closed.id(), new TicketRequests.Edit(closed.version(), "Again", "Again", null,null,null))).hasMessageContaining("Closed tickets");
        assertThatThrownBy(() -> service.submit(1, closed.id(), closed.version())).hasMessageContaining("Only Draft");
    }
    @Test void missingSubjectMayBeSavedAsDraftButCannotBeSubmitted() {
        var draft = service.create(1, new TicketRequests.Create(Ticket.Type.GENERAL, "", "", null,null,null,null,null));
        assertThatThrownBy(() -> service.submit(1, draft.id(), draft.version())).hasMessageContaining("Enter a subject before submitting");
        assertThat(service.get(1, draft.id()).state()).isEqualTo(Ticket.State.DRAFT);
    }
    @Test void generalTicketsHaveFinalDecisionsAndNoPaymentEffects() {
        var draft = service.create(1, new TicketRequests.Create(Ticket.Type.GENERAL, "Help", null, null,null,null,null,null));
        var open = service.submit(1, draft.id(), draft.version());
        var result = service.resolve(open.id(), admin, new TicketRequests.Resolve(open.version(), Ticket.Resolution.RESOLVED, "Answer",null,null));
        assertThat(result.adminNote()).isEqualTo("Answer");
        assertThat(result.state()).isEqualTo(Ticket.State.CLOSED);
        assertThat(service.adminList(Ticket.Type.GENERAL, Ticket.State.CLOSED)).hasSize(1);
        assertThat(service.adminList(Ticket.Type.RETURN, Ticket.State.CLOSED)).isEmpty();
        verifyNoInteractions(stripe);
    }
    @Test void unauthorizedUsersAndDigitalCopiesCannotCreateFinancialTickets() {
        assertThatThrownBy(() -> service.create(2, new TicketRequests.Create(Ticket.Type.REFUND,"Refund","Reason",1L,2L,BigDecimal.ONE,null,null))).hasMessageContaining("not found");
        for (long copy : List.of(3L,4L)) for (var type : List.of(Ticket.Type.RETURN, Ticket.Type.REFUND))
            assertThatThrownBy(() -> draft(type, copy)).hasMessageContaining("eBooks and audiobooks");
        assertThatThrownBy(() -> draft(Ticket.Type.REFUND,1)).hasMessageContaining("Return ticket");
        assertThatThrownBy(() -> draft(Ticket.Type.RETURN,2)).hasMessageContaining("Only borrowed physical");
        assertThat(count("tickets")).isZero();
    }
    @Test void suspendedAccountCannotCreateTickets() {
        jdbc.update("UPDATE users SET status = 'SUSPENDED' WHERE id = 1");
        assertThatThrownBy(() -> draft(Ticket.Type.RETURN,1)).isInstanceOf(LoginException.class);
    }
    @Test void directServiceResolutionAlsoRequiresAnAdmin() {
        var open = open(Ticket.Type.REFUND,2);
        assertThatThrownBy(() -> service.resolve(open.id(), users.findById(2L).orElseThrow(), new TicketRequests.Resolve(open.version(), Ticket.Resolution.APPROVED,null,BigDecimal.ONE,false)))
            .isInstanceOf(LoginException.class);
        assertThat(count("ticket_refunds")).isZero();
    }
    @Test void duplicateActiveRequestsAreRejectedButRejectedRequestsCanBeRaisedAgain() {
        var first = open(Ticket.Type.REFUND,2);
        assertThatThrownBy(() -> draft(Ticket.Type.REFUND,2)).hasMessageContaining("already has");
        service.resolve(first.id(), admin, new TicketRequests.Resolve(first.version(), Ticket.Resolution.REJECTED,"Not approved",null,null));
        assertThat(draft(Ticket.Type.REFUND,2).state()).isEqualTo(Ticket.State.DRAFT);
        assertThat(count("ticket_refunds")).isZero();
    }
    @Test void borrowedReturnUsesFrozenRateAndRestocksExactlyOnce() throws Exception {
        var open = open(Ticket.Type.RETURN,1);
        jdbc.update("UPDATE book_copies SET buy_price = 99, rent_price = 19 WHERE copy_id = 1");
        var preview = service.preview(open.id());
        assertThat(preview.refundAmount()).isEqualByComparingTo("22.00");
        assertThat(preview.borrowedWeeks()).isEqualTo(2);
        assertThat(preview.weeklyRent()).isEqualByComparingTo("4.00");
        assertThatThrownBy(() -> approve(open,"22.00",false)).hasMessageContaining("physical receipt");
        assertThatThrownBy(() -> approve(open,"30.00",true)).hasMessageContaining("amount has changed");
        assertThat(count("book_returns")).isZero();
        var closed = approve(open,"22.00",true);
        assertThat(closed.refundStatus()).isEqualTo("REQUESTED");
        assertThat(closed.approvedAmount()).isEqualByComparingTo("22.00");
        assertThat(string("SELECT status FROM book_copies WHERE copy_id = 1")).isEqualTo("AVAILABLE");
        jdbc.update("UPDATE book_copies SET status = 'RENTED' WHERE copy_id = 1");
        assertThatThrownBy(() -> approve(open,"22.00",true)).isInstanceOf(ResponseStatusException.class);
        assertThat(string("SELECT status FROM book_copies WHERE copy_id = 1")).isEqualTo("RENTED");
        assertThat(count("book_returns")).isEqualTo(1);
        assertThatThrownBy(() -> draft(Ticket.Type.RETURN,1)).hasMessageContaining("already been returned");
        assertThatThrownBy(() -> draft(Ticket.Type.REFUND,1)).hasMessageContaining("Return ticket");
        verify(stripe, never()).refundBookReturn(any());
    }
    @Test void rentalWeeksCanConsumeTheDepositWithoutCallingStripe() {
        jdbc.update("UPDATE orders SET paid_at = ? WHERE order_id = 1", Timestamp.from(NOW.minusSeconds(100 * 86400)));
        var closed = approve(open(Ticket.Type.RETURN,1),"0",true);
        assertThat(closed.refundStatus()).isEqualTo("NO_REFUND");
        assertThat(returns.claimRefunds()).isEmpty();
        assertThat(string("SELECT status FROM book_copies WHERE copy_id = 1")).isEqualTo("AVAILABLE");
        verifyNoInteractions(stripe);
    }
    @Test void purchasedRefundUsesAdminAmountAndDoesNotRestock() {
        var closed = approve(open(Ticket.Type.REFUND,2),"12.34",false);
        assertThat(closed.expectedAmount()).isEqualByComparingTo("20.00");
        assertThat(closed.approvedAmount()).isEqualByComparingTo("12.34");
        assertThat(closed.refundStatus()).isEqualTo("REQUESTED");
        assertThat(closed.refundableAmount()).isEqualByComparingTo("17.66");
        assertThat(string("SELECT status FROM book_copies WHERE copy_id = 2")).isEqualTo("SOLD");
        assertThat(jdbc.queryForObject("SELECT refund_cents FROM ticket_refunds", Long.class)).isEqualTo(1234);
        assertThat(count("book_returns")).isZero();
    }
    @Test void purchasedRefundAcceptsZeroWithoutProviderWork() {
        assertThat(approve(open(Ticket.Type.REFUND,2),"0",false).refundStatus()).isEqualTo("NO_REFUND");
        assertThat(count("ticket_refunds")).isZero(); verifyNoInteractions(stripe);
    }
    @Test void rejectsOverRefundsAndAmountsWithFractionalCents() {
        var open = open(Ticket.Type.REFUND,2);
        assertThatThrownBy(() -> approve(open,"30.01",false)).hasMessageContaining("remaining price");
        assertThatThrownBy(() -> approve(open,"1.001",false)).hasMessageContaining("decimal places");
        approve(open,"10",false);
        var second = open(Ticket.Type.REFUND,2);
        assertThat(service.preview(second.id()).maxRefundAmount()).isEqualByComparingTo("20.00");
        assertThatThrownBy(() -> approve(second,"20.01",false)).hasMessageContaining("remaining price");
        approve(second,"20",false);
        assertThatThrownBy(() -> draft(Ticket.Type.REFUND,2)).hasMessageContaining("no remaining");
        assertThat(jdbc.queryForObject("SELECT sum(refund_cents) FROM ticket_refunds", Long.class)).isEqualTo(3000);
    }
    @Test void unverifiedPaymentCannotBeRefundedAndDoesNotCloseTicket() {
        var open = open(Ticket.Type.REFUND,2);
        jdbc.update("UPDATE orders SET stripe_charger_id = NULL WHERE order_id = 1");
        assertThatThrownBy(() -> approve(open,"10",false)).hasMessageContaining("verified Stripe payment");
        assertThat(service.get(1,open.id()).state()).isEqualTo(Ticket.State.OPEN);
        assertThat(count("ticket_refunds")).isZero();
    }
    @Test void recoveryRefundForTheSamePaymentReservesTheOrderBalance() {
        var open = open(Ticket.Type.REFUND,2);
        jdbc.update("""
            INSERT INTO payment_refunds(id,attempt_id,session_id,payment_intent_id,amount_cents,reason)
            SELECT ?,id,'cs_recover','pi_paid',8000,'recovery' FROM payment_attempts
            """, UUID.randomUUID());
        assertThatThrownBy(() -> approve(open,"1",false)).hasMessageContaining("exceed the amount paid");
        assertThat(count("ticket_refunds")).isZero();
    }
    @Test void concurrentApprovalsCannotPayTwice() throws Exception {
        var open = open(Ticket.Type.REFUND,2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var start = new CountDownLatch(1);
            Callable<Boolean> approve = () -> { start.await(); try { approve(open,"20",false); return true; } catch (ResponseStatusException expected) { return false; } };
            var a = executor.submit(approve); var b = executor.submit(approve); start.countDown();
            assertThat(List.of(a.get(15,TimeUnit.SECONDS),b.get(15,TimeUnit.SECONDS))).containsExactlyInAnyOrder(true,false);
            assertThat(count("ticket_refunds")).isEqualTo(1);
        } finally { executor.shutdownNow(); }
    }
    @Test void concurrentDraftsCannotCreateTwoRequestsForTheSameItem() throws Exception {
        var executor = Executors.newFixedThreadPool(2);
        try {
            var start = new CountDownLatch(1);
            Callable<Boolean> create = () -> { start.await(); try { draft(Ticket.Type.REFUND,2); return true; } catch (ResponseStatusException expected) { return false; } };
            var a = executor.submit(create); var b = executor.submit(create); start.countDown();
            assertThat(List.of(a.get(15,TimeUnit.SECONDS),b.get(15,TimeUnit.SECONDS))).containsExactlyInAnyOrder(true,false);
            assertThat(count("tickets")).isEqualTo(1);
        } finally { executor.shutdownNow(); }
    }
    @Test void sellApprovalBuysOneStoreOwnedCopyAtSeparateResalePricesAndReusesIsbn() {
        var draft = service.create(1,new TicketRequests.Create(Ticket.Type.SELL,"Sell Dune","Pre-owned copy",null,null,null,"0441172717",new BigDecimal("15")));
        var open = service.submit(1,draft.id(),draft.version());
        assertThat(count("book_copies")).isEqualTo(4);
        var closed = approve(open,null,false);
        assertThat(closed.listingId()).isNotNull();
        assertThat(count("book_copies")).isEqualTo(5);
        assertThat(count("book_edition")).isEqualTo(3);
        assertThat(jdbc.queryForMap("SELECT edition_id, uploaded_by, status, buy_price, rent_price FROM book_copies WHERE copy_id = ?",closed.listingId()))
            .containsEntry("edition_id",1L).containsEntry("uploaded_by",3L).containsEntry("status","AVAILABLE")
            .containsEntry("buy_price",new BigDecimal("24.50")).containsEntry("rent_price",new BigDecimal("3.50"));
        assertThat(closed.sellerPayment().amount()).isEqualByComparingTo("15.00");
        assertThat(closed.sellerPayment().status()).isEqualTo("REQUESTED");
        assertThat(count("seller_payments")).isEqualTo(1);
        assertThatThrownBy(() -> approve(open,null,false)).isInstanceOf(ResponseStatusException.class);
        assertThat(count("book_copies")).isEqualTo(5);
    }
    @Test void openSellTicketCannotChangeItsBookButCanChangePrice() {
        var draft = service.create(1,new TicketRequests.Create(Ticket.Type.SELL,"Sell Dune",null,null,null,null,"9780441172719",new BigDecimal("15")));
        var open = service.submit(1,draft.id(),draft.version());
        assertThatThrownBy(() -> service.edit(1,open.id(),new TicketRequests.Edit(open.version(),"Sell","Updated",null,"9781234567897",BigDecimal.TEN))).hasMessageContaining("cannot be changed");
        assertThat(service.edit(1,open.id(),new TicketRequests.Edit(open.version(),"Sell"," ",null,open.isbn(),BigDecimal.TEN)).price()).isEqualByComparingTo("10.00");
    }
    @Test void refundWorkersRunOutsideDecisionTransactionAndRetainTheirProviderReferences() throws Exception {
        var closed = approve(open(Ticket.Type.REFUND,2),"12.34",false);
        when(stripe.configured()).thenReturn(true);
        when(stripe.refundTicket(any())).thenAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            return new StripeGateway.RefundResult("re_ticket", "pending");
        });
        var worker = new TicketRefundWorker(data,stripe,clock); worker.refunds();
        assertThat(service.get(1,closed.id()).refundStatus()).isEqualTo("PENDING");
        jdbc.update("UPDATE ticket_refunds SET next_attempt_at = now() - interval '1 second'");
        when(stripe.refundTicket(any())).thenAnswer(invocation -> {
            assertThat(invocation.getArgument(0,TicketDataRepository.Refund.class).providerId()).isEqualTo("re_ticket");
            return new StripeGateway.RefundResult("re_ticket","succeeded");
        });
        worker.refunds();
        assertThat(service.get(1,closed.id()).refundStatus()).isEqualTo("SUCCEEDED");
        assertThat(service.get(1,closed.id()).state()).isEqualTo(Ticket.State.CLOSED);
    }
    @Test void historicalReturnRefundsContinueToBeProcessed() throws Exception {
        var open = open(Ticket.Type.RETURN,1); approve(open,"22",true);
        when(stripe.configured()).thenReturn(true);
        when(stripe.refundBookReturn(any())).thenReturn(new StripeGateway.RefundResult("re_return","succeeded"));
        new BookReturnRefundWorker(returns,stripe,clock).refunds();
        assertThat(service.get(1,open.id()).refundStatus()).isEqualTo("SUCCEEDED");
    }
    @Test void sellApprovalRequiresReadyAccountAndOnePreOwnedCopy() throws Exception {
        var draft = service.create(1,new TicketRequests.Create(Ticket.Type.SELL,"Sell",null,null,null,null,"9780441172719",new BigDecimal("15")));
        var open = service.submit(1,draft.id(),draft.version());
        assertThatThrownBy(() -> service.resolve(open.id(),admin,new TicketRequests.Resolve(open.version(),Ticket.Resolution.APPROVED,null,null,null)))
            .hasMessageContaining("Add Copies");
        var two = new elec5619_lab07_group02.bookStore.dto.request.CopyRequest(false,BigDecimal.TEN,null,2);
        assertThatThrownBy(() -> service.resolve(open.id(),admin,new TicketRequests.Resolve(open.version(),Ticket.Resolution.APPROVED,null,null,null,two)))
            .hasMessageContaining("exactly one pre-owned");
        var brandNew = new elec5619_lab07_group02.bookStore.dto.request.CopyRequest(true,BigDecimal.TEN,null,1);
        assertThatThrownBy(() -> service.resolve(open.id(),admin,new TicketRequests.Resolve(open.version(),Ticket.Resolution.APPROVED,null,null,null,brandNew)))
            .hasMessageContaining("exactly one pre-owned");
        when(connect.ready("acct_seller",1)).thenReturn(false);
        assertThatThrownBy(() -> approve(open,null,false)).hasMessageContaining("finish Stripe payout setup");
        assertThat(count("seller_payments")).isZero();
        assertThat(count("book_copies")).isEqualTo(4);
        assertThat(service.get(1,open.id()).state()).isEqualTo(Ticket.State.OPEN);
    }
    @Test void sellerTransferRunsAfterCommitAndConcurrentRetriesPayOnlyOnce() throws Exception {
        var draft = service.create(1,new TicketRequests.Create(Ticket.Type.SELL,"Sell",null,null,null,null,"9780441172719",new BigDecimal("15")));
        var open = service.submit(1,draft.id(),draft.version());
        approve(open,null,false);
        when(connect.transfer(any())).thenAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            assertThat(count("seller_payments")).isEqualTo(1);
            assertThat(count("book_copies")).isEqualTo(5);
            var payment = invocation.getArgument(0,SellerPaymentRepository.Payment.class);
            assertThat(payment.cents()).isEqualTo(1500);
            assertThat(payment.destination()).isEqualTo("acct_seller");
            return "tr_seller";
        });
        var processor = new SellerPaymentProcessor(sellerPayments,connect,clock);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var latch = new CountDownLatch(1);
            var a = pool.submit(() -> { latch.await(); processor.payNow(open.id()); return true; });
            var b = pool.submit(() -> { latch.await(); processor.payNow(open.id()); return true; });
            latch.countDown(); a.get(10,TimeUnit.SECONDS); b.get(10,TimeUnit.SECONDS);
        } finally { pool.shutdownNow(); }
        verify(connect,times(1)).transfer(any());
        assertThat(service.get(1,open.id()).sellerPayment().status()).isEqualTo("SUCCEEDED");
        assertThat(service.get(1,open.id()).sellerPayment().transferId()).isEqualTo("tr_seller");
    }
    @Test void lostSellerTransferResponseRetriesTheSameFrozenPayment() throws Exception {
        var draft = service.create(1,new TicketRequests.Create(Ticket.Type.SELL,"Sell",null,null,null,null,"9780441172719",new BigDecimal("15")));
        var open = service.submit(1,draft.id(),draft.version()); approve(open,null,false);
        var processor = new SellerPaymentProcessor(sellerPayments,connect,clock);
        when(connect.transfer(any())).thenThrow(new IllegalStateException("Response lost"));
        processor.payNow(open.id());
        var original = sellerPayments.forTicket(open.id()).orElseThrow();
        assertThat(original.status()).isEqualTo("REQUESTED");
        assertThat(original.error()).isNotBlank();
        jdbc.update("UPDATE seller_payments SET next_attempt_at = now() - INTERVAL '1 second'");
        doAnswer(invocation -> {
            var retried = invocation.getArgument(0,SellerPaymentRepository.Payment.class);
            assertThat(retried.id()).isEqualTo(original.id());
            assertThat(retried.cents()).isEqualTo(original.cents());
            assertThat(retried.destination()).isEqualTo(original.destination());
            return "tr_recovered";
        }).when(connect).transfer(any());
        processor.recover();
        assertThat(count("seller_payments")).isEqualTo(1);
        assertThat(count("book_copies")).isEqualTo(5);
        assertThat(sellerPayments.forTicket(open.id()).orElseThrow().status()).isEqualTo("SUCCEEDED");
    }
    @Test void oldUnknownSellerTransfersAreHeldForReview() throws Exception {
        var draft = service.create(1,new TicketRequests.Create(Ticket.Type.SELL,"Sell",null,null,null,null,"9780441172719",new BigDecimal("15")));
        var open = service.submit(1,draft.id(),draft.version()); approve(open,null,false);
        jdbc.update("UPDATE seller_payments SET first_attempt_at = ?, next_attempt_at = now() - INTERVAL '1 second'",Timestamp.from(NOW.minusSeconds(24 * 3600)));
        new SellerPaymentProcessor(sellerPayments,connect,clock).recover();
        assertThat(sellerPayments.forTicket(open.id()).orElseThrow().status()).isEqualTo("REVIEW");
        verify(connect,never()).transfer(any());
    }
    @Test void connectReturnParametersAreNeverAcceptedAsProofOfReadiness() throws Exception {
        when(connect.ready("acct_seller",1)).thenReturn(false);
        assertThat(connectService.status(1).ready()).isFalse();
        assertThat(sellerPayments.account(1).orElseThrow().ready()).isFalse();
        assertThatThrownBy(() -> connectService.requireReady(1)).hasMessageContaining("finish Stripe payout setup");
    }

    @Test void onboardingCreatesOneAccountForTheSessionUserAndReusesIt() throws Exception {
        when(connect.individual("acct_other",2)).thenReturn(true);
        when(connect.createAccount(argThat(user -> user.getId().equals(2L)),any())).thenReturn("acct_other");
        when(connect.onboarding("acct_other")).thenReturn("https://connect.stripe.com/setup/other");
        assertThat(connectService.onboarding(2).url()).isEqualTo("https://connect.stripe.com/setup/other");
        var prepared = sellerPayments.account(2).orElseThrow();
        assertThat(prepared.accountId()).isEqualTo("acct_other");
        connectService.onboarding(2);
        assertThat(sellerPayments.account(2).orElseThrow().requestId()).isEqualTo(prepared.requestId());
        verify(connect,times(1)).createAccount(argThat(user -> user.getId().equals(2L)),any());
        verify(connect,times(2)).onboarding("acct_other");
        assertThat(sellerPayments.account(1).orElseThrow().accountId()).isEqualTo("acct_seller");
    }

    @Test void unfinishedUnpaidBusinessSetupRestartsAsPersonalAndThenReusesTheNewAccount() throws Exception {
        jdbc.update("UPDATE seller_connect_accounts SET ready = false WHERE user_id = 1");
        var previous = sellerPayments.account(1).orElseThrow();
        when(connect.individual("acct_seller",1)).thenReturn(false);
        when(connect.ready("acct_seller",1)).thenReturn(false);
        when(connect.createAccount(argThat(user -> user.getId().equals(1L)),any())).thenReturn("acct_personal");
        when(connect.individual("acct_personal",1)).thenReturn(true);
        when(connect.onboarding("acct_personal")).thenReturn("https://connect.stripe.com/setup/personal");
        assertThat(connectService.onboarding(1).url()).isEqualTo("https://connect.stripe.com/setup/personal");
        var personal = sellerPayments.account(1).orElseThrow();
        assertThat(personal.requestId()).isNotEqualTo(previous.requestId());
        assertThat(personal.accountId()).isEqualTo("acct_personal");
        connectService.onboarding(1);
        verify(connect,times(1)).createAccount(any(),any());
        assertThat(sellerPayments.account(1).orElseThrow().requestId()).isEqualTo(personal.requestId());
    }
    @Test void personalSetupCannotReplaceAnAccountWithRecordedSellerPayments() throws Exception {
        var draft = service.create(1,new TicketRequests.Create(Ticket.Type.SELL,"Sell",null,null,null,null,"9780441172719",new BigDecimal("15")));
        var open = service.submit(1,draft.id(),draft.version()); approve(open,null,false);
        jdbc.update("UPDATE seller_connect_accounts SET ready = false WHERE user_id = 1");
        when(connect.individual("acct_seller",1)).thenReturn(false);
        when(connect.ready("acct_seller",1)).thenReturn(false);
        assertThatThrownBy(() -> connectService.onboarding(1)).hasMessageContaining("recorded payments");
        assertThat(sellerPayments.account(1).orElseThrow().accountId()).isEqualTo("acct_seller");
        assertThat(sellerPayments.forTicket(open.id()).orElseThrow().destination()).isEqualTo("acct_seller");
        verify(connect,never()).createAccount(any(),any());
    }

}
