package elec5619_lab07_group02.bookStore.controller;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.dto.response.BookResponse;
import elec5619_lab07_group02.bookStore.service.BookService;
import elec5619_lab07_group02.bookStore.service.S3StorageService;

/**
 * Public book catalogue endpoints for browsing and viewing books.
 */
@RestController
@RequestMapping("/api/books")
public class BookController {

	private final BookService bookService;
	private final S3StorageService s3StorageService;

	public BookController(BookService bookService, S3StorageService s3StorageService) {
		this.bookService = bookService;
		this.s3StorageService = s3StorageService;
	}

	@GetMapping
	public ResponseEntity<List<BookResponse>> list(@org.springframework.web.bind.annotation.RequestParam(required = false) String search) {
		List<BookResponse> books = bookService.listAll(search).stream()
				.map(BookResponse::from)
				.toList();
		return ResponseEntity.ok(books);
	}

	@GetMapping("/{id:[0-9]+}")
	public ResponseEntity<BookResponse> getById(@PathVariable Long id) {
		return bookService.findById(id)
				.map(edition -> {
					BookResponse response = BookResponse.from(edition);
					List<BookResponse> recommended = bookService.listAll(null).stream()
							.filter(e -> !e.getId().equals(id))
							.limit(5)
							.map(BookResponse::from)
							.toList();
					return ResponseEntity.ok(response.withRecommendations(recommended));
				})
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	@GetMapping("/covers/{filename:.+}")
	public ResponseEntity<byte[]> getCoverImage(@PathVariable String filename) {
		return s3StorageService.getObject(filename)
				.map(obj -> ResponseEntity.ok()
						.header(HttpHeaders.CONTENT_TYPE, obj.contentType())
						.header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
						.body(obj.bytes()))
				.orElseGet(() -> ResponseEntity.notFound().build());
	}
}
