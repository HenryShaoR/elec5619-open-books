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

/**
 * GraphQL controller for querying books and their details.
 */
@Controller
public class BookGraphQLController {

	private final BookService bookService;
	private final CommentService commentService;

	public BookGraphQLController(BookService bookService, CommentService commentService) {
		this.bookService = bookService;
		this.commentService = commentService;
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
			@Argument Integer page,
			@Argument Integer size) {
		int p = (page != null && page >= 0) ? page : 0;
		int s = (size != null && size > 0) ? size : 25;
		var result = bookService.listPaginated(search, format, sort, p, s);
		return PageResponse.from(result, BookResponse::from);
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
