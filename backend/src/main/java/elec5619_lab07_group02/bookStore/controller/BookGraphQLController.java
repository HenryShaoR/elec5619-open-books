package elec5619_lab07_group02.bookStore.controller;

import java.util.List;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import elec5619_lab07_group02.bookStore.dto.response.BookResponse;
import elec5619_lab07_group02.bookStore.dto.response.CommentResponse;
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
	public List<BookResponse> booksByIds(@Argument List<Long> ids) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}
		return bookService.findAllById(ids).stream()
				.map(BookResponse::from)
				.toList();
	}

	@SchemaMapping(typeName = "Book", field = "comments")
	public List<CommentResponse> comments(BookResponse book) {
		if (book == null || book.id() == null) {
			return List.of();
		}
		return commentService.getCommentsByEdition(book.id()).stream()
				.map(CommentResponse::from)
				.toList();
	}
}
