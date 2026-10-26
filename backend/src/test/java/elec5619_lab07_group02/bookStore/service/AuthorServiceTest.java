package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.model.Author;
import elec5619_lab07_group02.bookStore.repository.AuthorRepository;

class AuthorServiceTest {

	private AuthorRepository authorRepository;
	private AuthorService authorService;

	@BeforeEach
	void setUp() {
		authorRepository = mock(AuthorRepository.class);
		authorService = new AuthorService(authorRepository);
	}

	@Test
	void resolveAuthorsReturnsEmptyWhenNullOrEmptyList() {
		Set<Author> fromNull = authorService.resolveAuthors(null);
		assertThat(fromNull).isEmpty();
		fromNull.add(new Author("Test"));
		fromNull.clear();

		Set<Author> fromEmpty = authorService.resolveAuthors(List.of());
		assertThat(fromEmpty).isEmpty();
		fromEmpty.add(new Author("Test"));
		fromEmpty.clear();

		verify(authorRepository, never()).findByNameIgnoringCase(any());
	}

	@Test
	void resolveAuthorsReusesExistingAuthorIgnoringCase() {
		Author existing = new Author("Frank Herbert");
		when(authorRepository.findByNameIgnoringCase("Frank Herbert")).thenReturn(Optional.of(existing));

		Set<Author> resolved = authorService.resolveAuthors(List.of("  Frank Herbert  "));

		assertThat(resolved).containsExactly(existing);
		verify(authorRepository, never()).save(any());
	}

	@Test
	void resolveAuthorsCreatesNewAuthorWhenNotExisting() {
		when(authorRepository.findByNameIgnoringCase("Isaac Asimov")).thenReturn(Optional.empty());
		when(authorRepository.save(any(Author.class))).thenAnswer(inv -> inv.getArgument(0));

		Set<Author> resolved = authorService.resolveAuthors(List.of("Isaac Asimov"));

		assertThat(resolved).hasSize(1);
		assertThat(resolved.iterator().next().getName()).isEqualTo("Isaac Asimov");
		verify(authorRepository).save(any(Author.class));
	}

	@Test
	void resolveAuthorsFiltersOutNullAndBlankStrings() {
		Author existing = new Author("Arthur C. Clarke");
		when(authorRepository.findByNameIgnoringCase("Arthur C. Clarke")).thenReturn(Optional.of(existing));

		java.util.List<String> names = new java.util.ArrayList<>();
		names.add(null);
		names.add("");
		names.add("   ");
		names.add("Arthur C. Clarke");

		Set<Author> resolved = authorService.resolveAuthors(names);

		assertThat(resolved).containsExactly(existing);
	}
}
