package elec5619_lab07_group02.bookStore.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.service.S3StorageService;

/**
 * Public book catalogue endpoints for browsing and viewing books.
 */
@RestController
@RequestMapping("/api/books")
public class BookController {

	private final S3StorageService s3StorageService;

	public BookController(S3StorageService s3StorageService) {
		this.s3StorageService = s3StorageService;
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
