package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.ai.tool.dto.BookToolResult;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.util.FakeExpiringStore;

class BookToolCacheTest {

	private FakeExpiringStore store;
	private BookEditionRepository editions;
	private BookToolCache cache;

	@BeforeEach
	void setUp() {
		store = new FakeExpiringStore();
		editions = mock(BookEditionRepository.class);
		cache = new BookToolCache(store, editions, new com.fasterxml.jackson.databind.ObjectMapper());
	}

	@Test
	void fallbackFailureReturnsEmptyInsteadOfBreakingToolExecution() {
		when(editions.findById(41L)).thenThrow(new IllegalStateException("Unavailable"));
		assertThat(new BookToolCache(store, editions).resolveById(41L)).isEmpty();
		assertThat(new BookToolCache(store, null).resolveById(41L)).isEmpty();
	}

	@Test
	void bookToolResultHandlesAbsentEditionAndVersionsLocalCovers() {
		assertThat(BookToolResult.from(null)).isNull();
		BookEdition edition = new BookEdition("Dune");
		edition.setCoverImage("/api/books/covers/dune.jpg");
		assertThat(BookToolResult.from(edition).coverImage()).isEqualTo("/api/books/covers/dune.jpg?v=1");
	}

	@Test
	void cachesAndRetrievesBookFromStore() {
		BookToolResult book = new BookToolResult(
				42L,
				"Dune",
				List.of("Frank Herbert"),
				"9780441172719",
				"Desert planet sci-fi",
				List.of("FICTION", "SCIENCE_FICTION"),
				"/api/books/covers/dune.jpg");

		cache.cacheAll(List.of(book));

		// Retrieve from cache: repository findById must not be called
		Optional<BookToolResult> result = cache.resolveById(42L);

		assertThat(result).isPresent();
		assertThat(result.get().title()).isEqualTo("Dune");
		assertThat(result.get().isbn()).isEqualTo("9780441172719");
		assertThat(result.get().tags()).containsExactly("FICTION", "SCIENCE_FICTION");
		verify(editions, never()).findById(42L);
	}

	@Test
	void fallsBackToDatabaseWhenCacheExpired() {
		BookEdition edition = new BookEdition("Neuromancer");
		org.springframework.test.util.ReflectionTestUtils.setField(edition, "id", 101L);
		edition.setIsbn13("9780441569595");
		edition.setDescription("Cyberpunk classic");

		when(editions.findById(101L)).thenReturn(Optional.of(edition));

		// Not in cache, should hit repository
		Optional<BookToolResult> result = cache.resolveById(101L);

		assertThat(result).isPresent();
		assertThat(result.get().title()).isEqualTo("Neuromancer");
		verify(editions).findById(101L);

		// Now it should be cached in store
		assertThat(store.get(BookToolCache.KEY_PREFIX + 101L)).isPresent();
	}

	@Test
	void expiresAfterOneMinuteTtl() {
		BookToolResult book = new BookToolResult(
				50L,
				"Foundation",
				List.of("Isaac Asimov"),
				"9780553293357",
				"Galactic empire collapse",
				List.of("SCIENCE_FICTION"),
				null);

		cache.cacheAll(List.of(book));
		assertThat(cache.resolveById(50L)).isPresent();

		// Advance clock past 1 minute
		store.advance(Duration.ofSeconds(61));

		// Cache expired, and repository returns empty
		when(editions.findById(50L)).thenReturn(Optional.empty());
		assertThat(cache.resolveById(50L)).isEmpty();
		verify(editions).findById(50L);
	}

	@Test
	void resolvesMultipleIdsPreservingOrderAndDeduplicating() {
		BookToolResult b1 = new BookToolResult(1L, "Book 1", List.of(), "111", "Desc 1", List.of(), null);
		BookToolResult b2 = new BookToolResult(2L, "Book 2", List.of(), "222", "Desc 2", List.of(), null);

		cache.cacheAll(List.of(b1, b2));

		List<BookToolResult> resolved = cache.resolveByIds(List.of(2L, 1L, 2L));

		assertThat(resolved).hasSize(2);
		assertThat(resolved.get(0).id()).isEqualTo(2L);
		assertThat(resolved.get(1).id()).isEqualTo(1L);
	}
}

