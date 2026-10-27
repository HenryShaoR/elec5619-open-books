package elec5619_lab07_group02.bookStore.sell;

import java.time.Clock;
import java.time.Instant;
import com.stripe.exception.StripeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Called immediately after approval commits; a worker recovers interrupted requests. */
@Component
public class SellerPaymentProcessor {
    private static final Logger log = LoggerFactory.getLogger(SellerPaymentProcessor.class);
    private final SellerPaymentRepository records;
    private final StripeConnectGateway stripe;
    private final Clock clock;
    public SellerPaymentProcessor(SellerPaymentRepository records, StripeConnectGateway stripe, Clock clock) {
        this.records = records; this.stripe = stripe; this.clock = clock;
    }
    public void payNow(long ticketId) { process(ticketId); }
    @Scheduled(fixedDelayString = "${app.stripe.worker-delay-ms:3000}", initialDelay = 5000)
    public void recover() { process(null); }
    private void process(Long ticketId) {
        if (!stripe.enabled()) return;
        if (TransactionSynchronizationManager.isActualTransactionActive())
            throw new IllegalStateException("Seller transfers must run after the approval transaction commits.");
        for (var payment : records.claim(ticketId)) {
            try {
                if (payment.transferId() == null && Instant.now(clock).isAfter(payment.firstAttemptAt().plusSeconds(23 * 3600))) {
                    records.failed(payment, "REVIEW", "Unconfirmed transfer needs review before another attempt."); continue;
                }
                records.completed(payment, stripe.transfer(payment));
            } catch (Exception failure) {
                String code = failure instanceof StripeException stripeFailure ? stripeFailure.getCode() : null;
                String error = "balance_insufficient".equals(code)
                    ? "The platform needs sufficient available AUD test funds to pay the seller."
                    : "Seller transfer needs retry or admin investigation.";
                records.failed(payment, payment.attempts() >= 12 ? "REVIEW" : "REQUESTED", error);
                log.warn("Seller payment {} needs recovery ({})", payment.id(), failure.getClass().getSimpleName());
            }
        }
    }
}
