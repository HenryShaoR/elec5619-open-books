package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.dto.BookToolResult;
import elec5619_lab07_group02.bookStore.ai.tool.dto.DisplayBookCardsInput;

class DisplayBookCardsToolTest {

	private BookToolCache cache;

	@BeforeEach
	void setUp() {
		cache = mock(BookToolCache.class);
	}

	@Test
	void providesCorrectNameAndSchema() {
		DisplayBookCardsTool tool = new DisplayBookCardsTool(cache);
		assertThat(tool.getName()).isEqualTo("display_book_cards");
		assertThat(tool.getDescription()).contains("interactive book cards");
		assertThat(tool.getParameterSchema()).containsKey("properties");
		assertThat(tool.getInputType()).isEqualTo(DisplayBookCardsInput.class);
	}

	@Test
	void executesResolvingBooksAddingFrontendRpcAndReturningNull() {
		DisplayBookCardsTool tool = new DisplayBookCardsTool(cache);
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();

		BookToolResult book1 = new BookToolResult(10L, "Dune", List.of("Frank Herbert"), "111", "Desc", List.of("SCI_FI"), "/cover.jpg");
		when(cache.resolveByIds(List.of(10L))).thenReturn(List.of(book1));

		Void output = tool.execute(new DisplayBookCardsInput(List.of(10L)), frontendRpcs);

		// Tool returns null (Void) to the LLM
		assertThat(output).isNull();

		// frontendRpcs collecting list receives the display_book_cards RPC
		verify(cache).resolveByIds(List.of(10L));
		assertThat(frontendRpcs).hasSize(1);
		assertThat(frontendRpcs.get(0).name()).isEqualTo("display_book_cards");
		assertThat(frontendRpcs.get(0).parameters()).isEqualTo(List.of(book1));
	}

	@Test
	void handlesEmptyOrNullGracefully() {
		DisplayBookCardsTool tool = new DisplayBookCardsTool(cache);
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		assertThat(tool.execute(null, frontendRpcs)).isNull();
		assertThat(tool.execute(new DisplayBookCardsInput(List.of()), frontendRpcs)).isNull();
		assertThat(frontendRpcs).isEmpty();
	}
}
