package elec5619_lab07_group02.bookStore.ai.feature;

import java.util.List;

/**
 * Input metadata supplied to {@link BookDescriptionFeature} for synopsis generation.
 */
public record BookDescriptionInput(
		String title,
		List<String> authors,
		String isbn13,
		String publisher,
		String publishYear,
		String bookType) {

	public BookDescriptionInput {
		title = (title == null) ? "" : title.trim();
		authors = (authors == null) ? List.of() : List.copyOf(authors);
	}
}
