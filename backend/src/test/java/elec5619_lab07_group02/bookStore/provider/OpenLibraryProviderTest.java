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
		assertThat(BookProviderClient.isValidIsbn10("026203384X")).isTrue();
		assertThat(BookProviderClient.isValidIsbn10("0262033841")).isTrue();
		assertThat(BookProviderClient.isValidIsbn10("9780593135204")).isFalse();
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
	}
}
