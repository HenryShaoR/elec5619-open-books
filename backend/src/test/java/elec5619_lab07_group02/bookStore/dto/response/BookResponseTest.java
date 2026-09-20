package elec5619_lab07_group02.bookStore.dto.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.model.Author;
import elec5619_lab07_group02.bookStore.model.BookEdition;

class BookResponseTest {

	@Test
	void fromAppendsVersionParameterToLocalCoverProxyUrl() {
		BookEdition edition = new BookEdition("Clean Architecture");
		ReflectionTestUtils.setField(edition, "id", 101L);
		edition.setIsbn13("9780134494166");
		edition.setPrice(new BigDecimal("49.99"));
		edition.setBookType("HARDCOVER");
		edition.setPageNumber(432);
		edition.setDescription("Software architecture guide.");
		edition.setAuthors(Set.of(new Author("Robert C. Martin")));
		edition.setCoverImage("/api/books/covers/9780134494166.jpg");
		Instant now = Instant.ofEpochMilli(1700000000000L);
		ReflectionTestUtils.setField(edition, "createdAt", now);

		BookResponse response = BookResponse.from(edition);

		assertThat(response.id()).isEqualTo(101L);
		assertThat(response.title()).isEqualTo("Clean Architecture");
		assertThat(response.authors()).containsExactly("Robert C. Martin");
		assertThat(response.isbn13()).isEqualTo("9780134494166");
		assertThat(response.price()).isEqualByComparingTo("49.99");
		assertThat(response.coverImage()).isEqualTo("/api/books/covers/9780134494166.jpg?v=1700000000000");
	}

	@Test
	void fromPreservesExternalOrNullCoverUrlsWithoutAddingVersion() {
		BookEdition externalBook = new BookEdition("External Book");
		externalBook.setCoverImage("https://example.com/cover.jpg");
		BookResponse resp1 = BookResponse.from(externalBook);
		assertThat(resp1.coverImage()).isEqualTo("https://example.com/cover.jpg");

		BookEdition noCoverBook = new BookEdition("No Cover Book");
		noCoverBook.setCoverImage(null);
		BookResponse resp2 = BookResponse.from(noCoverBook);
		assertThat(resp2.coverImage()).isNull();
	}

	@Test
	void fromDoesNotDuplicateQueryParamIfAlreadyVersioned() {
		BookEdition edition = new BookEdition("Already Versioned");
		edition.setCoverImage("/api/books/covers/123.jpg?v=999");
		BookResponse resp = BookResponse.from(edition);
		assertThat(resp.coverImage()).isEqualTo("/api/books/covers/123.jpg?v=999");
	}
}
