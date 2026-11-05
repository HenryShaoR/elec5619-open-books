package elec5619_lab07_group02.bookStore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import elec5619_lab07_group02.bookStore.dto.response.BookResponse;
import elec5619_lab07_group02.bookStore.dto.response.CommentResponse;
import elec5619_lab07_group02.bookStore.dto.response.PageResponse;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.Comment;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.UserBookshelfRepository;
import elec5619_lab07_group02.bookStore.service.BookService;
import elec5619_lab07_group02.bookStore.service.CommentService;
import graphql.GraphQLContext;

class BookGraphQLControllerTest {

	private BookService bookService;
	private CommentService commentService;
	private UserBookshelfRepository userBookshelfRepository;
	private BookGraphQLController controller;

	@BeforeEach
	void setUp() {
		bookService = mock(BookService.class);
		commentService = mock(CommentService.class);
		userBookshelfRepository = mock(UserBookshelfRepository.class);
		controller = new BookGraphQLController(bookService, commentService, userBookshelfRepository);
	}

	@Test
	void emptyBatchAndMissingBookCommentsDoNotQueryRepositories() {
		assertThat(controller.hasOrdered(List.of(), null)).isEmpty();
		assertThat(controller.bookComments(null, null, null, null).content()).isEmpty();
		assertThat(controller.comments(null).content()).isEmpty();
		org.mockito.Mockito.verifyNoInteractions(commentService, userBookshelfRepository);
	}

	@Test
	void bookshelfIdentityCanComeFromSessionGraphQlContextOrServletRequest() {
		BookResponse book = BookResponse.from(new BookEdition("Book"));
		when(userBookshelfRepository.findEditionIdsByUserIdAndEditionIdIn(eq(7L), any())).thenReturn(List.of());
		GraphQLContext context = GraphQLContext.of(Map.of(elec5619_lab07_group02.bookStore.security.SessionInterceptor.USER_ID_ATTRIBUTE, 7L));
		assertThat(controller.hasOrdered(List.of(book), context)).containsEntry(book, false);
		var request = new org.springframework.mock.web.MockHttpServletRequest();
		request.setAttribute(elec5619_lab07_group02.bookStore.security.SessionInterceptor.USER_ID_ATTRIBUTE, 7L);
		org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
				new org.springframework.web.context.request.ServletRequestAttributes(request));
		try {
			assertThat(controller.hasOrdered(List.of(book), null)).containsEntry(book, false);
		} finally {
			org.springframework.web.context.request.RequestContextHolder.resetRequestAttributes();
		}
	}

	@Test
	void booksReturnsBooksFromService() {
		BookEdition edition = new BookEdition("Clean Code");
		edition.setPrice(new BigDecimal("35.50"));
		when(bookService.listResponses("Clean")).thenReturn(List.of(BookResponse.from(edition)));

		List<BookResponse> responses = controller.books("Clean");

		assertThat(responses).hasSize(1);
		assertThat(responses.get(0).title()).isEqualTo("Clean Code");
		assertThat(responses.get(0).price()).isEqualByComparingTo("35.50");
	}

	@Test
	void bookByIdReturnsBookWithRecommendationsWhenPresent() {
		BookEdition edition = new BookEdition("The Pragmatic Programmer");
		org.springframework.test.util.ReflectionTestUtils.setField(edition, "id", 42L);

		BookEdition rec1 = new BookEdition("Clean Architecture");
		org.springframework.test.util.ReflectionTestUtils.setField(rec1, "id", 43L);

		BookResponse responseWithRecommendations = BookResponse.from(edition)
				.withRecommendations(List.of(BookResponse.from(rec1)));
		when(bookService.findResponseById(42L)).thenReturn(Optional.of(responseWithRecommendations));

		BookResponse response = controller.bookById(42L);

		assertThat(response).isNotNull();
		assertThat(response.id()).isEqualTo(42L);
		assertThat(response.title()).isEqualTo("The Pragmatic Programmer");
		assertThat(response.recommendations()).hasSize(1);
		assertThat(response.recommendations().get(0).id()).isEqualTo(43L);
		assertThat(response.recommendations().get(0).title()).isEqualTo("Clean Architecture");
	}

	@Test
	void bookByIdReturnsNullWhenAbsent() {
		when(bookService.findResponseById(999L)).thenReturn(Optional.empty());

		BookResponse response = controller.bookById(999L);

		assertThat(response).isNull();
	}

	@Test
	void booksByIdsReturnsRequestedBooks() {
		BookEdition b1 = new BookEdition("Book 1");
		org.springframework.test.util.ReflectionTestUtils.setField(b1, "id", 1L);
		BookEdition b2 = new BookEdition("Book 2");
		org.springframework.test.util.ReflectionTestUtils.setField(b2, "id", 2L);

		when(bookService.findResponsesByIds(List.of(1L, 2L)))
				.thenReturn(List.of(BookResponse.from(b1), BookResponse.from(b2)));

		List<BookResponse> responses = controller.booksByIds(List.of(1L, 2L));

		assertThat(responses).hasSize(2);
		assertThat(responses.get(0).title()).isEqualTo("Book 1");
		assertThat(responses.get(1).title()).isEqualTo("Book 2");
	}

	@Test
	void booksByIdsReturnsEmptyWhenIdsNullOrEmpty() {
		assertThat(controller.booksByIds(null)).isEmpty();
		assertThat(controller.booksByIds(List.of())).isEmpty();
	}

	@Test
	void booksPageReturnsPaginatedBooksFromService() {
		BookEdition edition = new BookEdition("Clean Code");
		edition.setPrice(new BigDecimal("35.50"));
		when(bookService.listPaginatedResponses(eq("Clean"), eq("paper"), eq("price-low"), eq(0), eq(25)))
				.thenReturn(new PageImpl<>(List.of(BookResponse.from(edition)), PageRequest.of(0, 25), 1));

		PageResponse<BookResponse> response = controller.booksPage("Clean", "paper", "price-low", 0, 25);

		assertThat(response.content()).hasSize(1);
		assertThat(response.content().get(0).title()).isEqualTo("Clean Code");
		assertThat(response.totalElements()).isEqualTo(1);
		assertThat(response.totalPages()).isEqualTo(1);
		assertThat(response.hasMore()).isFalse();
	}

	@Test
	void booksPageWithAudiobookFormatQueriesAudiobooks() {
		BookEdition edition = new BookEdition("Atomic Habits");
		edition.setBookType("AUDIOBOOK");
		edition.setPrice(new BigDecimal("29.99"));
		when(bookService.listPaginatedResponses(eq(null), eq("audiobook"), eq("newest"), eq(0), eq(25)))
				.thenReturn(new PageImpl<>(List.of(BookResponse.from(edition)), PageRequest.of(0, 25), 1));

		PageResponse<BookResponse> response = controller.booksPage(null, "audiobook", "newest", 0, 25);

		assertThat(response.content()).hasSize(1);
		assertThat(response.content().get(0).title()).isEqualTo("Atomic Habits");
		assertThat(response.content().get(0).bookType()).isEqualTo("AUDIOBOOK");
	}

	@Test
	void commentsReturnsCommentsForBook() {
		BookResponse book = new BookResponse(
				10L, "Sample Book", List.of("Author"), null, null, null, null, null,
				null, null, 0, null, null, null, List.of(), List.of());

		BookEdition edition = new BookEdition("Sample Book");
		org.springframework.test.util.ReflectionTestUtils.setField(edition, "id", 10L);

		User user = new User("reader@test.com", "h", "s", "reader_one");
		org.springframework.test.util.ReflectionTestUtils.setField(user, "id", 201L);

		Comment comment = new Comment(edition, user, 5, "Great read!");
		org.springframework.test.util.ReflectionTestUtils.setField(comment, "id", 101L);

		when(commentService.getCommentsByEdition(eq(10L), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(comment), PageRequest.of(0, 50), 1));

		PageResponse<CommentResponse> comments = controller.comments(book, 0, 50, "recent");

		assertThat(comments.content()).hasSize(1);
		assertThat(comments.content().get(0).id()).isEqualTo(101L);
		assertThat(comments.content().get(0).text()).isEqualTo("Great read!");
		assertThat(comments.content().get(0).rating()).isEqualTo(5);
		assertThat(comments.content().get(0).userName()).isEqualTo("reader_one");
		assertThat(comments.totalElements()).isEqualTo(1);
		assertThat(comments.hasMore()).isFalse();
	}

	@Test
	void bookCommentsReturnsPaginatedComments() {
		BookEdition edition = new BookEdition("Sample Book");
		org.springframework.test.util.ReflectionTestUtils.setField(edition, "id", 10L);

		User user = new User("reader@test.com", "h", "s", "reader_one");
		org.springframework.test.util.ReflectionTestUtils.setField(user, "id", 201L);

		Comment comment = new Comment(edition, user, 5, "Great read!");
		org.springframework.test.util.ReflectionTestUtils.setField(comment, "id", 101L);

		when(commentService.getCommentsByEdition(eq(10L), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(comment), PageRequest.of(0, 50), 1));

		PageResponse<CommentResponse> comments = controller.bookComments(10L, 0, 50, "recent");

		assertThat(comments.content()).hasSize(1);
		assertThat(comments.content().get(0).id()).isEqualTo(101L);
		assertThat(comments.totalElements()).isEqualTo(1);
	}

	@Test
	void booksPageWithOrderedOnlyDelegatesWithUserId() {
		BookEdition edition = new BookEdition("Clean Code");
		edition.setPrice(new BigDecimal("35.50"));
		when(bookService.listPaginatedResponses("Clean", "all", "newest", true, 99L, 0, 25))
				.thenReturn(new PageImpl<>(List.of(BookResponse.from(edition)), PageRequest.of(0, 25), 1));

		GraphQLContext context = GraphQLContext.of(Map.of("userId", 99L));
		PageResponse<BookResponse> response = controller.booksPage("Clean", "all", "newest", true, 0, 25, context);

		assertThat(response.content()).hasSize(1);
		assertThat(response.content().get(0).title()).isEqualTo("Clean Code");
	}

	@Test
	void hasOrderedReturnsTrueForBooksInBookshelf() {
		BookResponse b1 = new BookResponse(10L, "Book 1", List.of("Author"), null, null, null, null, null, null, null, 0, null, null, null, List.of(), List.of());
		BookResponse b2 = new BookResponse(20L, "Book 2", List.of("Author"), null, null, null, null, null, null, null, 0, null, null, null, List.of(), List.of());

		when(userBookshelfRepository.findEditionIdsByUserIdAndEditionIdIn(eq(99L), any()))
				.thenReturn(List.of(10L));

		GraphQLContext context = GraphQLContext.of(Map.of("userId", 99L));
		Map<BookResponse, Boolean> result = controller.hasOrdered(List.of(b1, b2), context);

		assertThat(result.get(b1)).isTrue();
		assertThat(result.get(b2)).isFalse();
	}

	@Test
	void hasOrderedReturnsFalseForUnauthenticated() {
		BookResponse b1 = new BookResponse(10L, "Book 1", List.of("Author"), null, null, null, null, null, null, null, 0, null, null, null, List.of(), List.of());

		Map<BookResponse, Boolean> result = controller.hasOrdered(List.of(b1), null);

		assertThat(result.get(b1)).isFalse();
	}
}
