package elec5619_lab07_group02.bookStore.controller;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import elec5619_lab07_group02.bookStore.dto.response.BookResponse;
import elec5619_lab07_group02.bookStore.dto.response.CommentResponse;
import elec5619_lab07_group02.bookStore.dto.response.PageResponse;
import elec5619_lab07_group02.bookStore.service.BookService;
import elec5619_lab07_group02.bookStore.service.CommentService;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import elec5619_lab07_group02.bookStore.repository.UserBookshelfRepository;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import graphql.GraphQLContext;

/**
 * GraphQL controller for querying books and their details.
 */
@Controller
public class BookGraphQLController {

	private final BookService bookService;
	private final CommentService commentService;
	private final UserBookshelfRepository userBookshelfRepository;

	public BookGraphQLController(BookService bookService, CommentService commentService) {
		this(bookService, commentService, null);
	}

	@org.springframework.beans.factory.annotation.Autowired
	public BookGraphQLController(
			BookService bookService,
			CommentService commentService,
			UserBookshelfRepository userBookshelfRepository) {
		this.bookService = bookService;
		this.commentService = commentService;
		this.userBookshelfRepository = userBookshelfRepository;
	}

	@QueryMapping
	public BookResponse bookById(@Argument Long id) {
		return bookService.findById(id)
				.map(edition -> {
					BookResponse response = BookResponse.from(edition);
					List<BookResponse> recommended = bookService.listAll(null).stream()
							.filter(e -> !e.getId().equals(id))
							.limit(5)
							.map(BookResponse::from)
							.toList();
					return response.withRecommendations(recommended);
				})
				.orElse(null);
	}

	@QueryMapping
	public List<BookResponse> books(@Argument String search) {
		return bookService.listAll(search).stream()
				.map(BookResponse::from)
				.toList();
	}

	@QueryMapping
	public PageResponse<BookResponse> booksPage(
			@Argument String search,
			@Argument String format,
			@Argument String sort,
			@Argument Boolean orderedOnly,
			@Argument Integer page,
			@Argument Integer size,
			GraphQLContext context) {
		int p = (page != null && page >= 0) ? page : 0;
		int s = (size != null && size > 0) ? size : 25;
		Long userId = resolveUserId(context);
		var result = Boolean.TRUE.equals(orderedOnly)
				? bookService.listPaginated(search, format, sort, true, userId, p, s)
				: bookService.listPaginated(search, format, sort, p, s);
		return PageResponse.from(result, BookResponse::from);
	}

	public PageResponse<BookResponse> booksPage(
			String search,
			String format,
			String sort,
			Integer page,
			Integer size) {
		return booksPage(search, format, sort, false, page, size, null);
	}

	@BatchMapping(typeName = "Book", field = "hasOrdered")
	public Map<BookResponse, Boolean> hasOrdered(List<BookResponse> books, GraphQLContext context) {
		if (books == null || books.isEmpty()) {
			return Map.of();
		}
		Long userId = resolveUserId(context);
		if (userId == null || userBookshelfRepository == null) {
			return books.stream().collect(Collectors.toMap(b -> b, b -> false, (v1, v2) -> v1));
		}
		List<Long> editionIds = books.stream()
				.map(BookResponse::id)
				.filter(Objects::nonNull)
				.distinct()
				.toList();
		Set<Long> orderedIds = new HashSet<>(userBookshelfRepository.findEditionIdsByUserIdAndEditionIdIn(userId, editionIds));
		return books.stream().collect(Collectors.toMap(b -> b, b -> b.id() != null && orderedIds.contains(b.id()), (v1, v2) -> v1));
	}

	private Long resolveUserId(GraphQLContext context) {
		if (context != null) {
			Object fromAttr = context.get(SessionInterceptor.USER_ID_ATTRIBUTE);
			if (fromAttr instanceof Long uid) {
				return uid;
			}
			Object fromKey = context.get("userId");
			if (fromKey instanceof Long uid) {
				return uid;
			}
		}
		RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
		if (attrs instanceof ServletRequestAttributes servletAttrs) {
			Object uid = servletAttrs.getRequest().getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
			if (uid instanceof Long id) {
				return id;
			}
		}
		return null;
	}

	@QueryMapping
	public List<BookResponse> booksByIds(@Argument List<Long> ids) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}
		return bookService.findAllById(ids).stream()
				.map(BookResponse::from)
				.toList();
	}

	@QueryMapping
	public PageResponse<CommentResponse> bookComments(
			@Argument Long bookId,
			@Argument Integer page,
			@Argument Integer size,
			@Argument String sort) {
		if (bookId == null) {
			return new PageResponse<>(List.of(), 0, 0, 0, 0, false);
		}
		int p = (page != null && page >= 0) ? page : 0;
		int s = (size != null && size > 0) ? size : 50;
		Sort sortOrder = resolveCommentSort(sort);
		var commentPage = commentService.getCommentsByEdition(bookId, PageRequest.of(p, s, sortOrder));
		return PageResponse.from(commentPage, CommentResponse::from);
	}

	@SchemaMapping(typeName = "Book", field = "comments")
	public PageResponse<CommentResponse> comments(
			BookResponse book,
			@Argument Integer page,
			@Argument Integer size,
			@Argument String sort) {
		if (book == null || book.id() == null) {
			return new PageResponse<>(List.of(), 0, 0, 0, 0, false);
		}
		int p = (page != null && page >= 0) ? page : 0;
		int s = (size != null && size > 0) ? size : 50;
		Sort sortOrder = resolveCommentSort(sort);
		var commentPage = commentService.getCommentsByEdition(book.id(), PageRequest.of(p, s, sortOrder));
		return PageResponse.from(commentPage, CommentResponse::from);
	}

	public PageResponse<CommentResponse> comments(BookResponse book) {
		return comments(book, 0, 50, "recent");
	}

	private Sort resolveCommentSort(String sort) {
		if ("highest".equalsIgnoreCase(sort)) {
			return Sort.by(Sort.Order.desc("rating"), Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
		} else if ("lowest".equalsIgnoreCase(sort)) {
			return Sort.by(Sort.Order.asc("rating"), Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
		}
		return Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
	}
}
