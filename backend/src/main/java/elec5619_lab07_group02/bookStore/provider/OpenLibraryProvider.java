package elec5619_lab07_group02.bookStore.provider;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;

/**
 * Concrete {@link BookProviderClient} implementation backed by OpenLibrary.org.
 *
 * <p>Uses OpenLibrary's Search API and Covers API to retrieve structured book
 * metadata and high-resolution book jackets.
 */
@Component
public class OpenLibraryProvider extends BookProviderClient {

	private static final Logger log = LoggerFactory.getLogger(OpenLibraryProvider.class);

	private static final String PROVIDER_NAME = "OpenLibrary";
	private static final String BASE_URL = "https://openlibrary.org";
	private static final String COVER_BASE_URL = "https://covers.openlibrary.org/b";
	private static final String USER_AGENT = "OpenBooks/1.0 (Lab07-BookStore; admin-console)";

	private final RestClient restClient;

	public record OpenLibraryAuthorRef(String key) {}
	
	public record OpenLibraryEdition(
			String title,
			List<OpenLibraryAuthorRef> authors,
			String publish_date,
			Integer number_of_pages,
			List<String> publishers,
			List<Long> covers,
			List<String> isbn_10,
			List<String> isbn_13) {
	}

	public record OpenLibraryAuthor(String name) {}

	public OpenLibraryProvider() {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(Duration.ofSeconds(10));
		requestFactory.setReadTimeout(Duration.ofSeconds(30));

		this.restClient = RestClient.builder()
				.baseUrl(BASE_URL)
				.requestFactory(requestFactory)
				.defaultHeader("User-Agent", USER_AGENT)
				.defaultHeader("Accept", "application/json")
				.build();
	}

	// Constructor for testing with a custom RestClient
	public OpenLibraryProvider(RestClient restClient) {
		this.restClient = restClient;
	}

	@Override
	public String getProviderName() {
		return PROVIDER_NAME;
	}

	@Override
	public List<BookCandidateDto> search(String query, int limit) {
		if (query == null || query.trim().isEmpty()) {
			return Collections.emptyList();
		}
		
		Optional<BookCandidateDto> result = findByIsbn(query);
		return result.map(Collections::singletonList).orElse(Collections.emptyList());
	}

	@Override
	public Optional<BookCandidateDto> findByIsbn(String isbn) {
		String cleaned = cleanIsbn(isbn);
		if (cleaned == null || (!isValidIsbn10(cleaned) && !isValidIsbn13(cleaned))) {
			return Optional.empty();
		}

		try {
			OpenLibraryEdition edition = restClient.get()
					.uri("/isbn/" + cleaned + ".json")
					.retrieve()
					.body(OpenLibraryEdition.class);

			if (edition == null || edition.title() == null) {
				return Optional.empty();
			}

			return Optional.of(mapEditionToCandidate(edition, cleaned));
		} catch (Exception e) {
			log.warn("OpenLibrary ISBN search failed for '{}': {}", cleaned, e.getMessage());
			return Optional.empty();
		}
	}

	private BookCandidateDto mapEditionToCandidate(OpenLibraryEdition edition, String queriedIsbn) {
		String title = edition.title() != null ? edition.title().trim() : "Untitled";
		if (title.length() > 200) {
			title = title.substring(0, 200).trim();
		}

		List<String> authorNames = new ArrayList<>();

		if (edition.authors() != null) {
			for (OpenLibraryAuthorRef ref : edition.authors()) {
				if (ref.key() != null) {
					try {
						OpenLibraryAuthor author = restClient.get()
								.uri(ref.key() + ".json")
								.retrieve()
								.body(OpenLibraryAuthor.class);
						if (author != null && author.name() != null) {
							String name = author.name().trim();
							if (name.length() > 100) {
								name = name.substring(0, 100).trim();
							}
							if (!name.isEmpty()) {
								authorNames.add(name);
							}
						}
					} catch (Exception e) {
						log.warn("Failed to fetch author {}: {}", ref.key(), e.getMessage());
					}
				}
			}
		}

		String cleanQuery = cleanIsbn(queriedIsbn);
		String isbn10 = (cleanQuery != null && isValidIsbn10(cleanQuery)) ? cleanQuery : null;
		String isbn13 = (cleanQuery != null && isValidIsbn13(cleanQuery)) ? cleanQuery : null;

		if (edition.isbn_10() != null) {
			for (String raw : edition.isbn_10()) {
				String cleaned = cleanIsbn(raw);
				if (isValidIsbn10(cleaned)) {
					isbn10 = cleaned;
					break;
				}
			}
		}
		if (edition.isbn_13() != null) {
			for (String raw : edition.isbn_13()) {
				String cleaned = cleanIsbn(raw);
				if (isValidIsbn13(cleaned)) {
					isbn13 = cleaned;
					break;
				}
			}
		}
		if (isbn13 == null && isbn10 != null) {
			isbn13 = isbn10ToIsbn13(isbn10);
		}

		Integer pageNumber = edition.number_of_pages();
		if (pageNumber != null && pageNumber <= 0) {
			pageNumber = null;
		}

		String coverImage = null;
		if (edition.covers() != null && !edition.covers().isEmpty()) {
			coverImage = COVER_BASE_URL + "/id/" + edition.covers().get(0) + "-L.jpg";
		} else if (cleanQuery != null && isValidIsbn10(cleanQuery)) {
			coverImage = COVER_BASE_URL + "/isbn/" + cleanQuery + "-L.jpg";
		} else if (isbn13 != null) {
			coverImage = COVER_BASE_URL + "/isbn/" + isbn13 + "-L.jpg";
		} else if (isbn10 != null) {
			coverImage = COVER_BASE_URL + "/isbn/" + isbn10 + "-L.jpg";
		}

		String publishYear = null;
		if (edition.publish_date() != null) {
			java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\b(\\d{4})\\b").matcher(edition.publish_date());
			if (matcher.find()) {
				publishYear = matcher.group(1);
			} else if (edition.publish_date().trim().length() >= 4 && edition.publish_date().trim().matches("^\\d{4}.*")) {
				publishYear = edition.publish_date().trim().substring(0, 4);
			}
		}

		String publisher = (edition.publishers() != null && !edition.publishers().isEmpty())
				? edition.publishers().get(0)
				: null;

		return new BookCandidateDto(
				title,
				authorNames,
				isbn13,
				pageNumber,
				null, // description
				coverImage,
				publishYear,
				publisher,
				PROVIDER_NAME);
	}
}
