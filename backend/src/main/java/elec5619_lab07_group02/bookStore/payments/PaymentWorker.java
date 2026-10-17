package elec5619_lab07_group02.bookStore.payments;

import java.time.Instant;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class PaymentWorker {
    private static final Logger log = LoggerFactory.getLogger(PaymentWorker.class);
    private final ObjectMapper json = new ObjectMapper();
    private final PaymentStore store;
    private final StripeGateway stripe;
    private final PaymentService payments;
    private final TransactionTemplate tx;
    public PaymentWorker(PaymentStore store, StripeGateway stripe, PaymentService payments, TransactionTemplate tx) {
        this.store = store; this.stripe = stripe; this.payments = payments; this.tx = tx;
    }
    @Scheduled(fixedDelayString = "${app.stripe.worker-delay-ms:3000}", initialDelay = 3000)
    public void processEvents() {
        if (!stripe.configured()) return;
        for (var event : store.claimEvents()) {
            try {
                if (event.type().equals("checkout.session.completed") || event.type().equals("checkout.session.expired")
                        || event.type().equals("checkout.session.async_payment_succeeded") || event.type().equals("checkout.session.async_payment_failed")) {
                    String sessionId = json.readTree(event.payload()).path("data").path("object").path("id").asString();
                    // Retrieve current state, so delayed/reordered events cannot regress a payment.
                    payments.apply(stripe.retrieve(sessionId), event.id());
                } else {
                    store.completeEvent(event.id());
                }
            } catch (Exception e) {
                store.failEvent(event);
                log.warn("Stripe event {} failed on attempt {} ({})", event.id(), event.attempts(), e.getClass().getSimpleName());
            }
        }
    }
    @Scheduled(fixedDelayString = "${app.stripe.reconcile-delay-ms:30000}", initialDelay = 10000)
    public void reconcile() {
        if (!stripe.configured()) return;
        for (var id : store.claimReconciliation()) {
            try { payments.reconcile(id); }
            catch (Exception e) { log.warn("Stripe reconciliation pending for {} ({})", id, e.getClass().getSimpleName()); }
        }
    }
    @Scheduled(fixedDelayString = "${app.stripe.worker-delay-ms:3000}", initialDelay = 5000)
    public void refunds() {
        if (!stripe.configured()) return;
        for (var refund : store.claimRefunds()) {
            try {
                if (refund.providerId() == null && Instant.now().isAfter(refund.createdAt().plusSeconds(23 * 3600))) {
                    tx.executeWithoutResult(t -> store.refundResult(refund, null, "REVIEW"));
                    log.error("Refund {} needs reconciliation before its Stripe idempotency key is reused", refund.id());
                    continue;
                }
                var result = stripe.refund(refund);
                String status = switch (result.status()) {
                    case "succeeded" -> "SUCCEEDED";
                    case "failed", "canceled" -> "FAILED";
                    default -> "PENDING";
                };
                tx.executeWithoutResult(t -> store.refundResult(refund, result.id(), status));
            } catch (Exception e) {
                store.refundError(refund);
                log.warn("Stripe refund {} needs recovery ({})", refund.id(), e.getClass().getSimpleName());
            }
        }
    }
}
