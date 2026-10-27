package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
	void executesResolvingBooksForwardingToSinkAndReturningNull() {
		List<BookToolResult> sinkCapture = new ArrayList<>();
		DisplayBookCardsTool tool = new DisplayBookCardsTool(cache, sinkCapture::addAll);

		BookToolResult book1 = new BookToolResult(10L, "Dune", List.of("Frank Herbert"), "111", "Desc", List.of("SCI_FI"), "/cover.jpg");
		when(cache.resolveByIds(List.of(10L))).thenReturn(List.of(book1));

		Void output = tool.execute(new DisplayBookCardsInput(List.of(10L)));

		// Tool returns null (Void) to the LLM
		assertThat(output).isNull();

		// Sinks and internal rendered list capture the resolved authentic book card
		verify(cache).resolveByIds(List.of(10L));
		assertThat(sinkCapture).containsExactly(book1);
		assertThat(tool.getRenderedBooks()).containsExactly(book1);
	}

	@Test
	void handlesEmptyOrNullGracefully() {
		DisplayBookCardsTool tool = new DisplayBookCardsTool(cache);
		assertThat(tool.execute(null)).isNull();
		assertThat(tool.execute(new DisplayBookCardsInput(List.of()))).isNull();
	}
}

