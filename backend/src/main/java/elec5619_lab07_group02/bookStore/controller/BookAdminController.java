package elec5619_lab07_group02.bookStore.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.dto.request.BookRequest;
import elec5619_lab07_group02.bookStore.dto.request.DigitalBookUploadRequest;
import elec5619_lab07_group02.bookStore.dto.response.AdminCopyResponse;
import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;
import elec5619_lab07_group02.bookStore.dto.response.BookResponse;
import elec5619_lab07_group02.bookStore.provider.BookProviderClient;
import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.security.AdminAccess;
import elec5619_lab07_group02.bookStore.service.BookAdminService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.multipart.MultipartFile;

/** Admin console: the catalogue screen. */
@RestController
@RequestMapping("/api/admin/books")
public class BookAdminController {

	private final BookAdminService bookAdminService;
	private final AdminAccess adminAccess;

	public BookAdminController(
			BookAdminService bookAdminService,
			AdminAccess adminAccess) {
		this.bookAdminService = bookAdminService;
		this.adminAccess = adminAccess;
	}

	@GetMapping("/external/search")
	public ResponseEntity<List<BookCandidateDto>> searchExternal(
			@RequestParam String q,
			@RequestParam(defaultValue = "10") int limit,
			HttpServletRequest request) {
		adminAccess.require(request);
		return ResponseEntity.ok(bookAdminService.searchCandidates(q, limit));
	}

	@GetMapping("/external/isbn/{isbn}")
	public ResponseEntity<BookCandidateDto> lookupByIsbn(
			@PathVariable String isbn,
			HttpServletRequest request) {
		adminAccess.require(request);
		return bookAdminService.lookupCandidateByIsbn(isbn)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	@GetMapping("/external/format/{isbn}")
	public Map<String, String> classifyFormat(@PathVariable String isbn, HttpServletRequest request) {
		adminAccess.require(request);
		return Map.of("format", bookAdminService.classifyIsbn(isbn));
	}

	@GetMapping
	public ResponseEntity<List<BookResponse>> list(HttpServletRequest request) {
		adminAccess.require(request);

		return ResponseEntity.ok(bookAdminService.list().stream().map(BookResponse::from).toList());
	}

	@PostMapping
	public ResponseEntity<BookResponse> add(
			@Valid @RequestBody BookRequest book, HttpServletRequest request) {
		elec5619_lab07_group02.bookStore.model.User admin = adminAccess.require(request);
		if ("EBOOK".equalsIgnoreCase(book.bookType())) {
			throw BookAdminException.invalidDigitalBook("Select eBook and attach an EPUB on the Add Book page.");
		}
		String isbn = BookProviderClient.cleanIsbn(book.isbn13());
		if (BookProviderClient.isValidIsbn13(isbn) && "EBOOK".equals(bookAdminService.classifyIsbn(isbn))) {
			throw BookAdminException.invalidDigitalBook("This ISBN is an eBook. Select eBook on the Add Book page.");
		}

		return ResponseEntity.status(HttpStatus.CREATED)
				.body(BookResponse.from(bookAdminService.add(book, admin)));
	}

	@PostMapping(path = "/ebook", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<BookResponse> addDigital(
			@Valid @RequestPart("book") DigitalBookUploadRequest book,
			@RequestPart("epub") MultipartFile epub, HttpServletRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(BookResponse.from(bookAdminService.addDigital(book, epub, adminAccess.require(request))));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> remove(@PathVariable long id, HttpServletRequest request) {
		adminAccess.require(request);

		bookAdminService.remove(id);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/copies")
	public ResponseEntity<List<AdminCopyResponse>> listCopies(HttpServletRequest request) {
		adminAccess.require(request);
		return ResponseEntity.ok(bookAdminService.listCopies());
	}

	@DeleteMapping("/copies/{id}")
	public ResponseEntity<Void> removeCopy(@PathVariable long id, HttpServletRequest request) {
		adminAccess.require(request);
		bookAdminService.removeCopy(id);
		return ResponseEntity.noContent().build();
	}
}
