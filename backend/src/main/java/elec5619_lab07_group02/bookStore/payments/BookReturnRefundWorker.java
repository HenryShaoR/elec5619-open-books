package elec5619_lab07_group02.bookStore.payments;

import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository;

/** Provider I/O happens after the return transaction commits, outside DB locks. */
@Component
public class BookReturnRefundWorker {
    private static final Logger log = LoggerFactory.getLogger(BookReturnRefundWorker.class);
    private final BookReturnRepository returns;
    private final StripeGateway stripe;
    private final Clock clock;

    public BookReturnRefundWorker(BookReturnRepository returns, StripeGateway stripe, Clock clock) {
        this.returns = returns;
        this.stripe = stripe;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.stripe.worker-delay-ms:3000}", initialDelay = 5000)
    public void refunds() {
        if (!stripe.configured()) return;
        for (var refund : returns.claimRefunds()) {
            try {
                // A lost response is retried with the same frozen amount and key.
                // Stop before Stripe may prune that key, rather than risk paying twice.
                if (refund.providerId() == null
                        && Instant.now(clock).isAfter(refund.firstAttemptAt().plusSeconds(23 * 3600))) {
                    returns.refundResult(refund, null, "REVIEW");
                    continue;
                }
                var result = stripe.refundBookReturn(refund);
                String status = switch (result.status()) {
                    case "succeeded" -> "SUCCEEDED";
                    case "failed", "canceled" -> "FAILED";
                    case "requires_action" -> "REVIEW";
                    default -> "PENDING";
                };
                returns.refundResult(refund, result.id(), status);
            } catch (Exception failure) {
                returns.refundError(refund);
                log.warn("Book return refund {} needs recovery ({})", refund.id(), failure.getClass().getSimpleName());
            }
        }
    }
}
