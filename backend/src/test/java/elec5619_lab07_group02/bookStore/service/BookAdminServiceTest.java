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

	@Mock
	private BookFormatService formats;

	@Mock
	private elec5619_lab07_group02.bookStore.ai.BookAiEnrichmentService aiEnrichmentService;

	@Mock
	private BookCoverStorageService coverStorageService;

	private AuthorService authorService;
	private BookCopyService bookCopyService;
	private BookAdminService service;

	@BeforeEach
	void setUp() {
		authorService = new AuthorService(authors);
		bookCopyService = new BookCopyService(copies);
		service = new BookAdminService(editions, bookCopyService, authorService, provider, s3StorageService, users, formats, aiEnrichmentService, coverStorageService);
	}

	private static BookRequest request(String title, String isbn13, String... authorNames) {
		return new BookRequest(title, List.of(authorNames), isbn13, new BigDecimal("19.99"),
				"PAPERBACK", 320, "A book.", "", "", "", java.util.List.of());
	}

	private void savesWhateverItIsGiven() {
		when(editions.saveAndFlush(any(BookEdition.class))).thenAnswer(c -> {
			BookEdition ed = c.getArgument(0);
			if (ed.getId() == null) {
				ReflectionTestUtils.setField(ed, "id", 1L);
			}
			return ed;
		});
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
	void updatesBookMetadata() {
		BookEdition edition = new BookEdition("Original Title");
		edition.setIsbn13("9780593135204");
		when(editions.findById(1L)).thenReturn(Optional.of(edition));
		when(authors.findByNameIgnoringCase("Percival Everett")).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));
		when(editions.saveAndFlush(any(BookEdition.class))).thenAnswer(c -> c.getArgument(0));

		BookRequest req = new BookRequest("Updated Title", List.of("Percival Everett"), "9780593135204",
				new BigDecimal("29.99"), "PAPERBACK", 400, "Updated description", "https://img.jpg", "2024", "Doubleday", List.of());
		BookEdition updated = service.update(1L, req);

		assertThat(updated.getTitle()).isEqualTo("Updated Title");
		assertThat(updated.getPrice()).isEqualTo(new BigDecimal("29.99"));
		assertThat(updated.getPageNumber()).isEqualTo(400);
		assertThat(updated.getDescription()).isEqualTo("Updated description");
		assertThat(updated.getPublishDate()).isEqualTo(java.time.Instant.parse("2024-01-01T00:00:00Z"));
		assertThat(updated.getPublisher()).isEqualTo("\"Doubleday\"");
		verify(editions).saveAndFlush(edition);
	}

	@Test
	void updatesBookClearsPublisherPublishDateAndAuthors() {
		BookEdition edition = new BookEdition("Original Title");
		edition.setIsbn13("9780593135204");
		edition.setPublishDate(java.time.Instant.parse("2020-01-01T00:00:00Z"));
		edition.setPublisher("\"Original Publisher\"");
		edition.setAuthors(new java.util.LinkedHashSet<>(List.of(new Author("Original Author"))));

		when(editions.findById(1L)).thenReturn(Optional.of(edition));
		when(editions.saveAndFlush(any(BookEdition.class))).thenAnswer(c -> c.getArgument(0));

		BookRequest req = new BookRequest("Updated Title", List.of(), "9780593135204",
				new BigDecimal("29.99"), "PAPERBACK", 400, "Updated description", "", "", "", List.of());
		BookEdition updated = service.update(1L, req);

		assertThat(updated.getAuthors()).isEmpty();
		assertThat(updated.getPublisher()).isNull();
		assertThat(updated.getPublishDate()).isNull();
		verify(editions).saveAndFlush(edition);
	}

	@Test
	void updateThrowsWhenIsbnConflictsWithAnotherEdition() {
		BookEdition edition = new BookEdition("Original Title");
		when(editions.findById(1L)).thenReturn(Optional.of(edition));
		when(editions.existsByIsbn13AndIdNot("9780593135204", 1L)).thenReturn(true);

		BookRequest req = new BookRequest("Updated Title", List.of("Author"), "9780593135204",
				new BigDecimal("29.99"), "PAPERBACK", 400, "", "", "", "", List.of());

		assertThatThrownBy(() -> service.update(1L, req))
				.isInstanceOf(BookAdminException.class)
				.hasMessageContaining("already in the catalogue");
	}

	@Test
	void updateThrowsWhenAdminAttemptsToModifyIsbn() {
		BookEdition edition = new BookEdition("Original Title");
		edition.setIsbn13("9780593135204");
		when(editions.findById(1L)).thenReturn(Optional.of(edition));

		BookRequest req = new BookRequest("Updated Title", List.of("Author"), "9780441172719",
				new BigDecimal("29.99"), "PAPERBACK", 400, "", "", "", "", List.of());

		assertThatThrownBy(() -> service.update(1L, req))
				.isInstanceOf(BookAdminException.class)
				.hasMessageContaining("ISBN cannot be modified");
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
						"Dune", List.of("Frank Herbert"), "9780441172719",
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
						"Dune", List.of("Frank Herbert"), "9780441172719",
						null, null, null, null, null, "OpenLibrary");
		when(provider.search("Dune", 10)).thenReturn(List.of(book));

		List<elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto> results =
				service.searchCandidates("Dune", 10);

		assertThat(results).containsExactly(book);
		verify(editions, never()).findByIsbnAny(any());
	}

	@Test
	void addTriggersBackgroundCoverStorageWhenProvided() {
		when(s3StorageService.isConfigured()).thenReturn(true);
		when(editions.existsByIsbn13("9780593135204")).thenReturn(false);
		when(authors.findByNameIgnoringCase(any())).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));
		savesWhateverItIsGiven();

		BookRequest req = new BookRequest("James", List.of("Everett"), "9780593135204",
				new BigDecimal("19.99"), "HARDCOVER", 320, "Retelling", "https://covers.openlibrary.org/b/id/123-L.jpg", "", "", java.util.List.of());

		BookEdition saved = service.add(req);

		assertThat(saved.getCoverImage()).isEqualTo("https://covers.openlibrary.org/b/id/123-L.jpg");
		verify(coverStorageService).storeExternalCoverAsync(org.mockito.ArgumentMatchers.eq(1L),
				org.mockito.ArgumentMatchers.eq("https://covers.openlibrary.org/b/id/123-L.jpg"),
				org.mockito.ArgumentMatchers.eq("9780593135204"));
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

		when(copies.findAllWithDetails(any(Sort.class))).thenReturn(List.of(copy));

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
		when(users.findFirstByRole(User.Role.ADMIN)).thenReturn(Optional.of(admin));

		CopyRequest copyReq = new CopyRequest(true, new BigDecimal("20.00"), new BigDecimal("5.00"), 3);
		BookRequest req = new BookRequest("James", List.of("Everett"), "9780593135204",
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
	void addWithExplicitAdminUsesProvidedAdmin() {
		savesWhateverItIsGiven();
		when(editions.existsByIsbn13("9780593135204")).thenReturn(false);
		when(authors.findByNameIgnoringCase(any())).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));

		User specificAdmin = new User("specific@test.com", "hash", "salt", "SpecificAdmin");
		ReflectionTestUtils.setField(specificAdmin, "role", User.Role.ADMIN);

		CopyRequest copyReq = new CopyRequest(true, new BigDecimal("20.00"), new BigDecimal("5.00"), 1);
		BookRequest req = new BookRequest("James", List.of("Everett"), "9780593135204",
				new BigDecimal("19.99"), "HARDCOVER", 320, "Retelling", "", "", "", List.of(copyReq));

		BookEdition saved = service.add(req, specificAdmin);

		assertThat(saved.getCopies()).hasSize(1);
		assertThat(saved.getCopies().iterator().next().getUploadedBy()).isSameAs(specificAdmin);
		verify(users, never()).findFirstByRole(any());
	}

	@Test
	void addWithCopiesThrowsWhenNoAdminUserExists() {
		when(editions.existsByIsbn13("9780593135204")).thenReturn(false);
		when(authors.findByNameIgnoringCase(any())).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));
		when(users.findFirstByRole(User.Role.ADMIN)).thenReturn(Optional.empty());

		CopyRequest copyReq = new CopyRequest(true, new BigDecimal("20.00"), new BigDecimal("5.00"), 1);
		BookRequest req = new BookRequest("James", List.of("Everett"), "9780593135204",
				new BigDecimal("19.99"), "HARDCOVER", 320, "Retelling", "", "", "", List.of(copyReq));

		assertThatThrownBy(() -> service.add(req))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("No ADMIN user found");
	}

	@Test
	void searchCandidatesReturnsEmptyOnNullOrBlankQuery() {
		assertThat(service.searchCandidates(null, 10)).isEmpty();
		assertThat(service.searchCandidates("", 10)).isEmpty();
		assertThat(service.searchCandidates("   ", 10)).isEmpty();
	}

	@Test
	void lookupCandidateByIsbnReturnsEmptyForInvalidIsbn() {
		assertThat(service.lookupCandidateByIsbn(null)).isEmpty();
		assertThat(service.lookupCandidateByIsbn("")).isEmpty();
		assertThat(service.lookupCandidateByIsbn("invalid-isbn-123")).isEmpty();
	}

	@Test
	void lookupCandidateByIsbnFindsLocalBookWithAndWithoutPublishDate() {
		BookEdition editionWithDate = new BookEdition("Dune");
		editionWithDate.setIsbn13("9780441172719");
		editionWithDate.setPublishDate(java.time.Instant.parse("1965-08-01T00:00:00Z"));
		editionWithDate.setAuthors(java.util.Set.of(new Author("Frank Herbert")));
		editionWithDate.setPublisher("\"Ace Books\"");

		when(editions.findByIsbnAny("9780441172719")).thenReturn(Optional.of(editionWithDate));

		Optional<elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto> resultWithDate =
				service.lookupCandidateByIsbn("9780441172719");

		assertThat(resultWithDate).isPresent();
		assertThat(resultWithDate.get().title()).isEqualTo("Dune");
		assertThat(resultWithDate.get().publishYear()).isEqualTo("1965");
		assertThat(resultWithDate.get().provider()).isEqualTo("Local Database");

		BookEdition editionWithoutDate = new BookEdition("Dune Messiah");
		editionWithoutDate.setIsbn13("9780441172696");
		editionWithoutDate.setAuthors(java.util.Set.of());
		when(editions.findByIsbnAny("9780441172696")).thenReturn(Optional.of(editionWithoutDate));

		Optional<elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto> resultWithoutDate =
				service.lookupCandidateByIsbn("9780441172696");

		assertThat(resultWithoutDate).isPresent();
		assertThat(resultWithoutDate.get().publishYear()).isNull();
	}

	@Test
	void lookupCandidateByIsbnFallsBackToExternalProviderWhenNotInDatabase() {
		when(editions.findByIsbnAny("9780441172719")).thenReturn(Optional.empty());
		elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto candidate =
				new elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto(
						"Dune", List.of("Frank Herbert"), "9780441172719",
						null, null, null, null, null, "OpenLibrary");
		when(provider.findByIsbn("9780441172719")).thenReturn(Optional.of(candidate));

		Optional<elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto> result =
				service.lookupCandidateByIsbn("978-0-441-17271-9");

		assertThat(result).contains(candidate);
	}

	@Test
	void listReturnsAllEditionsOrdered() {
		BookEdition edition = new BookEdition("Test Book");
		when(editions.findAllWithAuthors(any(Sort.class))).thenReturn(List.of(edition));

		List<BookEdition> result = service.list();

		assertThat(result).containsExactly(edition);
		verify(editions).findAllWithAuthors(any(Sort.class));
	}

	@Test
	void addWithInvalidPublishYearAndEscapedPublisher() {
		savesWhateverItIsGiven();
		when(authors.findByNameIgnoringCase(any())).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));

		BookRequest req = new BookRequest(
				"Custom Book",
				List.of("Author One"),
				"", // no ISBN
				new BigDecimal("15.00"),
				"PAPERBACK",
				200,
				"A test book",
				"",
				"NOT_A_VALID_YEAR", // invalid year
				"O'Reilly \"Publishing\" \\ Co", // publisher with quotes and backslashes
				List.of()
		);

		BookEdition saved = service.add(req);

		assertThat(saved.getPublishDate()).isNull();
		assertThat(saved.getPublisher()).isEqualTo("\"O'Reilly \\\"Publishing\\\" \\\\ Co\"");
	}

	@Test
	void addWithValidPublishYearAndS3CoverWithoutIsbn() {
		savesWhateverItIsGiven();
		when(authors.findByNameIgnoringCase(any())).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));
		when(s3StorageService.isConfigured()).thenReturn(true);

		BookRequest req = new BookRequest(
				"Custom Book",
				List.of("Author One"),
				"", // no ISBN
				new BigDecimal("15.00"),
				"PAPERBACK",
				200,
				"A test book",
				"https://example.com/cover.jpg",
				"2022", // valid year
				"Normal Publisher",
				List.of()
		);

		BookEdition saved = service.add(req);

		assertThat(saved.getPublishDate()).isEqualTo(java.time.Instant.parse("2022-01-01T00:00:00Z"));
		assertThat(saved.getCoverImage()).isEqualTo("https://example.com/cover.jpg");
		verify(coverStorageService).storeExternalCoverAsync(org.mockito.ArgumentMatchers.eq(1L),
				org.mockito.ArgumentMatchers.eq("https://example.com/cover.jpg"),
				org.mockito.ArgumentMatchers.isNull());
	}

	@Test
	void addBookWithEmptyAuthorsSucceeds() {
		savesWhateverItIsGiven();

		BookRequest req = new BookRequest(
				"Book Without Author",
				List.of(),
				"9780123456789",
				new BigDecimal("10.00"),
				"PAPERBACK",
				150,
				"A book with no author",
				"",
				"2020",
				"Self Published",
				List.of()
		);

		BookEdition saved = service.add(req);

		assertThat(saved.getTitle()).isEqualTo("Book Without Author");
		assertThat(saved.getAuthors()).isEmpty();
	}

	@Test
	void listCopiesForEditionThrowsWhenBookIsEbook() {
		BookEdition ebook = new BookEdition("Digital World");
		ebook.setBookType("EBOOK");
		when(editions.findById(42L)).thenReturn(Optional.of(ebook));

		assertThatThrownBy(() -> service.listCopiesForEdition(42L, null, org.springframework.data.domain.Pageable.unpaged()))
				.isInstanceOf(BookAdminException.class)
				.hasMessageContaining("eBooks do not have physical copies");
	}

	@Test
	void addCopiesForEditionThrowsWhenBookIsEbook() {
		BookEdition ebook = new BookEdition("Digital World");
		ebook.setBookType("EBOOK");
		when(editions.findById(42L)).thenReturn(Optional.of(ebook));

		List<CopyRequest> copyRequests = List.of(new CopyRequest(true, new BigDecimal("10.00"), null, 1));
		assertThatThrownBy(() -> service.addCopiesForEdition(42L, null, copyRequests))
				.isInstanceOf(BookAdminException.class)
				.hasMessageContaining("eBooks do not have physical copies");
	}

	@Test
	void addWithCopiesThrowsWhenBookIsEbook() {
		when(editions.existsByIsbn13("9780593135204")).thenReturn(false);
		when(authors.findByNameIgnoringCase(any())).thenReturn(Optional.empty());
		when(authors.save(any(Author.class))).thenAnswer(c -> c.getArgument(0));

		CopyRequest copyReq = new CopyRequest(true, new BigDecimal("20.00"), new BigDecimal("5.00"), 1);
		BookRequest req = new BookRequest("James", List.of("Everett"), "9780593135204",
				new BigDecimal("19.99"), "EBOOK", 320, "Retelling", "", "", "", List.of(copyReq));

		assertThatThrownBy(() -> service.add(req))
				.isInstanceOf(BookAdminException.class)
				.hasMessageContaining("eBooks do not have physical copies");
	}

	@Test
	void updateCopiesThrowsWhenBookIsEbook() {
		BookEdition ebook = new BookEdition("Digital World");
		ebook.setBookType("EBOOK");
		when(editions.findById(42L)).thenReturn(Optional.of(ebook));

		elec5619_lab07_group02.bookStore.dto.request.UpdateCopiesRequest updateReq =
				new elec5619_lab07_group02.bookStore.dto.request.UpdateCopiesRequest(List.of(1L), true, null, null, null);
		assertThatThrownBy(() -> service.updateCopies(42L, updateReq))
				.isInstanceOf(BookAdminException.class)
				.hasMessageContaining("eBooks do not have physical copies");
	}

	@Test
	void batchDeleteCopiesThrowsWhenBookIsEbook() {
		BookEdition ebook = new BookEdition("Digital World");
		ebook.setBookType("EBOOK");
		when(editions.findById(42L)).thenReturn(Optional.of(ebook));

		assertThatThrownBy(() -> service.batchDeleteCopies(42L, List.of(1L)))
				.isInstanceOf(BookAdminException.class)
				.hasMessageContaining("eBooks do not have physical copies");
	}

	@Test
	void updateWithNoCopiesSucceeds() {
		BookEdition edition = new BookEdition("Original Title");
		edition.setIsbn13("9780593135204");
		when(editions.findById(1L)).thenReturn(Optional.of(edition));
		when(editions.saveAndFlush(any(BookEdition.class))).thenAnswer(c -> c.getArgument(0));

		BookRequest req = new BookRequest("Updated Title", List.of(), "9780593135204",
				new BigDecimal("29.99"), "PAPERBACK", 400, "Updated description", "", "", "", List.of());
		BookEdition updated = service.update(1L, req);

		assertThat(updated.getTitle()).isEqualTo("Updated Title");
		assertThat(updated.getCopies()).isEmpty();
	}

	@Test
	void updateWithCopiesCreatesCopies() {
		BookEdition edition = new BookEdition("Original Title");
		edition.setIsbn13("9780593135204");
		edition.setBookType("PAPERBACK");
		User admin = new User("admin@bookstore.com", "hash", "salt", "admin");
		ReflectionTestUtils.setField(admin, "role", User.Role.ADMIN);
		when(editions.findById(1L)).thenReturn(Optional.of(edition));
		when(editions.saveAndFlush(any(BookEdition.class))).thenAnswer(c -> c.getArgument(0));

		CopyRequest copyReq = new CopyRequest(true, new BigDecimal("20.00"), new BigDecimal("5.00"), 2);
		BookRequest req = new BookRequest("Updated Title", List.of(), "9780593135204",
				new BigDecimal("29.99"), "PAPERBACK", 400, "Updated description", "", "", "", List.of(copyReq));
		BookEdition updated = service.update(1L, req, admin);

		assertThat(updated.getTitle()).isEqualTo("Updated Title");
		assertThat(updated.getCopies()).hasSize(2);
		for (BookCopy c : updated.getCopies()) {
			assertThat(c.getEdition()).isSameAs(updated);
			assertThat(c.getUploadedBy()).isSameAs(admin);
		}
	}

	@Test
	void updateWithCopiesThrowsWhenBookIsEbook() {
		BookEdition ebook = new BookEdition("Digital World");
		ebook.setBookType("EBOOK");
		when(editions.findById(42L)).thenReturn(Optional.of(ebook));

		CopyRequest copyReq = new CopyRequest(true, new BigDecimal("20.00"), new BigDecimal("5.00"), 1);
		BookRequest req = new BookRequest("Digital World", List.of(), "9780593135204",
				new BigDecimal("19.99"), "EBOOK", 320, "Retelling", "", "", "", List.of(copyReq));

		assertThatThrownBy(() -> service.update(42L, req))
				.isInstanceOf(BookAdminException.class)
				.hasMessageContaining("eBooks do not have physical copies");
	}
}

