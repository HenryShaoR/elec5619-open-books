package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.repository.BookCopyRepository;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

	@Mock
	private BookEditionRepository editions;

	@Mock
	private BookCopyRepository copies;

	private BookService bookService;

	@BeforeEach
	void setUp() {
		bookService = new BookService(editions, copies);
	}

	@Test
	void listAllSortsByCreatedAtDescending() {
		BookEdition book1 = new BookEdition("Book One");
		BookEdition book2 = new BookEdition("Book Two");
		Sort expectedSort = Sort.by(Sort.Direction.DESC, "createdAt");
		when(editions.findAvailable(expectedSort)).thenReturn(List.of(book1, book2));

		List<BookEdition> result = bookService.listAll(null);

		assertThat(result).containsExactly(book1, book2);
		verify(editions).findAvailable(expectedSort);
	}

	@Test
	void findByIdReturnsBookWhenPresent() {
		BookEdition book = new BookEdition("Refactoring");
		when(editions.findById(10L)).thenReturn(Optional.of(book));

		Optional<BookEdition> result = bookService.findById(10L);

		assertThat(result).contains(book);
		verify(editions).findById(10L);
	}

	@Test
	void findByIdReturnsEmptyWhenAbsent() {
		when(editions.findById(999L)).thenReturn(Optional.empty());

		Optional<BookEdition> result = bookService.findById(999L);

		assertThat(result).isEmpty();
		verify(editions).findById(999L);
	}

	@Test
	void listPaginatedOrderedOnlyReturnsEmptyWhenUserIdNull() {
		org.springframework.data.domain.Page<BookEdition> page =
				bookService.listPaginated(null, null, "newest", true, null, 0, 10);

		assertThat(page).isEmpty();
	}

	@Test
	void listPaginatedOrderedOnlyCallsFindBookshelfPaginated() {
		BookEdition book = new BookEdition("Purchased Book");
		when(editions.findBookshelfPaginated(eq(42L), any(), eq("all"), any()))
				.thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(book)));

		org.springframework.data.domain.Page<BookEdition> page =
				bookService.listPaginated(null, null, "newest", true, 42L, 0, 10);

		assertThat(page.getContent()).containsExactly(book);
		verify(editions).findBookshelfPaginated(eq(42L), any(), eq("all"), any());
	}

	@Test
	void listPaginatedPassesAudiobookFormatToFindAvailablePaginated() {
		BookEdition book = new BookEdition("Audiobook Title");
		book.setBookType("AUDIOBOOK");
		when(editions.findAvailablePaginated(any(), eq("audiobook"), any()))
				.thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(book)));

		org.springframework.data.domain.Page<BookEdition> page =
				bookService.listPaginated(null, "audiobook", "newest", 0, 10);

		assertThat(page.getContent()).containsExactly(book);
		verify(editions).findAvailablePaginated(any(), eq("audiobook"), any());
	}

	@Test
	void listPaginatedOrderedOnlyPassesAudiobookFormat() {
		BookEdition book = new BookEdition("Owned Audiobook");
		book.setBookType("AUDIOBOOK");
		when(editions.findBookshelfPaginated(eq(42L), any(), eq("audiobook"), any()))
				.thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(book)));

		org.springframework.data.domain.Page<BookEdition> page =
				bookService.listPaginated(null, "audiobook", "newest", true, 42L, 0, 10);

		assertThat(page.getContent()).containsExactly(book);
		verify(editions).findBookshelfPaginated(eq(42L), any(), eq("audiobook"), any());
	}
}
