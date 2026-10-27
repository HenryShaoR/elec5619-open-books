package elec5619_lab07_group02.bookStore.ai.tool.dto;

import java.util.List;

/**
 * Tool input parameters for searching books by genre/category tags.
 *
 * @param tags list of category tags to filter by (e.g. ["FICTION", "SCIENCE_FICTION"])
 */
public record FindBooksByTagsInput(List<String> tags) {

	public FindBooksByTagsInput {
		tags = (tags == null) ? List.of() : List.copyOf(tags);
	}
}

