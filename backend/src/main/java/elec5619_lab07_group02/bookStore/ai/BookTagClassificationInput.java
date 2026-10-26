package elec5619_lab07_group02.bookStore.ai;

import java.util.List;

/**
 * Input metadata supplied to {@link BookTagClassificationFeature} for classifying book tags.
 *
 * @param title       title of the book
 * @param authors     author names
 * @param description book description / synopsis to classify from (required)
 */
public record BookTagClassificationInput(
		String title,
		List<String> authors,
		String description) {

	public BookTagClassificationInput {
		title = (title == null) ? "" : title.trim();
		authors = (authors == null) ? List.of() : List.copyOf(authors);
		description = (description == null) ? "" : description.trim();
	}

	public static BookTagClassificationInput of(String title, String description) {
		return new BookTagClassificationInput(title, List.of(), description);
	}
}

