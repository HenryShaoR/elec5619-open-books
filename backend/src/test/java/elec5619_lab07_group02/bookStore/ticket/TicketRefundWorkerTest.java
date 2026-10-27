package elec5619_lab07_group02.bookStore.ticket;

import elec5619_lab07_group02.bookStore.payments.StripeGateway;

import static org.mockito.Mockito.*;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


class TicketRefundWorkerTest {
    private final TicketDataRepository returns = mock(TicketDataRepository.class);
    private final StripeGateway stripe = mock(StripeGateway.class);
    private final Instant now = Instant.parse("2026-10-18T00:00:00Z");
    private final TicketRefundWorker worker = new TicketRefundWorker(returns, stripe, Clock.fixed(now, ZoneOffset.UTC));

    private TicketDataRepository.Refund refund(String providerId, Instant created) {
        return new TicketDataRepository.Refund(UUID.randomUUID(), 1, 10, 1500, "aud", "ch_paid", providerId,
                "PROCESSING", 1, created, created);
    }

    @BeforeEach void configured() { when(stripe.configured()).thenReturn(true); }

    @Test void successfulRefundIsRecordedOnlyAfterProviderConfirmation() throws Exception {
        var refund = refund(null, now);
        when(returns.claimRefunds()).thenReturn(List.of(refund));
        when(stripe.refundTicket(refund)).thenReturn(new StripeGateway.RefundResult("re_paid", "succeeded"));

        worker.refunds();

        verify(returns).refundResult(refund, "re_paid", "SUCCEEDED");
    }

    @Test void pendingAndFailedRefundsAreNotReportedAsPaid() throws Exception {
        var pending = refund(null, now);
        var failed = refund(null, now);
        when(returns.claimRefunds()).thenReturn(List.of(pending, failed));
        when(stripe.refundTicket(pending)).thenReturn(new StripeGateway.RefundResult("re_pending", "pending"));
        when(stripe.refundTicket(failed)).thenReturn(new StripeGateway.RefundResult("re_failed", "failed"));

        worker.refunds();

        verify(returns).refundResult(pending, "re_pending", "PENDING");
        verify(returns).refundResult(failed, "re_failed", "FAILED");
    }

    @Test void unknownOldRefundIsHeldForReviewBeforeIdempotencyKeyCanExpire() throws Exception {
        var refund = refund(null, now.minusSeconds(24 * 3600));
        when(returns.claimRefunds()).thenReturn(List.of(refund));

        worker.refunds();

        verify(returns).refundResult(refund, null, "REVIEW");
        verify(stripe, never()).refundTicket(any());
    }

    @Test void knownOldRefundCanStillBePolled() throws Exception {
        var refund = refund("re_pending", now.minusSeconds(24 * 3600));
        when(returns.claimRefunds()).thenReturn(List.of(refund));
        when(stripe.refundTicket(refund)).thenReturn(new StripeGateway.RefundResult("re_pending", "succeeded"));

        worker.refunds();

        verify(returns).refundResult(refund, "re_pending", "SUCCEEDED");
    }

    @Test void providerOutageKeepsTheSameReturnForRetry() throws Exception {
        var refund = refund(null, now);
        when(returns.claimRefunds()).thenReturn(List.of(refund));
        when(stripe.refundTicket(refund)).thenThrow(new IllegalStateException("Provider unavailable"));

        worker.refunds();

        verify(returns).refundError(refund);
        verify(returns, never()).refundResult(any(), any(), eq("SUCCEEDED"));
    }

    @Test void firstAttemptCanProcessARefundQueuedDaysAgo() throws Exception {
        var refund = new TicketDataRepository.Refund(UUID.randomUUID(), 1, 10, 1500, "aud", "ch_paid", null,
                "PROCESSING", 1, now.minusSeconds(48 * 3600), now);
        when(returns.claimRefunds()).thenReturn(List.of(refund));
        when(stripe.refundTicket(refund)).thenReturn(new StripeGateway.RefundResult("re_first", "succeeded"));

        worker.refunds();

        verify(returns).refundResult(refund, "re_first", "SUCCEEDED");
    }
}
