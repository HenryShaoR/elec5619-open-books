package elec5619_lab07_group02.bookStore.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import elec5619_lab07_group02.bookStore.model.Author;
import elec5619_lab07_group02.bookStore.model.BookEdition;

/** A catalogue entry as returned to the client. */
public record BookResponse(
		Long id,
		String title,
		List<String> authors,
		String isbn13,
		String isbn10,
		BigDecimal price,
		String bookType,
		Integer pageNumber,
		String description,
		String coverImage,
		BigDecimal rating,
		Integer ratingNumber,
		Instant createdAt) {

	public static BookResponse from(BookEdition edition) {
		String cover = edition.getCoverImage();
		if (cover != null && cover.startsWith("/api/books/covers/") && !cover.contains("?")) {
			long version = edition.getCreatedAt() != null ? edition.getCreatedAt().toEpochMilli() : 1L;
			cover = cover + "?v=" + version;
		}
		return new BookResponse(
				edition.getId(),
				edition.getTitle(),
				edition.getAuthors().stream().map(Author::getName).toList(),
				edition.getIsbn13(),
				edition.getIsbn10(),
				edition.getPrice(),
				edition.getBookType(),
				edition.getPageNumber(),
				edition.getDescription(),
				cover,
				edition.getRating(),
				edition.getRatingNumber(),
				edition.getCreatedAt());
	}
}
