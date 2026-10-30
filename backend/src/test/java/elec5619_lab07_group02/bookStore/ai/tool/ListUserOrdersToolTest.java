package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.ai.tool.dto.ListUserOrdersInput;
import elec5619_lab07_group02.bookStore.ai.tool.dto.OrderSummaryDto;
import elec5619_lab07_group02.bookStore.dto.response.PurchaseOrderResponse;
import elec5619_lab07_group02.bookStore.service.PurchaseService;

class ListUserOrdersToolTest {

	private PurchaseService mockPurchaseService;
	private OrderToolCache mockOrderToolCache;
	private ListUserOrdersTool tool;

	@BeforeEach
	void setUp() {
		mockPurchaseService = mock(PurchaseService.class);
		mockOrderToolCache = mock(OrderToolCache.class);
		tool = new ListUserOrdersTool(mockPurchaseService, mockOrderToolCache);
	}

	@Test
	void returnsEmptyListWhenUserIdIsNull() {
		List<OrderSummaryDto> result = tool.execute(new ListUserOrdersInput(), null, null);
		assertThat(result).isEmpty();
	}

	@Test
	void returnsOrderSummariesAndSeedsCache() {
		Instant now = Instant.parse("2026-10-31T00:00:00Z");
		PurchaseOrderResponse order = new PurchaseOrderResponse(
				5L,
				now,
				new BigDecimal("43.20"),
				"PAID",
				true,
				List.of(mock(elec5619_lab07_group02.bookStore.dto.response.PurchaseHistoryResponse.class),
						mock(elec5619_lab07_group02.bookStore.dto.response.PurchaseHistoryResponse.class)));

		when(mockPurchaseService.getPurchaseOrders(1L)).thenReturn(List.of(order));

		List<OrderSummaryDto> result = tool.execute(new ListUserOrdersInput(), 1L, null);

		assertThat(result).hasSize(1);
		OrderSummaryDto summary = result.get(0);
		assertThat(summary.orderId()).isEqualTo(5L);
		assertThat(summary.createdAt()).isEqualTo(now);
		assertThat(summary.orderStatus()).isEqualTo("PAID");
		assertThat(summary.totalAmount()).isEqualByComparingTo("43.20");
		assertThat(summary.itemCount()).isEqualTo(2);

		verify(mockOrderToolCache).cacheAll(1L, result);
	}

	@Test
	void capsResultsAtTenOrders() {
		Instant now = Instant.parse("2026-10-31T00:00:00Z");
		List<PurchaseOrderResponse> fifteenOrders = java.util.stream.IntStream.rangeClosed(1, 15)
				.mapToObj(i -> new PurchaseOrderResponse(
						(long) i,
						now,
						new BigDecimal("10.00"),
						"PAID",
						true,
						List.of()))
				.toList();

		when(mockPurchaseService.getPurchaseOrders(1L)).thenReturn(fifteenOrders);

		List<OrderSummaryDto> result = tool.execute(new ListUserOrdersInput(), 1L, null);

		assertThat(result).hasSize(10);
	}
}

