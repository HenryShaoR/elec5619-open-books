package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.ai.tool.dto.OrderSummaryDto;
import elec5619_lab07_group02.bookStore.dto.response.PurchaseHistoryResponse;
import elec5619_lab07_group02.bookStore.dto.response.PurchaseOrderResponse;
import elec5619_lab07_group02.bookStore.service.PurchaseService;
import elec5619_lab07_group02.bookStore.util.FakeExpiringStore;

class OrderToolCacheTest {
    private static final Instant ORDER_DATE = Instant.parse("2026-01-01T00:00:00Z");
    private FakeExpiringStore store;
    private PurchaseService purchases;
    private OrderToolCache cache;

    @BeforeEach
    void setUp() {
        store = new FakeExpiringStore();
        purchases = mock(PurchaseService.class);
        cache = new OrderToolCache(store, purchases);
    }

    @Test
    void cachedSummariesRoundTripDatesAndAmountsWithoutServiceLookup() {
        OrderSummaryDto summary = new OrderSummaryDto(41L, ORDER_DATE, "PAID", new BigDecimal("25.00"), 2);

        cache.cacheAll(7L, List.of(summary));

        assertThat(cache.resolveById(7L, 41L)).contains(summary);
        assertThat(store.timeToLive(OrderToolCache.KEY_PREFIX + "7:41")).contains(Duration.ofMinutes(1));
        verifyNoInteractions(purchases);
    }

    @Test
    void fallbackVerifiesOwnershipAndCachesTheSummary() {
        PurchaseOrderResponse order = order(List.of(mock(PurchaseHistoryResponse.class), mock(PurchaseHistoryResponse.class)));
        when(purchases.findOrderById(41L)).thenReturn(Optional.of(order));
        when(purchases.getPurchaseOrders(7L)).thenReturn(List.of(order));

        OrderSummaryDto expected = new OrderSummaryDto(41L, ORDER_DATE, "PAID", new BigDecimal("25.00"), 2);
        assertThat(cache.resolveById(7L, 41L)).contains(expected);
        assertThat(cache.resolveById(7L, 41L)).contains(expected);
        verify(purchases).findOrderById(41L);
        verify(purchases).getPurchaseOrders(7L);
    }

    @Test
    void anotherUserCannotReadCachedOrFallbackOrder() {
        PurchaseOrderResponse order = order(List.of());
        cache.cacheAll(7L, List.of(new OrderSummaryDto(41L, ORDER_DATE, "PAID", new BigDecimal("25.00"), 0)));
        when(purchases.findOrderById(41L)).thenReturn(Optional.of(order));
        when(purchases.getPurchaseOrders(8L)).thenReturn(List.of(
                new PurchaseOrderResponse(99L, ORDER_DATE, BigDecimal.ONE, "PAID", true, List.of())));

        assertThat(cache.resolveById(8L, 41L)).isEmpty();
        assertThat(store.get(OrderToolCache.KEY_PREFIX + "8:41")).isEmpty();
        assertThat(store.get(OrderToolCache.KEY_PREFIX + "7:41")).isPresent();
    }

    @Test
    void missingOrderSkipsPurchaseHistoryLookup() {
        when(purchases.findOrderById(41L)).thenReturn(Optional.empty());

        assertThat(cache.resolveById(7L, 41L)).isEmpty();
        assertThat(store.liveKeys()).isEmpty();
        verify(purchases, never()).getPurchaseOrders(7L);
    }

    @Test
    void missingUserOrOrderIdSkipsServiceLookup() {
        assertThat(cache.resolveById(null, 41L)).isEmpty();
        assertThat(cache.resolveById(7L, null)).isEmpty();
        verifyNoInteractions(purchases);
    }

    @Test
    void missingPurchaseServiceReturnsEmpty() {
        assertThat(new OrderToolCache(store, null).resolveById(7L, 41L)).isEmpty();
    }

    @Test
    void nullBookListProducesZeroItemCount() {
        PurchaseOrderResponse order = order(null);
        when(purchases.findOrderById(41L)).thenReturn(Optional.of(order));
        when(purchases.getPurchaseOrders(7L)).thenReturn(List.of(order));

        assertThat(cache.resolveById(7L, 41L)).get().extracting(OrderSummaryDto::itemCount).isEqualTo(0);
    }

    @Test
    void expiredSummaryRequiresOwnershipToBeCheckedAgain() {
        cache.cacheAll(7L, List.of(new OrderSummaryDto(41L, ORDER_DATE, "PAID", BigDecimal.TEN, 1)));
        store.advance(Duration.ofMinutes(1));
        when(purchases.findOrderById(41L)).thenReturn(Optional.of(order(List.of())));
        when(purchases.getPurchaseOrders(7L)).thenReturn(List.of());

        assertThat(cache.resolveById(7L, 41L)).isEmpty();
        assertThat(store.liveKeys()).isEmpty();
        verify(purchases).getPurchaseOrders(7L);
    }

    @Test
    void corruptCacheEntryFallsBackToVerifiedPurchaseHistory() {
        store.put(OrderToolCache.KEY_PREFIX + "7:41", "invalid json", Duration.ofMinutes(1));
        PurchaseOrderResponse order = order(List.of());
        when(purchases.findOrderById(41L)).thenReturn(Optional.of(order));
        when(purchases.getPurchaseOrders(7L)).thenReturn(List.of(order));

        assertThat(cache.resolveById(7L, 41L)).get().extracting(OrderSummaryDto::orderId).isEqualTo(41L);
        assertThat(store.get(OrderToolCache.KEY_PREFIX + "7:41").orElseThrow()).startsWith("{");
    }

    @Test
    void purchaseLookupFailureReturnsEmptyWithoutCaching() {
        when(purchases.findOrderById(41L)).thenThrow(new IllegalStateException("Database unavailable"));

        assertThat(cache.resolveById(7L, 41L)).isEmpty();
        assertThat(store.liveKeys()).isEmpty();
    }

    @Test
    void ownershipLookupFailureReturnsEmptyWithoutCaching() {
        when(purchases.findOrderById(41L)).thenReturn(Optional.of(order(List.of())));
        when(purchases.getPurchaseOrders(7L)).thenThrow(new IllegalStateException("History unavailable"));

        assertThat(cache.resolveById(7L, 41L)).isEmpty();
        assertThat(store.liveKeys()).isEmpty();
    }

    private static PurchaseOrderResponse order(List<PurchaseHistoryResponse> books) {
        return new PurchaseOrderResponse(41L, ORDER_DATE, new BigDecimal("25.00"), "PAID", true, books);
    }
}
