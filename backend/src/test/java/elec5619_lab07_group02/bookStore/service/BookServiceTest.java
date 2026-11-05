package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.repository.BookCopyRepository;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.repository.CopyGroupCount;
import elec5619_lab07_group02.bookStore.dto.response.BookResponse;
import elec5619_lab07_group02.bookStore.dto.response.CopyGroupResponse;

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
	void listAllTrimsSearchBeforeQueryingAvailableBooks() {
		BookEdition book = new BookEdition("Dune");
		Sort sort = Sort.by(Sort.Direction.DESC, "createdAt");
		when(editions.searchAvailable("Dune", sort)).thenReturn(List.of(book));

		assertThat(bookService.listAll("  Dune  ")).containsExactly(book);
		verify(editions).searchAvailable("Dune", sort);
	}

	@Test
	void listAllTreatsWhitespaceAsNoSearch() {
		Sort sort = Sort.by(Sort.Direction.DESC, "createdAt");
		when(editions.findAvailable(sort)).thenReturn(List.of());

		assertThat(bookService.listAll(" \t ")).isEmpty();
		verify(editions).findAvailable(sort);
	}

	@ParameterizedTest
	@MethodSource("catalogueSorts")
	void listPaginatedNormalizesFiltersAndUsesStableSort(String key, Sort expectedSort) {
		Pageable pageable = PageRequest.of(2, 12, expectedSort);
		Page<BookEdition> expected = Page.empty(pageable);
		when(editions.findAvailablePaginated("Dune", "ebook", pageable)).thenReturn(expected);

		assertThat(bookService.listPaginated(" Dune ", " EBOOK ", key, 2, 12)).isSameAs(expected);
		verify(editions).findAvailablePaginated("Dune", "ebook", pageable);
	}

	private static Stream<Arguments> catalogueSorts() {
		Sort rating = Sort.by(Sort.Order.desc("rating").nullsLast(),
				Sort.Order.desc("ratingNumber").nullsLast(), Sort.Order.desc("id"));
		return Stream.of(
				Arguments.of("PRICE-LOW", Sort.by(Sort.Order.asc("price").nullsLast(), Sort.Order.desc("id"))),
				Arguments.of("price-high", Sort.by(Sort.Order.desc("price").nullsLast(), Sort.Order.desc("id"))),
				Arguments.of("title", Sort.by(Sort.Order.asc("title"), Sort.Order.desc("id"))),
				Arguments.of("newest", Sort.by(Sort.Order.desc("createdAt").nullsLast(), Sort.Order.desc("id"))),
				Arguments.of("rating", rating), Arguments.of("invalid", rating), Arguments.of(null, rating));
	}

	@Test
	void listPaginatedClampsInvalidPageAndSizeAndDefaultsBlankFilters() {
		when(editions.findAvailablePaginated(eq(null), eq("all"), any()))
				.thenAnswer(invocation -> Page.empty(invocation.getArgument(2, Pageable.class)));

		Page<BookEdition> page = bookService.listPaginated(" \t ", " ", null, null, 42L, -2, 0);

		assertThat(page.getNumber()).isZero();
		assertThat(page.getSize()).isOne();
		verify(editions).findAvailablePaginated(eq(null), eq("all"), any());
	}

	@Test
	void signedOutBookshelfResponseDoesNotQueryRepositories() {
		Page<BookResponse> page = bookService.listPaginatedResponses(null, null, "newest", true, null, 2, 5);

		assertThat(page).isEmpty();
		assertThat(page.getNumber()).isEqualTo(2);
		assertThat(page.getSize()).isEqualTo(5);
		verifyNoInteractions(editions, copies);
	}

	@ParameterizedTest
	@MethodSource("invalidRecommendations")
	void invalidRecommendationRequestsDoNotQueryRepositories(Long id, int limit) {
		assertThat(bookService.findRecommendations(id, limit)).isEmpty();
		verifyNoInteractions(editions, copies);
	}

	private static Stream<Arguments> invalidRecommendations() {
		return Stream.of(Arguments.of(null, 5), Arguments.of(1L, 0), Arguments.of(1L, -1));
	}

	@Test
	void recommendationsExcludeCurrentBookAndRespectLimit() {
		BookEdition recommendation = book(2L, "Recommended");
		Pageable pageable = PageRequest.of(0, 3, Sort.by(Sort.Direction.DESC, "createdAt"));
		when(editions.findAvailableExcluding(1L, pageable)).thenReturn(List.of(recommendation));

		assertThat(bookService.findRecommendations(1L, 3)).containsExactly(recommendation);
		verify(editions).findAvailableExcluding(1L, pageable);
	}

	@Test
	void nullOrMissingBookResponseSkipsAvailabilityAndRecommendationQueries() {
		assertThat(bookService.findResponseById(null)).isEmpty();
		verifyNoInteractions(editions, copies);
		when(editions.findById(99L)).thenReturn(Optional.empty());

		assertThat(bookService.findResponseById(99L)).isEmpty();
		verify(editions).findById(99L);
		org.mockito.Mockito.verifyNoMoreInteractions(editions);
		verifyNoInteractions(copies);
	}

	@Test
	void detailResponseBatchesCopyGroupsForBookAndRecommendations() {
		BookEdition main = book(1L, "Main book");
		BookEdition recommended = book(2L, "Recommended book");
		when(editions.findById(1L)).thenReturn(Optional.of(main));
		when(editions.findAvailableExcluding(eq(1L), any())).thenReturn(List.of(recommended));
		CopyGroupCount group = mock(CopyGroupCount.class);
		when(group.getEditionId()).thenReturn(2L);
		when(group.getIsNew()).thenReturn(true);
		when(group.getPlatformUpload()).thenReturn(true);
		when(group.getBuyPrice()).thenReturn(new BigDecimal("12.50"));
		when(group.getRentPrice()).thenReturn(new BigDecimal("2.00"));
		when(group.getAmount()).thenReturn(3L);
		when(copies.findAvailableCopyGroups(List.of(1L, 2L))).thenReturn(List.of(group));

		BookResponse response = bookService.findResponseById(1L).orElseThrow();

		assertThat(response.id()).isEqualTo(1L);
		assertThat(response.availableCopies()).isEmpty();
		assertThat(response.recommendations()).singleElement().satisfies(result -> {
			assertThat(result.id()).isEqualTo(2L);
			assertThat(result.availableCopies()).containsExactly(
					new CopyGroupResponse(true, new BigDecimal("12.50"), new BigDecimal("2.00"), true, 3L));
		});
		verify(copies).findAvailableCopyGroups(List.of(1L, 2L));
		org.mockito.Mockito.verifyNoMoreInteractions(copies);
	}

	@ParameterizedTest
	@NullAndEmptySource
	void emptyIdListsDoNotQueryRepositories(List<Long> ids) {
		assertThat(bookService.findAllById(ids)).isEmpty();
		assertThat(bookService.findResponsesByIds(ids)).isEmpty();
		verifyNoInteractions(editions, copies);
	}

	@Test
	void idResponsesDeduplicateAvailabilityLookupAndHandleNullableGroupValues() {
		BookEdition book = book(1L, "Book");
		when(editions.findAllById(List.of(1L, 1L))).thenReturn(List.of(book, book));
		CopyGroupCount group = mock(CopyGroupCount.class);
		when(group.getEditionId()).thenReturn(1L);
		CopyGroupCount orphan = mock(CopyGroupCount.class);
		when(copies.findAvailableCopyGroups(List.of(1L))).thenReturn(List.of(group, orphan));

		List<BookResponse> result = bookService.findResponsesByIds(List.of(1L, 1L));

		assertThat(result).hasSize(2).allSatisfy(response ->
				assertThat(response.availableCopies()).containsExactly(new CopyGroupResponse(false, null, null, false, 0)));
		verify(copies).findAvailableCopyGroups(List.of(1L));
	}

	@Test
	void emptyCatalogueSkipsAvailabilityLookup() {
		when(editions.findAvailable(any())).thenReturn(List.of());

		assertThat(bookService.listResponses(null)).isEmpty();
		verifyNoInteractions(copies);
	}

	@Test
	void paginatedResponsesPreservePaginationAndAvailability() {
		Pageable pageable = PageRequest.of(1, 2, Sort.by(Sort.Order.asc("title"), Sort.Order.desc("id")));
		when(editions.findAvailablePaginated(null, "all", pageable))
				.thenReturn(new PageImpl<>(List.of(book(3L, "Third")), pageable, 3));
		when(copies.findAvailableCopyGroups(List.of(3L))).thenReturn(List.of());

		Page<BookResponse> result = bookService.listPaginatedResponses(null, null, "title", 1, 2);

		assertThat(result.getTotalElements()).isEqualTo(3);
		assertThat(result.getNumber()).isOne();
		assertThat(result.getSize()).isEqualTo(2);
		assertThat(result.getContent()).extracting(BookResponse::id).containsExactly(3L);
		verify(copies).findAvailableCopyGroups(List.of(3L));
	}

	private static BookEdition book(Long id, String title) {
		BookEdition book = new BookEdition(title);
		ReflectionTestUtils.setField(book, "id", id);
		return book;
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
