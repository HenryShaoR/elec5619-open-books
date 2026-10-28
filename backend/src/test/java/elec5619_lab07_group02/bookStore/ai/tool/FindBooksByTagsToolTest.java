package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.ai.tool.dto.BookToolResult;
import elec5619_lab07_group02.bookStore.ai.tool.dto.FindBooksByTagsInput;
import elec5619_lab07_group02.bookStore.model.Author;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.BookTag;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

class FindBooksByTagsToolTest {

	private BookEditionRepository editions;
	private BookToolCache cache;
	private FindBooksByTagsTool tool;

	@BeforeEach
	void setUp() {
		editions = mock(BookEditionRepository.class);
		cache = mock(BookToolCache.class);
		tool = new FindBooksByTagsTool(editions, cache);
	}

	@Test
	void providesCorrectNameAndSchema() {
		assertThat(tool.getName()).isEqualTo("find_books_by_tags");
		assertThat(tool.getDescription()).contains("Searches the bookstore catalogue");
		assertThat(tool.getParameterSchema()).containsKey("properties");
		assertThat(tool.getInputType()).isEqualTo(FindBooksByTagsInput.class);
	}

	@Test
	void returnsEmptyListWhenInputOrTagsEmpty() {
		assertThat(tool.execute(null)).isEmpty();
		assertThat(tool.execute(new FindBooksByTagsInput(List.of()))).isEmpty();
		assertThat(tool.execute(new FindBooksByTagsInput(List.of("INVALID_NON_EXISTENT_TAG")))).isEmpty();
		verify(editions, never()).findByTagsIn(anyCollection());
	}

	@Test
	@SuppressWarnings("unchecked")
	void findsRanksAndCachesMatchingBooks() {
		BookEdition b1 = new BookEdition("Dune");
		ReflectionTestUtils.setField(b1, "id", 1L);
		b1.setIsbn13("9780441172719");
		b1.setAuthors(Set.of(new Author("Frank Herbert")));
		b1.setTags(Set.of(BookTag.SCIENCE_FICTION, BookTag.FANTASY));
		b1.setRating(BigDecimal.valueOf(4.8));

		BookEdition b2 = new BookEdition("Star Wars");
		ReflectionTestUtils.setField(b2, "id", 2L);
		b2.setIsbn13("9780345260796");
		b2.setAuthors(Set.of(new Author("George Lucas")));
		b2.setTags(Set.of(BookTag.SCIENCE_FICTION)); // only 1 matching tag
		b2.setRating(BigDecimal.valueOf(4.5));

		BookEdition b3 = new BookEdition("Lord of the Rings");
		ReflectionTestUtils.setField(b3, "id", 3L);
		b3.setIsbn13("9780618640157");
		b3.setAuthors(Set.of(new Author("J.R.R. Tolkien")));
		b3.setTags(Set.of(BookTag.FANTASY)); // only 1 matching tag
		b3.setRating(BigDecimal.valueOf(4.9));

		when(editions.findByTagsIn(anyCollection())).thenReturn(List.of(b2, b1, b3));

		FindBooksByTagsInput input = new FindBooksByTagsInput(List.of("SCIENCE_FICTION", "FANTASY"));
		List<BookToolResult> results = tool.execute(input);

		// b1 has 2 matching tags -> must be first
		assertThat(results).hasSize(3);
		assertThat(results.get(0).title()).isEqualTo("Dune");
		assertThat(results.get(0).authors()).contains("Frank Herbert");

		// b3 (rating 4.9) should beat b2 (rating 4.5) among single-tag matches
		assertThat(results.get(1).title()).isEqualTo("Lord of the Rings");
		assertThat(results.get(2).title()).isEqualTo("Star Wars");

		// Verify cache was populated
		ArgumentCaptor<List<BookToolResult>> captor = ArgumentCaptor.forClass(List.class);
		verify(cache).cacheAll(captor.capture());
		assertThat(captor.getValue()).hasSize(3);
	}
}

