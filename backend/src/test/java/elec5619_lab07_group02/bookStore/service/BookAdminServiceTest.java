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
import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.model.Author;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.repository.AuthorRepository;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

@ExtendWith(MockitoExtension.class)
class BookAdminServiceTest {

	@Mock
	private BookEditionRepository editions;

	@Mock
	private AuthorRepository authors;

	@Mock
	private elec5619_lab07_group02.bookStore.provider.BookProviderClient provider;

	private BookAdminService service;

	@BeforeEach
	void setUp() {
		service = new BookAdminService(editions, authors, provider);
	}

	private static BookRequest request(String title, String isbn13, String... authorNames) {
		return new BookRequest(title, List.of(authorNames), isbn13, "", new BigDecimal("19.99"),
				"PAPERBACK", 320, "A book.", "");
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
	void refusesAnIsbnAlreadyInTheCatalogue() {
		when(editions.existsByIsbn13("9780593135204")).thenReturn(true);

		assertThatThrownBy(() -> service.add(request("James", "9780593135204", "Everett")))
				.isInstanceOf(BookAdminException.class)
				.extracting(e -> ((BookAdminException) e).getStatus())
				.isEqualTo(HttpStatus.CONFLICT);

		verify(editions, never()).saveAndFlush(any());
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
}
