package elec5619_lab07_group02.bookStore.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ModelEntitiesTest {

	@Test
	void testUserEntityMethodsAndTransitions() {
		User user = new User("alice@example.com", "hash123", "salt123", "alice");
		ReflectionTestUtils.setField(user, "id", 1L);

		assertThat(user.getId()).isEqualTo(1L);
		assertThat(user.getEmail()).isEqualTo("alice@example.com");
		assertThat(user.getPasswordHash()).isEqualTo("hash123");
		assertThat(user.getPasswordSalt()).isEqualTo("salt123");
		assertThat(user.getUsername()).isEqualTo("alice");
		assertThat(user.getRole()).isEqualTo(User.Role.USER);
		assertThat(user.getStatus()).isEqualTo(User.Status.ACTIVE);
		assertThat(user.getAvatarUrl()).isNull();
		assertThat(user.getLastLoginAt()).isNull();

		user.setUsername("alice_updated");
		assertThat(user.getUsername()).isEqualTo("alice_updated");

		user.changePassword("newHash", "newSalt");
		assertThat(user.getPasswordHash()).isEqualTo("newHash");
		assertThat(user.getPasswordSalt()).isEqualTo("newSalt");

		Instant loginTime = Instant.now();
		user.markLoggedInAt(loginTime);
		assertThat(user.getLastLoginAt()).isEqualTo(loginTime);

		user.suspend();
		assertThat(user.getStatus()).isEqualTo(User.Status.SUSPENDED);

		user.activate();
		assertThat(user.getStatus()).isEqualTo(User.Status.ACTIVE);

		Instant created = Instant.now().minusSeconds(100);
		ReflectionTestUtils.setField(user, "createdAt", created);
		assertThat(user.getCreatedAt()).isEqualTo(created);

		// JPA default constructor
		User empty = new User();
		assertThat(empty.getEmail()).isNull();
	}

	@Test
	void testAuthorEntityGettersAndSetters() {
		Author author = new Author("Frank Herbert");
		ReflectionTestUtils.setField(author, "id", 10L);

		assertThat(author.getId()).isEqualTo(10L);
		assertThat(author.getName()).isEqualTo("Frank Herbert");

		author.setName("F. Herbert");
		assertThat(author.getName()).isEqualTo("F. Herbert");

		Instant created = Instant.now();
		ReflectionTestUtils.setField(author, "createdAt", created);
		assertThat(author.getCreatedAt()).isEqualTo(created);

		Author empty = new Author();
		assertThat(empty.getName()).isNull();
	}

	@Test
	void testBookEditionEntityGettersAndSetters() {
		BookEdition edition = new BookEdition("Dune");
		ReflectionTestUtils.setField(edition, "id", 100L);

		edition.setIsbn13("9780441172719");
		edition.setPrice(new BigDecimal("29.99"));
		edition.setBookType("PAPERBACK");
		edition.setPageNumber(896);
		edition.setDescription("A desert planet.");
		edition.setCoverImage("https://example.com/dune.jpg");
		edition.setPublisher("\"Chilton Books\"");
		Instant publishDate = Instant.parse("1965-01-01T00:00:00Z");
		edition.setPublishDate(publishDate);
		org.springframework.test.util.ReflectionTestUtils.setField(edition, "rating", new BigDecimal("4.85"));
		org.springframework.test.util.ReflectionTestUtils.setField(edition, "ratingNumber", 1200);

		Author author = new Author("Frank Herbert");
		edition.setAuthors(Set.of(author));

		assertThat(edition.getId()).isEqualTo(100L);
		assertThat(edition.getTitle()).isEqualTo("Dune");
		assertThat(edition.getIsbn13()).isEqualTo("9780441172719");
		assertThat(edition.getPrice()).isEqualByComparingTo("29.99");
		assertThat(edition.getBookType()).isEqualTo("PAPERBACK");
		assertThat(edition.getPageNumber()).isEqualTo(896);
		assertThat(edition.getDescription()).isEqualTo("A desert planet.");
		assertThat(edition.getCoverImage()).isEqualTo("https://example.com/dune.jpg");
		assertThat(edition.getPublisher()).isEqualTo("\"Chilton Books\"");
		assertThat(edition.getPublishDate()).isEqualTo(publishDate);
		assertThat(edition.getRating()).isEqualByComparingTo("4.85");
		assertThat(edition.getRatingNumber()).isEqualTo(1200);
		assertThat(edition.getAuthors()).containsExactly(author);

		edition.setTags(Set.of(BookTag.SCIENCE_FICTION, BookTag.FICTION));
		assertThat(edition.getTags()).containsExactlyInAnyOrder(BookTag.SCIENCE_FICTION, BookTag.FICTION);

		edition.setTitle("Dune Deluxe Edition");
		assertThat(edition.getTitle()).isEqualTo("Dune Deluxe Edition");

		Instant created = Instant.now();
		ReflectionTestUtils.setField(edition, "createdAt", created);
		assertThat(edition.getCreatedAt()).isEqualTo(created);

		BookEdition empty = new BookEdition();
		assertThat(empty.getTitle()).isNull();
	}

	@Test
	void testBookCopyEntityGettersAndSetters() {
		BookEdition edition = new BookEdition("Dune");
		User uploader = new User("admin@test.com", "h", "s", "admin");
		BookCopy copy = new BookCopy(edition, uploader, true, new BigDecimal("25.00"), new BigDecimal("5.00"));
		ReflectionTestUtils.setField(copy, "id", 200L);

		assertThat(copy.getId()).isEqualTo(200L);
		assertThat(copy.getEdition()).isSameAs(edition);
		assertThat(copy.getUploadedBy()).isSameAs(uploader);
		assertThat(copy.isNew()).isTrue();
		assertThat(copy.getBuyPrice()).isEqualByComparingTo("25.00");
		assertThat(copy.getRentPrice()).isEqualByComparingTo("5.00");
		assertThat(copy.getStatus()).isEqualTo(BookCopy.Status.AVAILABLE);

		copy.setStatus(BookCopy.Status.REMOVED);
		assertThat(copy.getStatus()).isEqualTo(BookCopy.Status.REMOVED);

		copy.setNew(false);
		assertThat(copy.isNew()).isFalse();

		copy.setBuyPrice(new BigDecimal("19.99"));
		assertThat(copy.getBuyPrice()).isEqualByComparingTo("19.99");

		copy.setRentPrice(new BigDecimal("3.99"));
		assertThat(copy.getRentPrice()).isEqualByComparingTo("3.99");

		BookEdition newEdition = new BookEdition("Dune Part 2");
		copy.setEdition(newEdition);
		assertThat(copy.getEdition()).isSameAs(newEdition);

		User newUploader = new User("other@test.com", "h", "s", "other");
		copy.setUploadedBy(newUploader);
		assertThat(copy.getUploadedBy()).isSameAs(newUploader);

		Instant created = Instant.now();
		ReflectionTestUtils.setField(copy, "createdAt", created);
		assertThat(copy.getCreatedAt()).isEqualTo(created);

		BookCopy empty = new BookCopy();
		assertThat(empty.getStatus()).isEqualTo(BookCopy.Status.AVAILABLE);
	}

	@Test
	void testCommentEntityGettersAndSetters() {
		BookEdition edition = new BookEdition("Design Patterns");
		User user = new User("reviewer@test.com", "h", "s", "reviewer");
		Comment comment = new Comment(edition, user, 5, "Classic book.");
		ReflectionTestUtils.setField(comment, "id", 300L);

		assertThat(comment.getId()).isEqualTo(300L);
		assertThat(comment.getEdition()).isSameAs(edition);
		assertThat(comment.getUser()).isSameAs(user);
		assertThat(comment.getRating()).isEqualTo(5);
		assertThat(comment.getCommentText()).isEqualTo("Classic book.");

		comment.setRating(4);
		assertThat(comment.getRating()).isEqualTo(4);

		comment.setCommentText("Still great.");
		assertThat(comment.getCommentText()).isEqualTo("Still great.");

		Instant created = Instant.now();
		ReflectionTestUtils.setField(comment, "createdAt", created);
		assertThat(comment.getCreatedAt()).isEqualTo(created);

		Comment empty = new Comment();
		assertThat(empty.getId()).isNull();
		assertThat(empty.getRating()).isNull();
	}

	@Test
	void testBookEditionRatingSetters() {
		BookEdition edition = new BookEdition("Clean Architecture");
		edition.setRating(new BigDecimal("4.5"));
		edition.setRatingNumber(10);

		assertThat(edition.getRating()).isEqualByComparingTo("4.5");
		assertThat(edition.getRatingNumber()).isEqualTo(10);
	}

	@Test
	void testUserTotpEntityMethods() {
		User user = new User("alice@example.com", "hash123", "salt123", "alice");
		UserTotp totp = new UserTotp(user, "SECRET123", "hashRecovery", "saltRecovery");
		ReflectionTestUtils.setField(totp, "id", 42L);
		Instant created = Instant.now();
		ReflectionTestUtils.setField(totp, "createdAt", created);

		assertThat(totp.getId()).isEqualTo(42L);
		assertThat(totp.getUser()).isSameAs(user);
		assertThat(totp.getSecret()).isEqualTo("SECRET123");
		assertThat(totp.getRecoveryKeyHash()).isEqualTo("hashRecovery");
		assertThat(totp.getRecoveryKeySalt()).isEqualTo("saltRecovery");
		assertThat(totp.getLastVerifiedStep()).isEqualTo(0L);
		assertThat(totp.isEnabled()).isFalse();
		assertThat(totp.getCreatedAt()).isEqualTo(created);
		assertThat(totp.getUpdatedAt()).isNotNull();

		totp.enable(12345L);
		assertThat(totp.isEnabled()).isTrue();
		assertThat(totp.getLastVerifiedStep()).isEqualTo(12345L);

		totp.disable();
		assertThat(totp.isEnabled()).isFalse();

		totp.updateSetup("NEWSECRET", "newHash", "newSalt");
		assertThat(totp.getSecret()).isEqualTo("NEWSECRET");
		assertThat(totp.getRecoveryKeyHash()).isEqualTo("newHash");
		assertThat(totp.getRecoveryKeySalt()).isEqualTo("newSalt");
		assertThat(totp.getLastVerifiedStep()).isEqualTo(0L);
		assertThat(totp.isEnabled()).isFalse();

		UserTotp empty = new UserTotp();
		assertThat(empty.isEnabled()).isFalse();
	}

	@Test
	void testBookTagEnumAndLookup() {
		assertThat(BookTag.fromString("SCIENCE_FICTION")).contains(BookTag.SCIENCE_FICTION);
		assertThat(BookTag.fromString("science fiction")).contains(BookTag.SCIENCE_FICTION);
		assertThat(BookTag.fromString("Sci-Fi")).contains(BookTag.SCIENCE_FICTION);
		assertThat(BookTag.fromString("scifi")).contains(BookTag.SCIENCE_FICTION);
		assertThat(BookTag.fromString("Non-Fiction")).contains(BookTag.NON_FICTION);
		assertThat(BookTag.fromString("ya")).contains(BookTag.YOUNG_ADULT);
		assertThat(BookTag.fromString("invalid_tag_xyz")).isEmpty();
		assertThat(BookTag.fromString(null)).isEmpty();
		assertThat(BookTag.fromString("   ")).isEmpty();
		assertThat(BookTag.FICTION.getDisplayName()).isEqualTo("Fiction");
	}
}
