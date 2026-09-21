package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import elec5619_lab07_group02.bookStore.dto.request.BookRequest;
import elec5619_lab07_group02.bookStore.dto.request.CopyRequest;
import elec5619_lab07_group02.bookStore.dto.response.AdminCopyResponse;
import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.model.Author;
import elec5619_lab07_group02.bookStore.model.BookCopy;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.AuthorRepository;
import elec5619_lab07_group02.bookStore.repository.BookCopyRepository;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BookAdminServiceTest {

	@Mock
	private BookEditionRepository editions;

	@Mock
	private BookCopyRepository copies;

	@Mock
	private AuthorRepository authors;

	@Mock
	private elec5619_lab07_group02.bookStore.provider.BookProviderClient provider;

	@Mock
	private S3StorageService s3StorageService;

	@Mock
	private UserRepository users;

	private BookAdminService service;

	@BeforeEach
	void setUp() {
		service = new BookAdminService(editions, copies, authors, provider, s3StorageService, users);
	}

	private static BookRequest request(String title, String isbn13, String... authorNames) {
		return new BookRequest(title, List.of(authorNames), isbn13, "", new BigDecimal("19.99"),
				"PAPERBACK", 320, "A book.", "", "", "", java.util.List.of());
	}

	private void savesWhateverItIsGiven() {
		when(editions.saveAndFlush(any(BookEdition.class))).thenAnswer(c -> c.getArgument(0));
	}

	@Test
	void addsABookWithItsAuthor() {
		when(editions.existsByIsbn13("9780593135204")).thenReturn(false);
		when(authors.findByNameIgnoringCase("Percival Everett")).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));
		savesWhateverItIsGiven();

		BookEdition saved = service.add(request("James", "9780593135204", "Percival Everett"));

		assertThat(saved.getTitle()).isEqualTo("James");
		assertThat(saved.getAuthors()).extracting(Author::getName).containsExactly("Percival Everett");
	}

	@Test
	void reusesAnAuthorAlreadyOnFile() {
		Author existing = new Author("Percival Everett");
		when(editions.existsByIsbn13("9780593135204")).thenReturn(false);
		when(authors.findByNameIgnoringCase("Percival Everett")).thenReturn(Optional.of(existing));
		savesWhateverItIsGiven();

		BookEdition saved = service.add(request("Erasure", "9780593135204", "Percival Everett"));

		assertThat(saved.getAuthors()).containsExactly(existing);
		// Typing the name again must not slowly fill the table with duplicates.
		verify(authors, never()).save(any());
	}

	@Test
	void acceptsABookWithSeveralAuthors() {
		when(editions.existsByIsbn13("9780262033848")).thenReturn(false);
		when(authors.findByNameIgnoringCase(any())).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));
		savesWhateverItIsGiven();

		BookEdition saved = service.add(
				request("Algorithms", "9780262033848", "Cormen", "Leiserson", "Rivest"));

		assertThat(saved.getAuthors()).extracting(Author::getName)
				.containsExactly("Cormen", "Leiserson", "Rivest");
	}

	@Test
	void acceptsABookWithNoIsbn() {
		// Self-published, or old enough to predate ISBNs — still listable,
		// which is why edition_id and not the ISBN is the key.
		when(authors.findByNameIgnoringCase(any())).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));
		savesWhateverItIsGiven();

		BookEdition saved = service.add(request("A Zine", "", "Someone"));

		assertThat(saved.getIsbn13()).isNull();
		verify(editions, never()).existsByIsbn13(any());
	}

	@Test
	void reusesAnIsbnAlreadyInTheCatalogue() {
		BookEdition existing = new BookEdition("Existing");
		when(editions.existsByIsbn13("9780593135204")).thenReturn(true);
		when(editions.findByIsbn13("9780593135204")).thenReturn(Optional.of(existing));
		when(editions.saveAndFlush(any(BookEdition.class))).thenAnswer(c -> c.getArgument(0));

		BookEdition result = service.add(request("James", "9780593135204", "Everett"));

		assertThat(result).isSameAs(existing);
		verify(editions).saveAndFlush(existing);
	}

	@Test
	void translatesAConcurrentDuplicateFromTheUniqueIndex() {
		when(editions.existsByIsbn13("9780593135204")).thenReturn(false);
		when(authors.findByNameIgnoringCase(any())).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));
		when(editions.saveAndFlush(any(BookEdition.class)))
				.thenThrow(new DataIntegrityViolationException("book_edition_isbn13_key"));

		assertThatThrownBy(() -> service.add(request("James", "9780593135204", "Everett")))
				.isInstanceOf(BookAdminException.class)
				.hasMessageContaining("already in the catalogue");
	}

	@Test
	void removesABook() {
		BookEdition edition = new BookEdition("James");
		when(editions.findById(5L)).thenReturn(Optional.of(edition));

		service.remove(5L);

		verify(editions).delete(edition);
	}

	@Test
	void reportsNotFoundWhenRemovingABookThatIsNotThere() {
		when(editions.findById(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.remove(99L))
				.isInstanceOf(BookAdminException.class)
				.extracting(e -> ((BookAdminException) e).getStatus())
				.isEqualTo(HttpStatus.NOT_FOUND);
	}

	@Test
	void refusesToRemoveABookPeopleStillHaveCopiesOf() {
		BookEdition edition = new BookEdition("James");
		when(editions.findById(5L)).thenReturn(Optional.of(edition));
		doThrow(new DataIntegrityViolationException("book_copies_edition_id_fkey"))
				.when(editions).flush();

		assertThatThrownBy(() -> service.remove(5L))
				.isInstanceOf(BookAdminException.class)
				.hasMessageContaining("copies of this book listed");
	}

	@Test
	void searchCandidatesReturnsLocalCandidateWhenIsbnExistsInDatabase() {
		BookEdition edition = new BookEdition("Dune");
		edition.setIsbn13("9780441172719");
		when(editions.findByIsbnAny("9780441172719")).thenReturn(Optional.of(edition));

		List<elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto> results =
				service.searchCandidates("9780441172719", 10);

		assertThat(results).hasSize(1);
		assertThat(results.get(0).title()).isEqualTo("Dune");
		assertThat(results.get(0).provider()).isEqualTo("Local Database");
		verify(provider, never()).findByIsbn(any());
		verify(provider, never()).search(any(), org.mockito.ArgumentMatchers.anyInt());
	}

	@Test
	void searchCandidatesFallsBackToProviderWhenIsbnNotInDatabase() {
		when(editions.findByIsbnAny("9780441172719")).thenReturn(Optional.empty());
		elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto book =
				new elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto(
						"Dune", List.of("Frank Herbert"), "9780441172719", null,
						null, null, null, null, null, "OpenLibrary");
		when(provider.findByIsbn("9780441172719")).thenReturn(Optional.of(book));

		List<elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto> results =
				service.searchCandidates("9780441172719", 10);

		assertThat(results).containsExactly(book);
		verify(provider).findByIsbn("9780441172719");
	}

	@Test
	void searchCandidatesQueriesProviderDirectlyForTitleQuery() {
		elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto book =
				new elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto(
						"Dune", List.of("Frank Herbert"), "9780441172719", null,
						null, null, null, null, null, "OpenLibrary");
		when(provider.search("Dune", 10)).thenReturn(List.of(book));

		List<elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto> results =
				service.searchCandidates("Dune", 10);

		assertThat(results).containsExactly(book);
		verify(editions, never()).findByIsbnAny(any());
	}

	@Test
	void addUploadsCoverToS3WhenProvided() {
		when(s3StorageService.isConfigured()).thenReturn(true);
		when(editions.existsByIsbn13("9780593135204")).thenReturn(false);
		when(authors.findByNameIgnoringCase(any())).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));
		savesWhateverItIsGiven();

		when(s3StorageService.uploadImageFromUrl("https://covers.openlibrary.org/b/id/123-L.jpg", "9780593135204"))
				.thenReturn("/api/books/covers/9780593135204.jpg");

		BookRequest req = new BookRequest("James", List.of("Everett"), "9780593135204", "",
				new BigDecimal("19.99"), "HARDCOVER", 320, "Retelling", "https://covers.openlibrary.org/b/id/123-L.jpg", "", "", java.util.List.of());

		BookEdition saved = service.add(req);

		assertThat(saved.getCoverImage()).isEqualTo("/api/books/covers/9780593135204.jpg");
		verify(s3StorageService).uploadImageFromUrl("https://covers.openlibrary.org/b/id/123-L.jpg", "9780593135204");
	}

	@Test
	void syncExistingBookCoversSkipsWhenS3NotConfigured() {
		when(s3StorageService.isConfigured()).thenReturn(false);

		service.syncExistingBookCovers();

		verify(editions, never()).findAll();
	}

	@Test
	void syncExistingBookCoversSkipsWhenCoverAlreadyValidInS3() {
		when(s3StorageService.isConfigured()).thenReturn(true);
		BookEdition edition = new BookEdition("Existing Book");
		edition.setIsbn13("9780593135204");
		edition.setCoverImage("/api/books/covers/9780593135204.jpg");
		when(editions.findAll()).thenReturn(List.of(edition));
		when(s3StorageService.hasValidCover("covers/9780593135204.jpg")).thenReturn(true);

		service.syncExistingBookCovers();

		verify(provider, never()).findByIsbn(any());
		verify(editions, never()).save(any());
	}

	@Test
	void syncExistingBookCoversDownloadsAndSavesCoverWhenMissing() {
		when(s3StorageService.isConfigured()).thenReturn(true);
		BookEdition edition = new BookEdition("Existing Book");
		edition.setIsbn13("9780593135204");
		edition.setCoverImage(null);
		when(editions.findAll()).thenReturn(List.of(edition));
		when(s3StorageService.hasValidCover("covers/9780593135204.jpg")).thenReturn(false);

		elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto candidate =
				new elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto(
						"Existing Book", List.of("Author"), "9780593135204", null,
						null, null, "https://openlibrary.org/cover.jpg", null, null, "OpenLibrary");
		when(provider.findByIsbn("9780593135204")).thenReturn(Optional.of(candidate));
		when(s3StorageService.uploadImageFromUrl("https://openlibrary.org/cover.jpg", "9780593135204"))
				.thenReturn("/api/books/covers/9780593135204.jpg");

		service.syncExistingBookCovers();

		verify(s3StorageService).uploadImageFromUrl("https://openlibrary.org/cover.jpg", "9780593135204");
		verify(editions).save(edition);
		assertThat(edition.getCoverImage()).isEqualTo("/api/books/covers/9780593135204.jpg");
	}

	@Test
	void listCopiesReturnsMappedAdminCopies() {
		BookEdition edition = new BookEdition("Dune");
		ReflectionTestUtils.setField(edition, "id", 10L);
		edition.setIsbn13("9780441172719");
		User admin = new User("admin@bookstore.com", "hash", "salt", "admin");
		ReflectionTestUtils.setField(admin, "role", User.Role.ADMIN);
		BookCopy copy = new BookCopy(edition, admin, true, new BigDecimal("25.00"), new BigDecimal("5.00"));
		ReflectionTestUtils.setField(copy, "id", 100L);

		when(copies.findAll(Sort.by(Sort.Direction.DESC, "createdAt"))).thenReturn(List.of(copy));

		List<AdminCopyResponse> result = service.listCopies();

		assertThat(result).hasSize(1);
		AdminCopyResponse resp = result.get(0);
		assertThat(resp.id()).isEqualTo(100L);
		assertThat(resp.editionId()).isEqualTo(10L);
		assertThat(resp.title()).isEqualTo("Dune");
		assertThat(resp.isbn13()).isEqualTo("9780441172719");
		assertThat(resp.isNew()).isTrue();
		assertThat(resp.buyPrice()).isEqualByComparingTo("25.00");
		assertThat(resp.rentPrice()).isEqualByComparingTo("5.00");
		assertThat(resp.uploadedByEmail()).isEqualTo("admin@bookstore.com");
	}

	@Test
	void removeCopyDeletesExistingCopy() {
		BookEdition edition = new BookEdition("Dune");
		User admin = new User("admin@bookstore.com", "hash", "salt", "admin");
		BookCopy copy = new BookCopy(edition, admin, true, new BigDecimal("25.00"), null);
		when(copies.findById(100L)).thenReturn(Optional.of(copy));

		service.removeCopy(100L);

		verify(copies).delete(copy);
	}

	@Test
	void removeCopyThrowsNotFoundWhenCopyDoesNotExist() {
		when(copies.findById(999L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.removeCopy(999L))
				.isInstanceOf(BookAdminException.class)
				.extracting(e -> ((BookAdminException) e).getStatus())
				.isEqualTo(HttpStatus.NOT_FOUND);
	}

	@Test
	void addWithCopiesCreatesBookCopiesWithAdminAsUploader() {
		savesWhateverItIsGiven();
		when(editions.existsByIsbn13("9780593135204")).thenReturn(false);
		when(authors.findByNameIgnoringCase(any())).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));

		User admin = new User("admin@test.com", "hash", "salt", "AdminUser");
		ReflectionTestUtils.setField(admin, "role", User.Role.ADMIN);
		User normal = new User("user@test.com", "hash", "salt", "NormalUser");
		when(users.findAll()).thenReturn(List.of(normal, admin));

		CopyRequest copyReq = new CopyRequest(true, new BigDecimal("20.00"), new BigDecimal("5.00"), 3);
		BookRequest req = new BookRequest("James", List.of("Everett"), "9780593135204", "",
				new BigDecimal("19.99"), "HARDCOVER", 320, "Retelling", "", "", "", List.of(copyReq));

		BookEdition saved = service.add(req);

		assertThat(saved.getCopies()).hasSize(3);
		for (BookCopy c : saved.getCopies()) {
			assertThat(c.getEdition()).isSameAs(saved);
			assertThat(c.getUploadedBy()).isSameAs(admin);
			assertThat(c.isNew()).isTrue();
			assertThat(c.getBuyPrice()).isEqualByComparingTo("20.00");
			assertThat(c.getRentPrice()).isEqualByComparingTo("5.00");
		}
	}

	@Test
	void addWithCopiesThrowsWhenNoAdminUserExists() {
		when(editions.existsByIsbn13("9780593135204")).thenReturn(false);
		when(authors.findByNameIgnoringCase(any())).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));
		when(users.findAll()).thenReturn(List.of());

		CopyRequest copyReq = new CopyRequest(true, new BigDecimal("20.00"), new BigDecimal("5.00"), 1);
		BookRequest req = new BookRequest("James", List.of("Everett"), "9780593135204", "",
				new BigDecimal("19.99"), "HARDCOVER", 320, "Retelling", "", "", "", List.of(copyReq));

		assertThatThrownBy(() -> service.add(req))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("No ADMIN user found");
	}
}

