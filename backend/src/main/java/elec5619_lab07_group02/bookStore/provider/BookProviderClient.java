package elec5619_lab07_group02.bookStore.provider;

import java.util.List;
import java.util.Optional;

import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;

/**
 * Abstract base class for external book data providers (e.g. OpenLibrary,
 * Google Books).
 *
 * <p>Subclasses implement provider-specific search and lookup methods while
 * inheriting common ISBN parsing, validation, and sanitization routines.
 */
public abstract class BookProviderClient {

	/**
	 * Identifier for this provider (e.g. "OpenLibrary", "GoogleBooks").
	 */
	public abstract String getProviderName();

	/**
	 * Search for books by freeform query (title, author, or keyword).
	 *
	 * @param query search text
	 * @param limit maximum number of results to return
	 * @return list of matching candidate books
	 */
	public abstract List<BookCandidateDto> search(String query, int limit);

	/**
	 * Convenience overload with a sensible default limit.
	 */
	public List<BookCandidateDto> search(String query) {
		return search(query, 10);
	}

	/**
	 * Look up a single book candidate by ISBN (10 or 13 digits).
	 *
	 * @param isbn raw or formatted ISBN
	 * @return candidate book if found, or empty
	 */
	public abstract Optional<BookCandidateDto> findByIsbn(String isbn);

	/**
	 * Strips dashes, whitespace, and normalizes 'x' to uppercase.
	 */
	public static String cleanIsbn(String raw) {
		if (raw == null) {
			return null;
		}
		String cleaned = raw.replaceAll("[\\s-]+", "").toUpperCase();
		return cleaned.isEmpty() ? null : cleaned;
	}

	/**
	 * Validates whether the cleaned string conforms to ISBN-10 format.
	 */
	public static boolean isValidIsbn10(String cleaned) {
		return cleaned != null && cleaned.matches("^[0-9]{9}[0-9X]$");
	}

	/**
	 * Validates whether the cleaned string conforms to ISBN-13 format.
	 */
	public static boolean isValidIsbn13(String cleaned) {
		return cleaned != null && cleaned.matches("^[0-9]{13}$");
	}
}
