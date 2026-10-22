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

	@Test
	void fromFallsBackToDefaultVersionWhenCreatedAtIsNull() {
		BookEdition edition = new BookEdition("No Created At");
		edition.setCoverImage("/api/books/covers/test.jpg");
		ReflectionTestUtils.setField(edition, "createdAt", null);

		BookResponse resp = BookResponse.from(edition);
		assertThat(resp.coverImage()).isEqualTo("/api/books/covers/test.jpg?v=1");
	}

	@Test
	void fromGroupsCopiesProperlyAndFiltersUnavailableCopies() {
		BookEdition edition = new BookEdition("Domain-Driven Design");
		elec5619_lab07_group02.bookStore.model.User admin =
				new elec5619_lab07_group02.bookStore.model.User("admin@test.com", "h", "s", "admin");
		ReflectionTestUtils.setField(admin, "role", elec5619_lab07_group02.bookStore.model.User.Role.ADMIN);

		elec5619_lab07_group02.bookStore.model.User normalUser =
				new elec5619_lab07_group02.bookStore.model.User("user@test.com", "h", "s", "user");

		elec5619_lab07_group02.bookStore.model.BookCopy c1 =
				new elec5619_lab07_group02.bookStore.model.BookCopy(edition, admin, true, new BigDecimal("30.00"), new BigDecimal("5.00"));
		elec5619_lab07_group02.bookStore.model.BookCopy c2 =
				new elec5619_lab07_group02.bookStore.model.BookCopy(edition, admin, true, new BigDecimal("30.00"), new BigDecimal("5.00"));
		elec5619_lab07_group02.bookStore.model.BookCopy c3 =
				new elec5619_lab07_group02.bookStore.model.BookCopy(edition, normalUser, false, null, new BigDecimal("4.00"));
		elec5619_lab07_group02.bookStore.model.BookCopy c4 =
				new elec5619_lab07_group02.bookStore.model.BookCopy(edition, null, true, new BigDecimal("15.00"), null);
		elec5619_lab07_group02.bookStore.model.BookCopy unavailableCopy =
				new elec5619_lab07_group02.bookStore.model.BookCopy(edition, admin, true, new BigDecimal("30.00"), new BigDecimal("5.00"));
		unavailableCopy.setStatus(elec5619_lab07_group02.bookStore.model.BookCopy.Status.REMOVED);

		edition.setCopies(java.util.List.of(c1, c2, c3, c4, unavailableCopy));

		BookResponse response = BookResponse.from(edition);

		assertThat(response.availableCopies()).hasSize(3);

		CopyGroupResponse adminGroup = response.availableCopies().stream()
				.filter(g -> g.isPlatformUpload() && g.isNew())
				.findFirst().orElseThrow();
		assertThat(adminGroup.amount()).isEqualTo(2);
		assertThat(adminGroup.buyPrice()).isEqualByComparingTo("30.00");
		assertThat(adminGroup.rentPrice()).isEqualByComparingTo("5.00");

		CopyGroupResponse userGroup = response.availableCopies().stream()
				.filter(g -> !g.isPlatformUpload() && !g.isNew())
				.findFirst().orElseThrow();
		assertThat(userGroup.amount()).isEqualTo(1);
		assertThat(userGroup.buyPrice()).isNull();
		assertThat(userGroup.rentPrice()).isEqualByComparingTo("4.00");

		CopyGroupResponse noUserGroup = response.availableCopies().stream()
				.filter(g -> !g.isPlatformUpload() && g.isNew())
				.findFirst().orElseThrow();
		assertThat(noUserGroup.amount()).isEqualTo(1);
		assertThat(noUserGroup.buyPrice()).isEqualByComparingTo("15.00");
		assertThat(noUserGroup.rentPrice()).isNull();
	}
}
