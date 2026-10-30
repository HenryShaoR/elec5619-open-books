package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.dto.DisplayOrderCardsInput;
import elec5619_lab07_group02.bookStore.ai.tool.dto.OrderSummaryDto;

class DisplayOrderCardsToolTest {

	private OrderToolCache mockOrderToolCache;
	private DisplayOrderCardsTool tool;

	@BeforeEach
	void setUp() {
		mockOrderToolCache = mock(OrderToolCache.class);
		tool = new DisplayOrderCardsTool(mockOrderToolCache);
	}

	@Test
	void returnsNullAndDoesNotAppendRpcWhenUserIdIsNull() {
		List<AiFunctionCall> rpcs = new ArrayList<>();
		Void result = tool.execute(new DisplayOrderCardsInput(List.of(1L)), null, rpcs);
		assertThat(result).isNull();
		assertThat(rpcs).isEmpty();
	}

	@Test
	void returnsNullAndDoesNotAppendRpcWhenOrderIdsEmpty() {
		List<AiFunctionCall> rpcs = new ArrayList<>();
		Void result = tool.execute(new DisplayOrderCardsInput(List.of()), 1L, rpcs);
		assertThat(result).isNull();
		assertThat(rpcs).isEmpty();
	}

	@Test
	void resolvesOrdersAndAppendsDisplayRpc() {
		Instant now = Instant.parse("2026-10-31T00:00:00Z");
		OrderSummaryDto order1 = new OrderSummaryDto(10L, now, "PAID", new BigDecimal("25.00"), 1);
		OrderSummaryDto order2 = new OrderSummaryDto(12L, now, "COMPLETED", new BigDecimal("50.00"), 2);

		when(mockOrderToolCache.resolveByIds(1L, List.of(10L, 12L)))
				.thenReturn(List.of(order1, order2));

		List<AiFunctionCall> rpcs = new ArrayList<>();
		Void result = tool.execute(new DisplayOrderCardsInput(List.of(10L, 12L)), 1L, rpcs);

		assertThat(result).isNull();
		assertThat(rpcs).hasSize(1);
		AiFunctionCall call = rpcs.get(0);
		assertThat(call.name()).isEqualTo("display_order_cards");
		assertThat(call.parameters()).isEqualTo(List.of(order1, order2));
	}
}

