package elec5619_lab07_group02.bookStore.controller;

import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import elec5619_lab07_group02.bookStore.dto.request.BatchDeleteCopiesRequest;
import elec5619_lab07_group02.bookStore.dto.request.BookRequest;
import elec5619_lab07_group02.bookStore.dto.request.CopyRequest;
import elec5619_lab07_group02.bookStore.dto.request.DigitalBookUploadRequest;
import elec5619_lab07_group02.bookStore.dto.request.PresignedUploadRequest;
import elec5619_lab07_group02.bookStore.dto.request.UpdateCopiesRequest;
import elec5619_lab07_group02.bookStore.dto.response.AdminCopyResponse;
import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;
import elec5619_lab07_group02.bookStore.dto.response.BookResponse;
import elec5619_lab07_group02.bookStore.dto.response.PageResponse;
import elec5619_lab07_group02.bookStore.dto.response.PresignedUploadResponse;
import elec5619_lab07_group02.bookStore.provider.BookProviderClient;
import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.security.AdminAccess;
import elec5619_lab07_group02.bookStore.service.BookAdminService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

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

	@GetMapping("/tags")
	public ResponseEntity<List<Map<String, String>>> listTags(HttpServletRequest request) {
		adminAccess.require(request);
		List<Map<String, String>> tags = java.util.Arrays.stream(elec5619_lab07_group02.bookStore.model.BookTag.values())
				.map(t -> Map.of("key", t.name(), "label", t.getDisplayName()))
				.toList();
		return ResponseEntity.ok(tags);
	}

	@GetMapping
	public ResponseEntity<PageResponse<BookResponse>> list(
			@RequestParam(required = false) String q,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "50") int size,
			HttpServletRequest request) {
		adminAccess.require(request);
		Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size), Sort.by(Sort.Direction.DESC, "createdAt"));
		return ResponseEntity.ok(PageResponse.from(bookAdminService.list(q, pageable), BookResponse::from));
	}

	@GetMapping("/{id}")
	public ResponseEntity<BookResponse> getById(@PathVariable long id, HttpServletRequest request) {
		adminAccess.require(request);
		return ResponseEntity.ok(BookResponse.from(bookAdminService.getById(id)));
	}

	@PostMapping
	public ResponseEntity<BookResponse> add(
			@Valid @RequestBody BookRequest book, HttpServletRequest request) {
		elec5619_lab07_group02.bookStore.model.User admin = adminAccess.require(request);
		if ("EBOOK".equalsIgnoreCase(book.bookType())) {
			throw BookAdminException.invalidDigitalBook("Select eBook and attach an EPUB on the Add Book page.");
		}
		if ("AUDIOBOOK".equalsIgnoreCase(book.bookType())) {
			throw BookAdminException.invalidDigitalBook("Select Audiobook and attach an audio file on the Add Book page.");
		}
		String isbn = BookProviderClient.cleanIsbn(book.isbn13());
		if (BookProviderClient.isValidIsbn13(isbn)) {
			String classified = bookAdminService.classifyIsbn(isbn);
			if ("EBOOK".equals(classified)) {
				throw BookAdminException.invalidDigitalBook("This ISBN is an eBook. Select eBook on the Add Book page.");
			}
			if ("AUDIOBOOK".equals(classified)) {
				throw BookAdminException.invalidDigitalBook("This ISBN is an audiobook. Select Audiobook on the Add Book page.");
			}
		}

		return ResponseEntity.status(HttpStatus.CREATED)
				.body(BookResponse.from(bookAdminService.add(book, admin)));
	}

	@PostMapping("/digital/upload-url")
	public ResponseEntity<PresignedUploadResponse> createPresignedUpload(
			@Valid @RequestBody PresignedUploadRequest presignedRequest,
			HttpServletRequest request) {
		elec5619_lab07_group02.bookStore.model.User admin = adminAccess.require(request);
		return ResponseEntity.ok(bookAdminService.createPresignedUpload(presignedRequest, admin));
	}

	@PostMapping("/digital")
	public ResponseEntity<BookResponse> addDigital(
			@Valid @RequestBody DigitalBookUploadRequest book,
			HttpServletRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(BookResponse.from(bookAdminService.addDigital(book, adminAccess.require(request))));
	}

	@PutMapping("/{id}")
	public ResponseEntity<BookResponse> update(
			@PathVariable long id,
			@Valid @RequestBody BookRequest book,
			HttpServletRequest request) {
		adminAccess.require(request);
		return ResponseEntity.ok(BookResponse.from(bookAdminService.update(id, book)));
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> remove(@PathVariable long id, HttpServletRequest request) {
		adminAccess.require(request);

		bookAdminService.remove(id);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/{editionId}/copies")
	public ResponseEntity<PageResponse<AdminCopyResponse>> listCopies(
			@PathVariable long editionId,
			@RequestParam(required = false) Long copyId,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "50") int size,
			HttpServletRequest request) {
		adminAccess.require(request);
		Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size), Sort.by(Sort.Direction.DESC, "createdAt"));
		return ResponseEntity.ok(PageResponse.from(bookAdminService.listCopiesForEdition(editionId, copyId, pageable)));
	}

	@PostMapping("/{editionId}/copies")
	public ResponseEntity<Void> addCopies(
			@PathVariable long editionId,
			@Valid @RequestBody List<CopyRequest> copyRequests,
			HttpServletRequest request) {
		elec5619_lab07_group02.bookStore.model.User admin = adminAccess.require(request);
		bookAdminService.addCopiesForEdition(editionId, admin, copyRequests);
		return ResponseEntity.status(HttpStatus.CREATED).build();
	}

	@PatchMapping("/{editionId}/copies")
	public ResponseEntity<Map<String, String>> updateCopies(
			@PathVariable long editionId,
			@Valid @RequestBody UpdateCopiesRequest updateRequest,
			HttpServletRequest request) {
		adminAccess.require(request);
		bookAdminService.updateCopies(editionId, updateRequest);
		return ResponseEntity.ok(Map.of("message", "Copies updated successfully"));
	}

	@DeleteMapping("/{editionId}/copies")
	public ResponseEntity<Void> removeCopies(
			@PathVariable long editionId,
			@Valid @RequestBody BatchDeleteCopiesRequest deleteRequest,
			HttpServletRequest request) {
		adminAccess.require(request);
		bookAdminService.batchDeleteCopies(editionId, deleteRequest.copyIds());
		return ResponseEntity.noContent().build();
	}
}
