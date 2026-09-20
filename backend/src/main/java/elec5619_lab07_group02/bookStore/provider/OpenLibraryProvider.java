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

	public record OpenLibraryDoc(
			String key,
			String title,
			List<String> author_name,
			List<String> isbn,
			Long cover_i,
			Integer number_of_pages_median,
			Integer number_of_pages,
			Integer first_publish_year,
			List<String> publisher) {
	}

	public record OpenLibrarySearchResponse(
			Integer numFound,
			List<OpenLibraryDoc> docs) {
	}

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

		String trimmed = query.trim();
		String cleanedPossibleIsbn = cleanIsbn(trimmed);
		boolean isIsbn = isValidIsbn10(cleanedPossibleIsbn) || isValidIsbn13(cleanedPossibleIsbn);

		int safeLimit = Math.max(1, Math.min(limit, 30));

		try {
			OpenLibrarySearchResponse response = restClient.get()
					.uri(uriBuilder -> {
						var builder = uriBuilder.path("/search.json");
						if (isIsbn) {
							builder.queryParam("isbn", cleanedPossibleIsbn);
							builder.queryParam("limit", 1);
							// Omitting the 'isbn' field here is critical: popular titles have
							// thousands of edition ISBNs which cause Solr queries to exceed 10s and time out.
							builder.queryParam("fields", "key,title,author_name,cover_i,number_of_pages_median,number_of_pages,first_publish_year,publisher");
						} else {
							builder.queryParam("q", trimmed);
							builder.queryParam("limit", safeLimit);
							builder.queryParam("fields", "key,title,author_name,isbn,cover_i,number_of_pages_median,first_publish_year,publisher");
						}
						return builder.build();
					})
					.retrieve()
					.body(OpenLibrarySearchResponse.class);

			if (response == null || response.docs() == null) {
				return Collections.emptyList();
			}

			List<BookCandidateDto> results = new ArrayList<>();
			for (OpenLibraryDoc doc : response.docs()) {
				BookCandidateDto candidate = mapDocToCandidate(doc, isIsbn ? cleanedPossibleIsbn : null);
				if (candidate != null) {
					results.add(candidate);
				}
			}
			return results;
		} catch (Exception e) {
			log.warn("OpenLibrary search failed for query '{}': {}", trimmed, e.getMessage());
			return Collections.emptyList();
		}
	}

	@Override
	public Optional<BookCandidateDto> findByIsbn(String isbn) {
		String cleaned = cleanIsbn(isbn);
		if (cleaned == null || (!isValidIsbn10(cleaned) && !isValidIsbn13(cleaned))) {
			return Optional.empty();
		}

		List<BookCandidateDto> candidates = search(cleaned, 1);
		if (candidates.isEmpty()) {
			return Optional.empty();
		}

		return Optional.of(candidates.get(0));
	}

	private BookCandidateDto mapDocToCandidate(OpenLibraryDoc doc, String queriedIsbn) {
		if (doc == null || doc.title() == null || doc.title().isBlank()) {
			return null;
		}

		String title = doc.title().trim();
		List<String> authors = doc.author_name() != null ? doc.author_name() : Collections.emptyList();

		String isbn10 = null;
		String isbn13 = null;

		if (queriedIsbn != null) {
			if (isValidIsbn13(queriedIsbn)) {
				isbn13 = queriedIsbn;
			} else if (isValidIsbn10(queriedIsbn)) {
				isbn10 = queriedIsbn;
			}
		}

		if (doc.isbn() != null) {
			for (String item : doc.isbn()) {
				String candidateIsbn = cleanIsbn(item);
				if (candidateIsbn != null) {
					if (isbn13 == null && isValidIsbn13(candidateIsbn)) {
						isbn13 = candidateIsbn;
					} else if (isbn10 == null && isValidIsbn10(candidateIsbn)) {
						isbn10 = candidateIsbn;
					}
				}
			}
		}

		Integer pageNumber = doc.number_of_pages_median() != null
				? doc.number_of_pages_median()
				: doc.number_of_pages();

		String coverImage = null;
		if (doc.cover_i() != null && doc.cover_i() > 0) {
			coverImage = COVER_BASE_URL + "/id/" + doc.cover_i() + "-L.jpg";
		} else if (isbn13 != null) {
			coverImage = COVER_BASE_URL + "/isbn/" + isbn13 + "-L.jpg";
		} else if (isbn10 != null) {
			coverImage = COVER_BASE_URL + "/isbn/" + isbn10 + "-L.jpg";
		}

		String publishYear = doc.first_publish_year() != null
				? String.valueOf(doc.first_publish_year())
				: null;

		String publisher = (doc.publisher() != null && !doc.publisher().isEmpty())
				? doc.publisher().get(0)
				: null;

		return new BookCandidateDto(
				title,
				authors,
				isbn13,
				isbn10,
				pageNumber,
				null,
				coverImage,
				publishYear,
				publisher,
				PROVIDER_NAME);
	}
}
