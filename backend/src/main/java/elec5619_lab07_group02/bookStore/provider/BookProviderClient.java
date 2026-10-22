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

	/**
	 * Converts an ISBN-10 to an ISBN-13 by prepending "978" and recalculating the checksum digit.
	 * If the input is already a valid ISBN-13, returns it. If invalid, returns null.
	 */
	public static String isbn10ToIsbn13(String rawIsbn10) {
		String cleaned = cleanIsbn(rawIsbn10);
		if (cleaned == null) {
			return null;
		}
		if (isValidIsbn13(cleaned)) {
			return cleaned;
		}
		if (!isValidIsbn10(cleaned)) {
			return null;
		}
		String core = "978" + cleaned.substring(0, 9);
		int sum = 0;
		for (int i = 0; i < 12; i++) {
			int digit = Character.digit(core.charAt(i), 10);
			sum += (i % 2 == 0) ? digit : digit * 3;
		}
		int remainder = sum % 10;
		int checksum = (remainder == 0) ? 0 : 10 - remainder;
		return core + checksum;
	}
}

