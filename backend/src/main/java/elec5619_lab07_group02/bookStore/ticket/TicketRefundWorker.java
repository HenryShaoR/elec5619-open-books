package elec5619_lab07_group02.bookStore.ticket;

import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import elec5619_lab07_group02.bookStore.payments.StripeGateway;

@Component
public class TicketRefundWorker {
    private static final Logger log = LoggerFactory.getLogger(TicketRefundWorker.class);
    private final TicketDataRepository data;
    private final StripeGateway stripe;
    private final Clock clock;
    public TicketRefundWorker(TicketDataRepository data, StripeGateway stripe, Clock clock) {
        this.data = data; this.stripe = stripe; this.clock = clock;
    }
    @Scheduled(fixedDelayString = "${app.stripe.worker-delay-ms:3000}", initialDelay = 5000)
    public void refunds() {
        if (!stripe.configured()) return;
        for (var refund : data.claimRefunds()) {
            try {
                if (refund.providerId() == null && Instant.now(clock).isAfter(refund.firstAttemptAt().plusSeconds(23 * 3600))) {
                    data.refundResult(refund, null, "REVIEW"); continue;
                }
                var result = stripe.refundTicket(refund);
                String status = switch (result.status()) {
                    case "succeeded" -> "SUCCEEDED";
                    case "failed", "canceled" -> "FAILED";
                    case "requires_action" -> "REVIEW";
                    default -> "PENDING";
                };
                data.refundResult(refund, result.id(), status);
            } catch (Exception failure) {
                data.refundError(refund);
                log.warn("Ticket refund {} needs recovery ({})", refund.id(), failure.getClass().getSimpleName());
            }
        }
    }
}
