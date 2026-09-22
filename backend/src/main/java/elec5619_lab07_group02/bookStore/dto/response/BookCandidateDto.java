package elec5619_lab07_group02.bookStore.dto.response;

import java.util.List;

/**
 * Standardized DTO for book candidates returned by external providers
 * (e.g. OpenLibrary, Google Books).
 */
public record BookCandidateDto(
		String title,
		List<String> authors,
		String isbn13,
		String isbn10,
		Integer pageNumber,
		String description,
		String coverImage,
		String publishYear,
		String publisher,
		String provider) {
}
