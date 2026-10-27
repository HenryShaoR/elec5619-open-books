package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Concrete tool allowing the AI to select and display book cards in the frontend UI.
 *
 * <p>Receives a list of book IDs, fetches authentic book details from the 1-minute {@link BookToolCache}
 * (with database fallback), passes them to the registered card sink, and returns {@code null} ({@link Void})
 * so no output payload is sent back to the LLM.
 */
@Component
public class DisplayBookCardsTool extends AiTool<DisplayBookCardsInput, Void> {

	public static final String TOOL_NAME = "display_book_cards";

	private final BookToolCache bookToolCache;
	private final Consumer<List<BookToolResult>> cardSink;
	private final List<BookToolResult> renderedBooks = Collections.synchronizedList(new ArrayList<>());

	@Autowired
	public DisplayBookCardsTool(BookToolCache bookToolCache, ObjectMapper objectMapper) {
		this(bookToolCache, null, objectMapper);
	}

	public DisplayBookCardsTool(BookToolCache bookToolCache) {
		this(bookToolCache, null, new ObjectMapper());
	}

	public DisplayBookCardsTool(BookToolCache bookToolCache, Consumer<List<BookToolResult>> cardSink) {
		this(bookToolCache, cardSink, new ObjectMapper());
	}

	public DisplayBookCardsTool(
			BookToolCache bookToolCache,
			Consumer<List<BookToolResult>> cardSink,
			ObjectMapper objectMapper) {
		super(objectMapper);
		this.bookToolCache = bookToolCache;
		this.cardSink = cardSink;
	}

	@Override
	public String getName() {
		return TOOL_NAME;
	}

	@Override
	public String getDescription() {
		return "Triggers the frontend UI to display interactive book cards for the specified book IDs. "
				+ "Call this tool using the book IDs obtained from find_books_by_tags that best match the user's request. "
				+ "This tool has no output.";
	}

	@Override
	public Map<String, Object> getParameterSchema() {
		return Map.of(
				"type", "object",
				"properties", Map.of(
						"bookIds", Map.of(
								"type", "array",
								"description", "List of book IDs to display to the user as cards",
								"items", Map.of("type", "integer"))),
				"required", List.of("bookIds"));
	}

	@Override
	public Class<DisplayBookCardsInput> getInputType() {
		return DisplayBookCardsInput.class;
	}

	@Override
	public Void execute(DisplayBookCardsInput input) {
		if (input == null || input.bookIds() == null || input.bookIds().isEmpty() || bookToolCache == null) {
			return null;
		}

		List<BookToolResult> resolved = bookToolCache.resolveByIds(input.bookIds());
		if (resolved != null && !resolved.isEmpty()) {
			renderedBooks.addAll(resolved);
			if (cardSink != null) {
				cardSink.accept(resolved);
			}
		}

		return null;
	}

	/**
	 * Returns the books triggered for rendering by this tool instance.
	 */
	public List<BookToolResult> getRenderedBooks() {
		synchronized (renderedBooks) {
			return List.copyOf(renderedBooks);
		}
	}
}

