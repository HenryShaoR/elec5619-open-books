package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.List;

import elec5619_lab07_group02.bookStore.model.Author;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.BookTag;

/**
 * Normalized book details returned to the AI by {@link FindBooksByTagsTool},
 * cached in {@link BookToolCache}, and sent to the frontend for card rendering.
 */
public record BookToolResult(
		Long id,
		String title,
		List<String> authors,
		String isbn,
		String description,
		List<String> tags,
		String coverImage) {

	public static BookToolResult from(BookEdition edition) {
		if (edition == null) {
			return null;
		}

		List<String> authors = (edition.getAuthors() != null)
				? edition.getAuthors().stream().map(Author::getName).toList()
				: List.of();

		List<String> tags = (edition.getTags() != null)
				? edition.getTags().stream().map(BookTag::name).toList()
				: List.of();

		String cover = edition.getCoverImage();
		if (cover != null && cover.startsWith("/api/books/covers/") && !cover.contains("?")) {
			long version = edition.getCreatedAt() != null ? edition.getCreatedAt().toEpochMilli() : 1L;
			cover = cover + "?v=" + version;
		}

		return new BookToolResult(
				edition.getId(),
				edition.getTitle(),
				authors,
				edition.getIsbn13(),
				edition.getDescription(),
				tags,
				cover);
	}
}

