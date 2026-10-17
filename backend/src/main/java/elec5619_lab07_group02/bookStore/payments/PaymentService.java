package elec5619_lab07_group02.bookStore.payments;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.stripe.exception.StripeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import elec5619_lab07_group02.bookStore.dto.request.CheckoutRequest;
import elec5619_lab07_group02.bookStore.dto.response.CheckoutResponse;
import elec5619_lab07_group02.bookStore.service.CheckoutService;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final CheckoutService checkout;
    private final PaymentStore store;
    private final StripeGateway stripe;
    private final TransactionTemplate tx;

    public PaymentService(
            CheckoutService checkout,
            PaymentStore store,
            StripeGateway stripe,
            TransactionTemplate tx) {
        this.checkout = checkout;
        this.store = store;
        this.stripe = stripe;
        this.tx = tx;
    }

    public CheckoutResponse checkout(long buyerId, CheckoutRequest request, String key) {
        stripe.requireConfigured();
        UUID id = checkout.reserve(buyerId, request, key);
        ensureSession(id);
        return response(store.get(id));
    }

    public CheckoutResponse resume(long buyerId, long orderId) {
        stripe.requireConfigured();
        var a = store.forOrder(orderId, buyerId);
        ensureSession(a.id());
        return response(store.get(a.id()));
    }

    public CheckoutResponse status(long buyerId, long orderId) {
        var a = store.forOrder(orderId, buyerId);

        // A return-page visit can beat (or miss) webhook delivery. Confirm against
        // the saved provider Session, through the same validation used by workers.
        if ("PENDING".equals(a.orderStatus())
                && a.sessionId() != null
                && ("OPEN".equals(a.status()) || "PROCESSING".equals(a.status()))
                && store.claimStatusRefresh(a.id())) {
            try {
                var session = stripe.retrieve(a.sessionId());
                if (!a.sessionId().equals(session.id())
                        || !a.id().toString().equals(session.attemptId())) {
                    tx.executeWithoutResult(t -> {
                        store.lock(a.id());
                        store.review(
                                a.id(),
                                "Stored Session association mismatch during payment status refresh");
                    });
                } else {
                    apply(session, null);
                }
            } catch (StripeException | ResponseStatusException e) {
                // Keep the page polling the durable status during provider outages.
                // Its next check and the background worker can retry safely.
                log.warn(
                        "Stripe status refresh needs retry for attempt {} ({})",
                        a.id(),
                        e.getClass().getSimpleName());
            }
        }

        return response(store.get(a.id()));
    }

    /** No transaction spans Stripe I/O. Every retry uses the frozen parameters and stable key. */
    public void ensureSession(UUID id) {
        var a = store.get(id);
        if (a.sessionId() != null || !"CREATING".equals(a.status())) {
            return;
        }

        // Leave room for Stripe's 30-minute minimum expiry; do not create a fresh logical attempt.
        if (Instant.now().isAfter(a.expiresAt().minusSeconds(1860))) {
            tx.executeWithoutResult(t -> {
                var current = store.lock(id);
                if (current.sessionId() == null && "CREATING".equals(current.status())) {
                    store.review(
                            id,
                            "Unresolved Session creation: reconcile Stripe request logs before releasing inventory");
                }
            });
            return;
        }

        try {
            apply(stripe.create(a), null);
        } catch (StripeException e) {
            log.warn(
                    "Stripe Session creation needs retry for attempt {} ({})",
                    id,
                    e.getClass().getSimpleName());
            throw unavailable();
        }
    }

    public void reconcile(UUID id) throws StripeException {
        var a = store.get(id);
        if (a.sessionId() == null) {
            ensureSession(id);
            return;
        }

        var s = stripe.retrieve(a.sessionId());
        if ("open".equals(s.status()) && Instant.now().isAfter(a.expiresAt())) {
            try {
                s = stripe.expire(s.id());
            } catch (StripeException race) {
                s = stripe.retrieve(s.id());
            }
        }

        apply(s, null);
    }

    /** Called with current provider state, never with an untrusted redirect or browser amount. */
    public void apply(StripeGateway.Checkout s, String eventId) {
        UUID id;
        try {
            id = UUID.fromString(s.attemptId());
        } catch (Exception e) {
            throw new IllegalArgumentException("Session has no application payment attempt");
        }

        tx.executeWithoutResult(t -> {
            var a = store.lock(id);
            String mismatch = mismatch(a, s);
            if (mismatch != null) {
                store.review(id, mismatch);
                log.error(
                        "Stripe payment validation requires review: attempt {}, reason {}",
                        id,
                        mismatch);
            } else if (a.sessionId() != null && !a.sessionId().equals(s.id())) {
                if ("paid".equals(s.paymentStatus()) && s.intentId() != null) {
                    store.refund(a, s, "Additional Checkout Session collected payment");
                    log.error(
                            "Additional successful Stripe Session queued for refund: attempt {}",
                            id);
                } else {
                    throw new IllegalArgumentException("Session association mismatch");
                }
            } else {
                store.attach(a, s);
                boolean accepted = "PAID".equals(a.orderStatus())
                        || "COMPLETED".equals(a.orderStatus());

                if ("paid".equals(s.paymentStatus())
                        && "complete".equals(s.status())
                        && s.intentId() != null) {
                    if (!store.recordCharge(a, s)) {
                        store.review(id, "Stripe Charge differs from the recorded payment");
                        if (eventId != null) {
                            store.completeEvent(eventId);
                        }
                        return;
                    }

                    if (accepted) {
                        if (!Objects.equals(a.intentId(), s.intentId())) {
                            store.review(id, "PaymentIntent differs from accepted order payment");
                        }
                    } else if ("PENDING".equals(a.orderStatus())
                            && !"EXPIRED".equals(a.status())
                            && !"REFUND_PENDING".equals(a.status())
                            && !"REFUNDED".equals(a.status())) {
                        store.paid(a, s.intentId());
                    } else {
                        store.refund(
                                a,
                                s,
                                "Payment received after inventory reservation was released");
                        if (!"REFUNDED".equals(a.status())) {
                            store.state(id, "REFUND_PENDING");
                        }
                    }
                } else if (!accepted && "PENDING".equals(a.orderStatus())) {
                    if ("expired".equals(s.status())) {
                        store.cancelAndRelease(a);
                    } else if ("complete".equals(s.status())) {
                        store.state(id, "PROCESSING");
                    }
                }
            }

            if (eventId != null) {
                store.completeEvent(eventId);
            }
        });
    }

    static String mismatch(PaymentStore.Attempt a, StripeGateway.Checkout s) {
        if (!Long.toString(a.orderId()).equals(s.orderId())
                || !Long.toString(a.orderId()).equals(s.referenceId())) {
            return "Order metadata mismatch";
        }

        if (!a.id().toString().equals(s.attemptId())) {
            return "Attempt metadata mismatch";
        }

        if (!Long.valueOf(a.amount()).equals(s.amount())
                || !a.currency().equals(s.currency())) {
            return "Amount or currency mismatch";
        }

        if (!Boolean.valueOf(a.livemode()).equals(s.livemode())) {
            return "Stripe environment mismatch";
        }

        if (!"payment".equals(s.mode()) || s.id() == null || !s.id().startsWith("cs_")) {
            return "Unexpected Session type";
        }

        if ("paid".equals(s.paymentStatus())
                && (s.chargeId() == null
                        || !s.chargeId().startsWith("ch_")
                        || s.paidAt() == null)) {
            return "Successful Session has no verified Stripe Charge";
        }

        if (a.sessionId() != null
                && a.sessionId().equals(s.id())
                && a.intentId() != null
                && s.intentId() != null
                && !a.intentId().equals(s.intentId())) {
            return "PaymentIntent association mismatch";
        }

        if ((a.sessionId() == null || a.sessionId().equals(s.id()))
                && !Long.valueOf(a.expiresAt().getEpochSecond()).equals(s.expiresAt())) {
            return "Session expiry mismatch";
        }

        return null;
    }

    private CheckoutResponse response(PaymentStore.Attempt a) {
        String url = "PENDING".equals(a.orderStatus())
                && "OPEN".equals(a.status())
                && Instant.now().isBefore(a.expiresAt())
                        ? a.url()
                        : null;

        return new CheckoutResponse(
                a.orderId(),
                BigDecimal.valueOf(a.amount(), 2),
                a.orderStatus(),
                a.status(),
                url,
                a.currency(),
                a.subtotal(),
                a.shipping(),
                a.tax(),
                a.amount(),
                a.expiresAt());
    }

    private ResponseStatusException unavailable() {
        return new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Stripe could not confirm the request. Retry this checkout; your payment attempt has been saved.");
    }
}
