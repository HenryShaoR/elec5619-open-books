package elec5619_lab07_group02.bookStore.provider;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.match.MockRestRequestMatchers;
import org.springframework.test.web.client.response.MockRestResponseCreators;
import org.springframework.web.client.RestClient;

import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;

class OpenLibraryProviderTest {

	private RestClient restClient;
	private MockRestServiceServer mockServer;
	private OpenLibraryProvider provider;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://openlibrary.org");
		mockServer = MockRestServiceServer.bindTo(builder).build();
		restClient = builder.build();
		provider = new OpenLibraryProvider(restClient);
	}

	@Test
	void providerNameIsOpenLibrary() {
		assertThat(provider.getProviderName()).isEqualTo("OpenLibrary");
	}

	@Test
	void cleanIsbnSanitizesCorrectly() {
		assertThat(BookProviderClient.cleanIsbn(" 978-0-593-13520-4 ")).isEqualTo("9780593135204");
		assertThat(BookProviderClient.cleanIsbn("0-262-03384-x")).isEqualTo("026203384X");
		assertThat(BookProviderClient.cleanIsbn(null)).isNull();
		assertThat(BookProviderClient.cleanIsbn("   ")).isNull();
	}

	@Test
	void validatesIsbnFormats() {
		assertThat(BookProviderClient.isValidIsbn13("9780593135204")).isTrue();
		assertThat(BookProviderClient.isValidIsbn13("123")).isFalse();
		assertThat(BookProviderClient.isValidIsbn13(null)).isFalse();
		assertThat(BookProviderClient.isValidIsbn10("026203384X")).isTrue();
		assertThat(BookProviderClient.isValidIsbn10("0262033841")).isTrue();
		assertThat(BookProviderClient.isValidIsbn10("9780593135204")).isFalse();
		assertThat(BookProviderClient.isValidIsbn10(null)).isFalse();

		assertThat(BookProviderClient.isbn10ToIsbn13("0441172717")).isEqualTo("9780441172719");
		assertThat(BookProviderClient.isbn10ToIsbn13("026203384X")).isEqualTo("9780262033848");
		assertThat(BookProviderClient.isbn10ToIsbn13("0262033844")).isEqualTo("9780262033848");
		assertThat(BookProviderClient.isbn10ToIsbn13("9780441172719")).isEqualTo("9780441172719");
		assertThat(BookProviderClient.isbn10ToIsbn13("123")).isNull();
		assertThat(BookProviderClient.isbn10ToIsbn13(null)).isNull();
	}

	@Test
	void findByIsbnReturnsEmptyWhenNotFound() {
		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("/isbn/9780000000000.json")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withSuccess("{}", MediaType.APPLICATION_JSON));

		Optional<BookCandidateDto> result = provider.findByIsbn("9780000000000");

		assertThat(result).isEmpty();
	}

	@Test
	void findByIsbnMapsCorrectly() {
		String mockJson = """
				{
				  "title": "Harry Potter and the Philosopher's Stone",
				  "publish_date": "1997",
				  "number_of_pages": 302,
				  "publishers": ["Bloomsbury"],
				  "isbn_13": ["9781408855652"],
				  "covers": [15155833],
				  "authors": [{"key": "/authors/OL123A"}]
				}
				""";

		String mockAuthorJson = """
				{
				  "name": "J. K. Rowling"
				}
				""";

		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("/isbn/9781408855652.json")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withSuccess(mockJson, MediaType.APPLICATION_JSON));

		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("/authors/OL123A.json")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withSuccess(mockAuthorJson, MediaType.APPLICATION_JSON));

		Optional<BookCandidateDto> result = provider.findByIsbn("9781408855652");

		assertThat(result).isPresent();
		BookCandidateDto book = result.get();
		assertThat(book.title()).isEqualTo("Harry Potter and the Philosopher's Stone");
		assertThat(book.authors()).containsExactly("J. K. Rowling");
		assertThat(book.isbn13()).isEqualTo("9781408855652");
		assertThat(book.coverImage()).isEqualTo("https://covers.openlibrary.org/b/id/15155833-L.jpg");
	}

	@Test
	void handlesBlankQueryGracefully() {
		List<BookCandidateDto> results = provider.search("   ", 10);
		assertThat(results).isEmpty();

		assertThat(provider.search(null, 5)).isEmpty();
		assertThat(provider.getProviderName()).isEqualTo("OpenLibrary");
	}

	@Test
	void searchReturnsSingletonListWhenIsbnMatches() {
		String mockJson = """
				{
				  "title": "Clean Code",
				  "publish_date": "2008",
				  "isbn_13": ["9780132350884"]
				}
				""";
		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("/isbn/9780132350884.json")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withSuccess(mockJson, MediaType.APPLICATION_JSON));

		List<BookCandidateDto> results = provider.search("9780132350884", 10);

		assertThat(results).hasSize(1);
		assertThat(results.get(0).title()).isEqualTo("Clean Code");
	}

	@Test
	void findByIsbnHandlesIsbn10AndCoverFallbacks() {
		String mockJson = """
				{
				  "title": "Introduction to Algorithms",
				  "publish_date": "99",
				  "isbn_10": ["0262033844"]
				}
				""";
		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("/isbn/0262033844.json")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withSuccess(mockJson, MediaType.APPLICATION_JSON));

		Optional<BookCandidateDto> result = provider.findByIsbn("0262033844");

		assertThat(result).isPresent();
		BookCandidateDto book = result.get();
		assertThat(book.title()).isEqualTo("Introduction to Algorithms");
		assertThat(book.isbn13()).isEqualTo("9780262033848");
		assertThat(book.publishYear()).isNull();
		assertThat(book.publisher()).isNull();
		assertThat(book.authors()).isEmpty();
		assertThat(book.coverImage()).isEqualTo("https://covers.openlibrary.org/b/isbn/0262033844-L.jpg");
	}

	@Test
	void findByIsbnHandlesAuthorFetchErrorGracefully() {
		String mockJson = """
				{
				  "title": "Some Book",
				  "authors": [
				    {"key": null},
				    {"key": "/authors/OL_ERROR"}
				  ]
				}
				""";
		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("/isbn/9781408855652.json")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withSuccess(mockJson, MediaType.APPLICATION_JSON));

		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("/authors/OL_ERROR.json")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withServerError());

		Optional<BookCandidateDto> result = provider.findByIsbn("9781408855652");

		assertThat(result).isPresent();
		assertThat(result.get().authors()).isEmpty();
	}

	@Test
	void findByIsbnHandlesServerErrorGracefully() {
		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("/isbn/9781408855652.json")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withServerError());

		Optional<BookCandidateDto> result = provider.findByIsbn("9781408855652");

		assertThat(result).isEmpty();
	}

	@Test
	void defaultConstructorCanBeInstantiated() {
		OpenLibraryProvider defaultProvider = new OpenLibraryProvider();
		assertThat(defaultProvider.getProviderName()).isEqualTo("OpenLibrary");
	}

	@Test
	void searchWithDefaultLimitDelegates() {
		String mockJson = """
				{
				  "title": "Clean Code",
				  "isbn_13": ["9780132350884"]
				}
				""";
		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("/isbn/9780132350884.json")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withSuccess(mockJson, MediaType.APPLICATION_JSON));

		List<BookCandidateDto> results = provider.search("9780132350884");

		assertThat(results).hasSize(1);
		assertThat(results.get(0).title()).isEqualTo("Clean Code");
	}

	@Test
	void findByIsbnReturnsEmptyForInvalidOrNullIsbn() {
		assertThat(provider.findByIsbn(null)).isEmpty();
		assertThat(provider.findByIsbn("")).isEmpty();
		assertThat(provider.findByIsbn("invalid-isbn-xyz")).isEmpty();
	}

	@Test
	void findByIsbnHandlesNullAuthorNameAndEmptyIsbnLists() {
		String mockJson = """
				{
				  "title": "Book With Null Author Name",
				  "authors": [{"key": "/authors/OL_NULL"}],
				  "isbn_10": [],
				  "isbn_13": []
				}
				""";
		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("/isbn/9781408855652.json")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withSuccess(mockJson, MediaType.APPLICATION_JSON));

		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("/authors/OL_NULL.json")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withSuccess("{\"name\": null}", MediaType.APPLICATION_JSON));

		Optional<BookCandidateDto> result = provider.findByIsbn("9781408855652");

		assertThat(result).isPresent();
		assertThat(result.get().authors()).isEmpty();
	}
}
