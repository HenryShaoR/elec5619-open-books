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
	void searchesAndMapsOpenLibraryJsonDocs() {
		String mockJson = """
				{
				  "numFound": 1,
				  "docs": [
				    {
				      "key": "/works/OL123W",
				      "title": "Dune",
				      "author_name": ["Frank Herbert"],
				      "isbn": ["9780441172719", "0441172717"],
				      "cover_i": 8234567,
				      "number_of_pages_median": 896,
				      "first_publish_year": 1965,
				      "publisher": ["Chilton Books"]
				    }
				  ]
				}
				""";

		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("/search.json")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withSuccess(mockJson, MediaType.APPLICATION_JSON));

		List<BookCandidateDto> results = provider.search("Dune", 5);

		assertThat(results).hasSize(1);
		BookCandidateDto book = results.get(0);
		assertThat(book.title()).isEqualTo("Dune");
		assertThat(book.authors()).containsExactly("Frank Herbert");
		assertThat(book.isbn13()).isEqualTo("9780441172719");
		assertThat(book.isbn10()).isEqualTo("0441172717");
		assertThat(book.pageNumber()).isEqualTo(896);
		assertThat(book.publishYear()).isEqualTo("1965");
		assertThat(book.publisher()).isEqualTo("Chilton Books");
		assertThat(book.coverImage()).isEqualTo("https://covers.openlibrary.org/b/id/8234567-L.jpg");
		assertThat(book.provider()).isEqualTo("OpenLibrary");
	}

	@Test
	void findByIsbnReturnsEmptyWhenNotFound() {
		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("/search.json")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withSuccess("{\"numFound\": 0, \"docs\": []}", MediaType.APPLICATION_JSON));

		Optional<BookCandidateDto> result = provider.findByIsbn("9780000000000");

		assertThat(result).isEmpty();
	}

	@Test
	void findByIsbnMapsCorrectly() {
		String mockJson = """
				{
				  "numFound": 1,
				  "docs": [
				    {
				      "key": "/works/OL82563W",
				      "title": "Harry Potter and the Philosopher's Stone",
				      "author_name": ["J. K. Rowling"],
				      "cover_i": 15155833,
				      "number_of_pages_median": 302,
				      "first_publish_year": 1997,
				      "publisher": ["Bloomsbury"]
				    }
				  ]
				}
				""";

		mockServer.expect(MockRestRequestMatchers.requestTo(org.hamcrest.Matchers.containsString("isbn=9781408855652")))
				.andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
				.andRespond(MockRestResponseCreators.withSuccess(mockJson, MediaType.APPLICATION_JSON));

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
