package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.ai.tool.dto.ListUnreturnedBooksInput;
import elec5619_lab07_group02.bookStore.ai.tool.dto.UnreturnedBookDto;
import elec5619_lab07_group02.bookStore.service.PurchaseService;

class ListUnreturnedBooksToolTest {

	private PurchaseService mockPurchaseService;
	private ListUnreturnedBooksTool tool;

	@BeforeEach
	void setUp() {
		mockPurchaseService = mock(PurchaseService.class);
		tool = new ListUnreturnedBooksTool(mockPurchaseService);
	}

	@Test
	void returnsEmptyListWhenUserIdIsNull() {
		List<UnreturnedBookDto> result = tool.execute(new ListUnreturnedBooksInput(), null, null);
		assertThat(result).isEmpty();
	}

	@Test
	void returnsUnreturnedBooksFromPurchaseService() {
		Instant now = Instant.parse("2026-10-31T00:00:00Z");
		UnreturnedBookDto expectedDto = new UnreturnedBookDto(
				10L,
				20L,
				"Dune",
				"9780441172719",
				new BigDecimal("30.00"),
				new BigDecimal("4.00"),
				now);

		when(mockPurchaseService.getUnreturnedBooks(1L)).thenReturn(List.of(expectedDto));

		List<UnreturnedBookDto> result = tool.execute(new ListUnreturnedBooksInput(), 1L, null);

		assertThat(result).hasSize(1);
		assertThat(result.get(0)).isEqualTo(expectedDto);
	}
}

