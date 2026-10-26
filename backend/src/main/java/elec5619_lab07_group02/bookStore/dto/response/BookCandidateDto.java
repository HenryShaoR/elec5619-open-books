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
		Integer pageNumber,
		String description,
		String coverImage,
		String publishYear,
		String publisher,
		String provider,
		List<String> tags) {

	public BookCandidateDto(
			String title,
			List<String> authors,
			String isbn13,
			Integer pageNumber,
			String description,
			String coverImage,
			String publishYear,
			String publisher,
			String provider) {
		this(title, authors, isbn13, pageNumber, description, coverImage, publishYear, publisher, provider, List.of());
	}
}
