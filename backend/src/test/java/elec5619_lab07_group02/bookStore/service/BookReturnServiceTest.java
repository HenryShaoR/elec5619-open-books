package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;
import elec5619_lab07_group02.bookStore.dto.request.BookReturnRequest;
import elec5619_lab07_group02.bookStore.payments.StripeGateway;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository.*;

class BookReturnServiceTest {
    private final BookReturnRepository returns = mock(BookReturnRepository.class);
    private final StripeGateway stripe = mock(StripeGateway.class);
    private final Instant now = Instant.parse("2026-10-18T00:00:00Z");
    private final Instant start = now.minusSeconds(8 * 86400);
    private final BookReturnService service = new BookReturnService(returns, stripe, Clock.fixed(now, ZoneOffset.UTC));
    private final OrderPayment order = new OrderPayment(1, "PAID", "SUCCEEDED", start,
            start.minusSeconds(3600), "ch_paid", "aud", 3740L, false);
    private final Line line = new Line(10, "Dune", "9780441172719", "borrow", new BigDecimal("30.00"), new BigDecimal("4.00"), null);

    private BookReturnRequest request(String expected) {
        return new BookReturnRequest(List.of(10L), expected == null ? null : new BigDecimal(expected));
    }
    private void found(boolean lock) {
        when(returns.order(1, lock)).thenReturn(Optional.of(order));
        when(returns.lines(1, List.of(10L), lock)).thenReturn(List.of(line));
    }

    @Test void fractionalWeeksRoundUpIncludingSubsecondBoundary() {
        assertThat(BookReturnService.borrowedWeeks(start, start)).isZero();
        assertThat(BookReturnService.borrowedWeeks(start, start.plusNanos(1))).isEqualTo(1);
        assertThat(BookReturnService.borrowedWeeks(start, start.plusSeconds(604800))).isEqualTo(1);
        assertThat(BookReturnService.borrowedWeeks(start, start.plusSeconds(604800).plusNanos(1))).isEqualTo(2);
        assertThat(BookReturnService.borrowedWeeks(start, start.plusSeconds(2 * 604800))).isEqualTo(2);
        assertThatThrownBy(() -> BookReturnService.borrowedWeeks(start, start.minusNanos(1)))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test void formulaRefundsRemainingPaidPriceAndNeverBecomesNegative() {
        assertThat(BookReturnService.refundAmount(new BigDecimal("30.00"), new BigDecimal("4.00"), 2)).isEqualByComparingTo("22.00");
        assertThat(BookReturnService.refundAmount(new BigDecimal("30.00"), new BigDecimal("4.00"), 8)).isEqualByComparingTo("0.00");
        assertThat(BookReturnService.refundAmount(new BigDecimal("30.00"), BigDecimal.ZERO, 8)).isEqualByComparingTo("30.00");
        assertThat(BookReturnService.refundAmount(new BigDecimal("30.00"), new BigDecimal("4.00"), 0)).isEqualByComparingTo("30.00");
    }

    @Test void previewUsesPaymentTimeInsteadOfEarlierOrderCreationAndDoesNotChangeStock() {
        found(false);
        var result = service.preview(1, request(null));
        assertThat(result.totalRefundAmount()).isEqualByComparingTo("22.00");
        assertThat(result.books().getFirst().borrowedAt()).isEqualTo(start);
        assertThat(result.books().getFirst().borrowedWeeks()).isEqualTo(2);
        assertThat(result.books().getFirst().returnedAt()).isNull();
        assertThat(result.books().getFirst().refundStatus()).isEqualTo("PREVIEW");
        verify(returns, never()).record(any(), anyLong());
        verify(stripe, never()).requireConfigured();
    }

    @Test void confirmationRecordsOneDurablePartialRefundUsingServerOwnedAmounts() throws Exception {
        found(true);
        var result = service.confirm(1, 3, request("22.00"));
        var saved = ArgumentCaptor.forClass(ReturnRefund.class);
        verify(returns).record(saved.capture(), eq(3L));
        assertThat(saved.getValue().refundCents()).isEqualTo(2200);
        assertThat(saved.getValue().returnedAt()).isEqualTo(now);
        assertThat(saved.getValue().chargeId()).isEqualTo("ch_paid");
        assertThat(saved.getValue().status()).isEqualTo("REQUESTED");
        assertThat(result.books().getFirst().returnId()).isEqualTo(saved.getValue().id());
        verify(stripe, never()).refundBookReturn(any());
    }

    @Test void staleOrTamperedRefundAmountDoesNotRecordAnyReturn() {
        found(true);
        assertThatThrownBy(() -> service.confirm(1, 3, request("30.00")))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("amount has changed");
        verify(returns, never()).record(any(), anyLong());
    }

    @Test void repeatedReturnReusesOriginalResultAndCannotRestockAReborrowedCopy() {
        found(true);
        var recorded = new ReturnRefund(UUID.randomUUID(), 1, 10, start, now.minusSeconds(3600),
                new BigDecimal("30.00"), new BigDecimal("4.00"), 2, 2200, "aud", "ch_paid", "re_paid", "SUCCEEDED", 1, now);
        when(returns.find(1, 10)).thenReturn(Optional.of(recorded));
        assertThat(service.confirm(1, 3, request("22.00")).books().getFirst().returnId()).isEqualTo(recorded.id());
        verify(returns, never()).record(any(), anyLong());
        verify(stripe, never()).requireConfigured();
    }

    @Test void zeroRefundStillRecordsPhysicalReturnWithoutCallingStripe() {
        when(returns.order(1, true)).thenReturn(Optional.of(order));
        when(returns.lines(1, List.of(10L), true)).thenReturn(List.of(
                new Line(10, "Dune", line.isbn13(), "borrow", new BigDecimal("2.00"), new BigDecimal("4.00"), null)));
        var result = service.confirm(1, 3, request("0.00"));
        assertThat(result.books().getFirst().refundStatus()).isEqualTo("NO_REFUND");
        verify(returns).record(any(), eq(3L));
        verifyNoInteractions(stripe);
    }

    @Test void boughtCopyAndCopyOutsideOrderAreRejected() {
        when(returns.order(1, true)).thenReturn(Optional.of(order));
        when(returns.lines(1, List.of(10L), true)).thenReturn(List.of(
                new Line(10, "Dune", line.isbn13(), "buy", line.bookPrice(), line.rentPrice(), null)));
        assertThatThrownBy(() -> service.confirm(1, 3, request("22.00"))).hasMessageContaining("Only borrowed books");
        when(returns.lines(1, List.of(10L), true)).thenReturn(List.of());
        assertThatThrownBy(() -> service.confirm(1, 3, request("22.00"))).hasMessageContaining("does not belong");
        verify(returns, never()).record(any(), anyLong());
    }

    @Test void invalidIdentifiersAndMissingRatesAreRejected() {
        assertThatThrownBy(() -> service.preview(1, new BookReturnRequest(List.of(10L, 10L), null))).hasMessageContaining("distinct");
        assertThatThrownBy(() -> service.preview(1, new BookReturnRequest(List.of(-1L), null))).hasMessageContaining("positive");
        assertThatThrownBy(() -> BookReturnService.refundAmount(line.bookPrice(), null, 2)).hasMessageContaining("missing or invalid");
        verifyNoInteractions(returns);
    }

    @Test void unpaidOrderAndUnverifiedChargeCannotReceiveRefunds() {
        when(returns.order(1, false)).thenReturn(Optional.of(new OrderPayment(1, "PENDING", "OPEN", null,
                start, null, "aud", 3740L, false)));
        assertThatThrownBy(() -> service.preview(1, request(null))).hasMessageContaining("Only paid orders");
        when(returns.order(1, false)).thenReturn(Optional.of(new OrderPayment(1, "PAID", "SUCCEEDED", start,
                start, null, "aud", 3740L, false)));
        when(returns.lines(1, List.of(10L), false)).thenReturn(List.of(line));
        assertThatThrownBy(() -> service.preview(1, request(null))).hasMessageContaining("verified Stripe payment");
    }

    @Test void accumulatedRefundsCannotExceedOriginalCharge() {
        found(true);
        when(returns.reservedRefundCents(1)).thenReturn(2000L);
        assertThatThrownBy(() -> service.confirm(1, 3, request("22.00"))).hasMessageContaining("exceed the amount paid");
        verify(returns, never()).record(any(), anyLong());
    }
}
