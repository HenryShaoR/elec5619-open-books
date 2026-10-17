package elec5619_lab07_group02.bookStore.repository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import org.hibernate.Session;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import elec5619_lab07_group02.bookStore.model.BookCopy;
import elec5619_lab07_group02.bookStore.model.Orders;
import elec5619_lab07_group02.bookStore.model.PaymentAttempt;
import elec5619_lab07_group02.bookStore.model.PaymentRefund;
import elec5619_lab07_group02.bookStore.model.StripeWebhookEvent;
import elec5619_lab07_group02.bookStore.payments.StripeGateway;

/** Payment persistence through Hibernate; Stripe calls stay outside these transactions. */
@Repository
@Transactional
public class PaymentRepository {
    private final EntityManager entities;

    public PaymentRepository(EntityManager entities) {
        this.entities = entities;
    }

    public record Attempt(UUID id, long orderId, long userId, String status, long amount,
            String currency, boolean livemode, String key, String sessionId, String intentId,
            String url, String successUrl, String cancelUrl, Instant expiresAt, Instant createdAt,
            String orderStatus, long subtotal, long shipping, long tax) {}

    public record Inbox(String id, String type, String payload, int attempts) {}

    public record Refund(UUID id, UUID attemptId, String sessionId, String intentId, long amount,
            String providerId, int attempts, Instant createdAt) {}

    // Scalar projections always read current database values, including with Open EntityManager in View.
    private static final String ATTEMPT_VIEW = """
        select new elec5619_lab07_group02.bookStore.repository.PaymentRepository$Attempt(
            p.id, o.id, o.user.id, p.status, p.amountCents, p.currency, p.livemode,
            p.idempotencyKey, p.sessionId, p.paymentIntentId, p.checkoutUrl,
            p.successUrl, p.cancelUrl, p.expiresAt, p.createdAt,
            cast(o.orderStatus as String), coalesce(o.subtotalCents, 0L),
            coalesce(o.shippingCents, 0L), coalesce(o.taxCents, 0L))
        from PaymentAttempt p join p.order o
        """;

    @Transactional(readOnly = true)
    public Attempt get(UUID id) {
        return entities.createQuery(ATTEMPT_VIEW + " where p.id = :id", Attempt.class)
                .setParameter("id", id)
                .getSingleResult();
    }

    @Transactional(readOnly = true)
    public Attempt forOrder(long orderId, long buyerId) {
        return entities.createQuery(ATTEMPT_VIEW + " where o.id = :orderId and o.user.id = :buyerId", Attempt.class)
                .setParameter("orderId", orderId)
                .setParameter("buyerId", buyerId)
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Attempt lock(UUID id) {
        // Every confirmation/expiry/refund locks the order before its attempt.
        Long orderId = entities.createQuery("select p.order.id from PaymentAttempt p where p.id = :id", Long.class)
                .setParameter("id", id)
                .getSingleResult();
        entities.flush();
        Orders order = required(Orders.class, orderId);
        entities.refresh(order, LockModeType.PESSIMISTIC_WRITE);
        PaymentAttempt attempt = required(PaymentAttempt.class, id);
        entities.refresh(attempt, LockModeType.PESSIMISTIC_WRITE);
        return snapshot(attempt);
    }

    @Transactional(readOnly = true)
    public UUID existing(long buyerId, String key, String cartHash) {
        var rows = entities.createQuery("""
                select p.id, o.cartHash from PaymentAttempt p join p.order o
                where o.user.id = :buyerId and (o.checkoutKey = :key or o.orderStatus = :pending)
                order by case when o.checkoutKey = :key then 0 else 1 end
                """, Object[].class)
                .setParameter("buyerId", buyerId)
                .setParameter("key", key)
                .setParameter("pending", Orders.Status.PENDING)
                .setMaxResults(1)
                .getResultList();
        if (rows.isEmpty()) {
            return null;
        }
        Object[] row = rows.getFirst();
        if (!cartHash.equals(row[1])) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A different checkout is awaiting payment. Return to your original cart or wait for its reservation to expire before starting another checkout.");
        }
        return (UUID) row[0];
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public UUID create(long orderId, String key, String hash, long subtotal, long shipping,
            long tax, boolean live, String frontendBase) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(3600).truncatedTo(ChronoUnit.SECONDS);
        Orders order = required(Orders.class, orderId);
        order.initializeCheckout(key, hash, id.toString(), subtotal, shipping, tax, expiry, now);
        String returnUrl = frontendBase.replaceAll("/+$", "") + "/checkout/return?order_id=" + orderId;
        entities.persist(new PaymentAttempt(id, order, live, returnUrl,
                returnUrl + "&cancelled=true", expiry, now));
        return id;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void attach(Attempt a, StripeGateway.Checkout s) {
        PaymentAttempt attempt = required(PaymentAttempt.class, a.id());
        attempt.attach(s.id(), s.intentId(), s.url());
        Orders order = attempt.getOrder();
        if (order.getPaymentStatus() == Orders.PaymentStatus.CREATING) {
            order.setPaymentStatus(Orders.PaymentStatus.OPEN);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public boolean recordCharge(Attempt a, StripeGateway.Checkout s) {
        return required(Orders.class, a.orderId()).recordCharge(s.chargeId(), s.paidAt());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void state(UUID id, String status) {
        PaymentAttempt attempt = required(PaymentAttempt.class, id);
        attempt.changeState(status, null);
        attempt.getOrder().setPaymentStatus(Orders.PaymentStatus.valueOf(status));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void paid(Attempt a, String intentId) {
        PaymentAttempt attempt = required(PaymentAttempt.class, a.id());
        attempt.markPaid(intentId);
        attempt.getOrder().setOrderStatus(Orders.Status.PAID);
        attempt.getOrder().setPaymentStatus(Orders.PaymentStatus.SUCCEEDED);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void cancelAndRelease(Attempt a) {
        // Lock physical copies in primary-key order, as checkout reservation does.
        var copies = entities.createQuery("""
                select c from BookCopy c where c.id in
                    (select line.bookCopy.id from OrderBooks line where line.order.id = :orderId)
                order by c.id
                """, BookCopy.class)
                .setParameter("orderId", a.orderId())
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
        copies.forEach(copy -> copy.setAvailable(true));
        Orders order = required(Orders.class, a.orderId());
        if (order.getOrderStatus() == Orders.Status.PENDING) {
            order.setOrderStatus(Orders.Status.CANCELLED);
        }
        state(a.id(), "EXPIRED");
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void review(UUID id, String reason) {
        PaymentAttempt attempt = required(PaymentAttempt.class, id);
        attempt.changeState("REVIEW", reason);
        attempt.getOrder().setPaymentStatus(Orders.PaymentStatus.REVIEW);
    }

    public void ingest(String id, String type, String payload) {
        // HQL targets the entity. Hibernate generates the dialect-specific upsert,
        // keeping concurrent duplicate webhook deliveries harmless.
        Instant now = Instant.now();
        entities.unwrap(Session.class).createMutationQuery("""
                insert into StripeWebhookEvent
                    (id, eventType, payload, status, attempts, nextAttemptAt, receivedAt)
                values (:id, :type, :payload, 'PENDING', 0, :now, :now)
                on conflict do nothing
                """)
                .setParameter("id", id)
                .setParameter("type", type)
                .setParameter("payload", payload)
                .setParameter("now", now)
                .executeUpdate();
    }

    public List<Inbox> claimEvents() {
        Instant now = Instant.now();
        var events = skipLocked(entities.createQuery("""
                select e from StripeWebhookEvent e
                where e.status in ('PENDING', 'PROCESSING') and e.nextAttemptAt <= :now
                order by e.receivedAt, e.id
                """, StripeWebhookEvent.class).setParameter("now", now)).getResultList();
        return events.stream().map(event -> {
            event.claim(now);
            return new Inbox(event.getId(), event.getEventType(), event.getPayload(), event.getAttempts());
        }).toList();
    }

    public void completeEvent(String id) {
        StripeWebhookEvent event = locked(StripeWebhookEvent.class, id);
        if (event != null) {
            event.complete(Instant.now());
        }
    }

    public void failEvent(Inbox inbox) {
        StripeWebhookEvent event = locked(StripeWebhookEvent.class, inbox.id());
        if (event != null && "PROCESSING".equals(event.getStatus()) && event.getAttempts() == inbox.attempts()) {
            event.fail(Instant.now());
        }
    }

    public List<UUID> claimReconciliation() {
        Instant now = Instant.now();
        // Only attempt rows are locked here; order locks belong to confirmation.
        var attempts = skipLocked(entities.createQuery("""
                select p from PaymentAttempt p where p.nextCheckAt <= :now and
                    (p.status in ('CREATING', 'OPEN', 'PROCESSING') or
                     (p.status in ('SUCCEEDED', 'REFUND_PENDING', 'REFUNDED') and p.order.id in
                        (select o.id from Orders o where o.stripeChargerId is null or o.paidAt is null)))
                order by p.nextCheckAt, p.id
                """, PaymentAttempt.class).setParameter("now", now)).getResultList();
        attempts.forEach(attempt -> attempt.scheduleReconciliation(now.plusSeconds(300)));
        return attempts.stream().map(PaymentAttempt::getId).toList();
    }

    public boolean claimStatusRefresh(UUID id) {
        PaymentAttempt attempt = locked(PaymentAttempt.class, id);
        return attempt != null && attempt.claimStatusRefresh(Instant.now());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void refund(Attempt a, StripeGateway.Checkout s, String reason) {
        Instant now = Instant.now();
        entities.unwrap(Session.class).createMutationQuery("""
                insert into PaymentRefund
                    (id, attempt, sessionId, paymentIntentId, amountCents, reason,
                     status, attempts, nextAttemptAt, createdAt)
                values (:id, :attempt, :sessionId, :intentId, :amount, :reason,
                        'REQUESTED', 0, :now, :now)
                on conflict do nothing
                """)
                .setParameter("id", UUID.randomUUID())
                .setParameter("attempt", entities.getReference(PaymentAttempt.class, a.id()))
                .setParameter("sessionId", s.id())
                .setParameter("intentId", s.intentId())
                .setParameter("amount", s.amount())
                .setParameter("reason", reason)
                .setParameter("now", now)
                .executeUpdate();
    }

    public List<Refund> claimRefunds() {
        Instant now = Instant.now();
        var refunds = skipLocked(entities.createQuery("""
                select r from PaymentRefund r
                where r.status in ('REQUESTED', 'PROCESSING', 'PENDING') and r.nextAttemptAt <= :now
                order by r.createdAt, r.id
                """, PaymentRefund.class).setParameter("now", now)).getResultList();
        return refunds.stream().map(refund -> {
            refund.claim(now);
            return new Refund(refund.getId(), refund.getAttempt().getId(), refund.getSessionId(),
                    refund.getPaymentIntentId(), refund.getAmountCents(), refund.getStripeRefundId(),
                    refund.getAttempts(), refund.getCreatedAt());
        }).toList();
    }

    public void refundResult(Refund r, String providerId, String status) {
        lock(r.attemptId());
        PaymentRefund refund = locked(PaymentRefund.class, r.id());
        if (refund == null || !"PROCESSING".equals(refund.getStatus()) || refund.getAttempts() != r.attempts()) {
            return;
        }
        refund.finish(providerId, status);
        PaymentAttempt attempt = required(PaymentAttempt.class, r.attemptId());
        if ("SUCCEEDED".equals(status) && Objects.equals(attempt.getSessionId(), r.sessionId())
                && "REFUND_PENDING".equals(attempt.getStatus())) {
            attempt.changeState("REFUNDED", null);
            if (attempt.getOrder().getPaymentStatus() == Orders.PaymentStatus.REFUND_PENDING) {
                attempt.getOrder().setPaymentStatus(Orders.PaymentStatus.REFUNDED);
            }
        }
    }

    public void refundError(Refund r) {
        PaymentRefund refund = locked(PaymentRefund.class, r.id());
        if (refund != null && "PROCESSING".equals(refund.getStatus()) && refund.getAttempts() == r.attempts()) {
            refund.fail(Instant.now());
        }
    }

    private <T> TypedQuery<T> skipLocked(TypedQuery<T> query) {
        return query.setMaxResults(10)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .setHint("jakarta.persistence.lock.timeout", -2);
    }

    private <T> T required(Class<T> type, Object id) {
        T entity = entities.find(type, id);
        if (entity == null) {
            throw new EntityNotFoundException(type.getSimpleName() + " not found: " + id);
        }
        return entity;
    }

    private <T> T locked(Class<T> type, Object id) {
        entities.flush();
        T entity = entities.find(type, id, LockModeType.PESSIMISTIC_WRITE);
        if (entity != null) {
            entities.refresh(entity, LockModeType.PESSIMISTIC_WRITE);
        }
        return entity;
    }

    private Attempt snapshot(PaymentAttempt p) {
        Orders o = p.getOrder();
        return new Attempt(p.getId(), o.getId(), o.getUser().getId(), p.getStatus(), p.getAmountCents(),
                p.getCurrency(), p.getLivemode(), p.getIdempotencyKey(), p.getSessionId(), p.getPaymentIntentId(),
                p.getCheckoutUrl(), p.getSuccessUrl(), p.getCancelUrl(), p.getExpiresAt(), p.getCreatedAt(),
                o.getOrderStatus().name(), o.getSubtotalCents(), o.getShippingCents(), o.getTaxCents());
    }
}
