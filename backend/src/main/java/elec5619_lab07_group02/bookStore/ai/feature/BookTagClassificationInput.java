package elec5619_lab07_group02.bookStore.ai.feature;

import java.util.List;

/**
 * Input metadata supplied to {@link BookTagClassificationFeature} for classifying book tags.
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
}
