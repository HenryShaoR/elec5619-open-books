package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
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
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

	@Mock
	private BookEditionRepository editions;

	private BookService bookService;

	@BeforeEach
	void setUp() {
		bookService = new BookService(editions);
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
}
