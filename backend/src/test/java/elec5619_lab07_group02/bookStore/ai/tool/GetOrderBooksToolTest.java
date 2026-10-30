package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.ai.tool.dto.GetOrderBooksInput;
import elec5619_lab07_group02.bookStore.ai.tool.dto.OrderBookItemDto;
import elec5619_lab07_group02.bookStore.service.PurchaseService;

class GetOrderBooksToolTest {

	private PurchaseService mockPurchaseService;
	private GetOrderBooksTool tool;

	@BeforeEach
	void setUp() {
		mockPurchaseService = mock(PurchaseService.class);
		tool = new GetOrderBooksTool(mockPurchaseService);
	}

	@Test
	void returnsEmptyListWhenUserIdIsNull() {
		List<OrderBookItemDto> result = tool.execute(new GetOrderBooksInput(10L), null, null);
		assertThat(result).isEmpty();
	}

	@Test
	void returnsEmptyListWhenOrderIdIsInvalid() {
		assertThat(tool.execute(new GetOrderBooksInput(null), 1L, null)).isEmpty();
		assertThat(tool.execute(new GetOrderBooksInput(0L), 1L, null)).isEmpty();
		assertThat(tool.execute(new GetOrderBooksInput(-5L), 1L, null)).isEmpty();
	}

	@Test
	void returnsOrderBooksForValidOrder() {
		OrderBookItemDto physicalBook = new OrderBookItemDto(
				21L,
				"Dune",
				"9780441172719",
				"PAPERBACK",
				"buy",
				new BigDecimal("20.00"),
				false);
		OrderBookItemDto ebook = new OrderBookItemDto(
				null,
				"Foundation",
				"9780553293357",
				"EBOOK",
				"buy",
				new BigDecimal("15.00"),
				false);

		when(mockPurchaseService.getOrderBooksForUser(1L, 10L)).thenReturn(List.of(physicalBook, ebook));

		List<OrderBookItemDto> result = tool.execute(new GetOrderBooksInput(10L), 1L, null);

		assertThat(result).containsExactly(physicalBook, ebook);
	}
}

