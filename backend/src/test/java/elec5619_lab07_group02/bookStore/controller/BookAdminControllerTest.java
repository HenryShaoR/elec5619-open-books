package elec5619_lab07_group02.bookStore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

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
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.DigitalAssetType;
import elec5619_lab07_group02.bookStore.provider.BookProviderClient;
import elec5619_lab07_group02.bookStore.security.AdminAccess;
import elec5619_lab07_group02.bookStore.service.BookAdminService;
import jakarta.servlet.http.HttpServletRequest;

class BookAdminControllerTest {

	private BookAdminService bookAdminService;
	private AdminAccess adminAccess;
	private BookAdminController controller;
	private HttpServletRequest request;

	@BeforeEach
	void setUp() {
		bookAdminService = mock(BookAdminService.class);
		adminAccess = mock(AdminAccess.class);
		request = mock(HttpServletRequest.class);
		controller = new BookAdminController(bookAdminService, adminAccess);
	}

	@Test
	void searchExternalDelegatesToService() {
		BookCandidateDto book = new BookCandidateDto(
				"Dune", List.of("Frank Herbert"), "9780441172719",
				896, null, "https://covers.openlibrary.org/b/id/1-L.jpg", "1965", "Chilton", "OpenLibrary");
		when(bookAdminService.searchCandidates("Dune", 5)).thenReturn(List.of(book));

		ResponseEntity<List<BookCandidateDto>> response = controller.searchExternal("Dune", 5, request);

		verify(adminAccess).require(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).containsExactly(book);
	}

	@Test
	void lookupByIsbnReturnsBookWhenFound() {
		BookCandidateDto book = new BookCandidateDto(
				"Dune", List.of("Frank Herbert"), "9780441172719",
				896, null, "https://covers.openlibrary.org/b/id/1-L.jpg", "1965", "Chilton", "OpenLibrary");
		when(bookAdminService.lookupCandidateByIsbn("9780441172719")).thenReturn(Optional.of(book));

		ResponseEntity<BookCandidateDto> response = controller.lookupByIsbn("9780441172719", request);

		verify(adminAccess).require(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).isEqualTo(book);
	}

	@Test
	void lookupByIsbnReturnsNotFoundWhenMissing() {
		when(bookAdminService.lookupCandidateByIsbn("9780000000000")).thenReturn(Optional.empty());

		ResponseEntity<BookCandidateDto> response = controller.lookupByIsbn("9780000000000", request);

		verify(adminAccess).require(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
	}

	@Test
	void listReturnsPagedEditions() {
		BookEdition edition = new BookEdition("Dune");
		ReflectionTestUtils.setField(edition, "id", 1L);
		when(bookAdminService.list(eq("Dune"), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(edition)));

		ResponseEntity<PageResponse<BookResponse>> response = controller.list("Dune", 0, 50, request);

		verify(adminAccess).require(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().content()).hasSize(1);
		assertThat(response.getBody().content().get(0).title()).isEqualTo("Dune");
	}

	@Test
	void getByIdReturnsEdition() {
		BookEdition edition = new BookEdition("Dune");
		ReflectionTestUtils.setField(edition, "id", 1L);
		when(bookAdminService.getById(1L)).thenReturn(edition);

		ResponseEntity<BookResponse> response = controller.getById(1L, request);

		verify(adminAccess).require(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().title()).isEqualTo("Dune");
	}

	@Test
	void addCreatesEdition() {
		elec5619_lab07_group02.bookStore.model.User admin =
				new elec5619_lab07_group02.bookStore.model.User("admin@test.com", "hash", "salt", "Admin");
		when(adminAccess.require(request)).thenReturn(admin);

		BookRequest bookReq = new BookRequest("Dune", List.of("Frank Herbert"), "9780441172719",
				new BigDecimal("20.00"), "PAPERBACK", 896, "Sci-Fi", "", "", "", List.of());
		BookEdition created = new BookEdition("Dune");
		ReflectionTestUtils.setField(created, "id", 1L);
		when(bookAdminService.add(bookReq, admin)).thenReturn(created);

		ResponseEntity<BookResponse> response = controller.add(bookReq, request);

		verify(adminAccess).require(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().title()).isEqualTo("Dune");
	}

	@Test
	void addRejectsAudiobookBookType() {
		elec5619_lab07_group02.bookStore.model.User admin =
				new elec5619_lab07_group02.bookStore.model.User("admin@test.com", "hash", "salt", "Admin");
		when(adminAccess.require(request)).thenReturn(admin);

		BookRequest bookReq = new BookRequest("Dune", List.of("Frank Herbert"), "9780441172719",
				new BigDecimal("20.00"), "AUDIOBOOK", 896, "Sci-Fi", "", "", "", List.of());

		assertThatThrownBy(() -> controller.add(bookReq, request))
				.isInstanceOf(elec5619_lab07_group02.bookStore.exception.BookAdminException.class)
				.hasMessageContaining("Select Audiobook and attach an audio file");
	}

	@Test
	void addRejectsAudiobookClassifiedIsbn() {
		elec5619_lab07_group02.bookStore.model.User admin =
				new elec5619_lab07_group02.bookStore.model.User("admin@test.com", "hash", "salt", "Admin");
		when(adminAccess.require(request)).thenReturn(admin);
		when(bookAdminService.classifyIsbn("9780441172719")).thenReturn("AUDIOBOOK");

		BookRequest bookReq = new BookRequest("Dune", List.of("Frank Herbert"), "9780441172719",
				new BigDecimal("20.00"), "PAPERBACK", 896, "Sci-Fi", "", "", "", List.of());

		assertThatThrownBy(() -> controller.add(bookReq, request))
				.isInstanceOf(elec5619_lab07_group02.bookStore.exception.BookAdminException.class)
				.hasMessageContaining("This ISBN is an audiobook");
	}

	@Test
	void updateUpdatesEdition() {
		BookRequest bookReq = new BookRequest("Dune Messiah", List.of("Frank Herbert"), "9780441172719",
				new BigDecimal("25.00"), "PAPERBACK", 300, "Sequel", "", "", "", List.of());
		BookEdition updated = new BookEdition("Dune Messiah");
		ReflectionTestUtils.setField(updated, "id", 1L);
		when(bookAdminService.update(1L, bookReq)).thenReturn(updated);

		ResponseEntity<BookResponse> response = controller.update(1L, bookReq, request);

		verify(adminAccess).require(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().title()).isEqualTo("Dune Messiah");
	}

	@Test
	void removeDeletesEdition() {
		ResponseEntity<Void> response = controller.remove(1L, request);

		verify(adminAccess).require(request);
		verify(bookAdminService).remove(1L);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
	}

	@Test
	void listCopiesReturnsAdminCopiesForEdition() {
		AdminCopyResponse copy = new AdminCopyResponse(1L, 10L, "Dune", "9780441172719", true,
				new BigDecimal("25.00"), null, "AVAILABLE", "admin@bookstore.com");
		when(bookAdminService.listCopiesForEdition(eq(10L), eq(1L), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of(copy)));

		ResponseEntity<PageResponse<AdminCopyResponse>> response = controller.listCopies(10L, 1L, 0, 50, request);

		verify(adminAccess).require(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().content()).containsExactly(copy);
	}

	@Test
	void addCopiesCreatesCopiesForEdition() {
		elec5619_lab07_group02.bookStore.model.User admin =
				new elec5619_lab07_group02.bookStore.model.User("admin@test.com", "hash", "salt", "Admin");
		when(adminAccess.require(request)).thenReturn(admin);
		List<CopyRequest> copyRequests = List.of(new CopyRequest(true, new BigDecimal("20.00"), null, 2));

		ResponseEntity<Void> response = controller.addCopies(10L, copyRequests, request);

		verify(adminAccess).require(request);
		verify(bookAdminService).addCopiesForEdition(10L, admin, copyRequests);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
	}

	@Test
	void updateCopiesUpdatesCopiesForEdition() {
		UpdateCopiesRequest req = new UpdateCopiesRequest(List.of(1L, 2L), true, new BigDecimal("30.00"), null, false);

		ResponseEntity<?> response = controller.updateCopies(10L, req, request);

		verify(adminAccess).require(request);
		verify(bookAdminService).updateCopies(10L, req);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
	}

	@Test
	void removeCopiesDeletesCopiesForEdition() {
		BatchDeleteCopiesRequest req = new BatchDeleteCopiesRequest(List.of(1L, 2L));

		ResponseEntity<Void> response = controller.removeCopies(10L, req, request);

		verify(adminAccess).require(request);
		verify(bookAdminService).batchDeleteCopies(10L, List.of(1L, 2L));
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
	}

	@Test
	void createPresignedUploadReturnsUploadUrl() {
		elec5619_lab07_group02.bookStore.model.User admin =
				new elec5619_lab07_group02.bookStore.model.User("admin@test.com", "hash", "salt", "Admin");
		when(adminAccess.require(request)).thenReturn(admin);

		PresignedUploadRequest req = new PresignedUploadRequest(DigitalAssetType.EBOOK, "book.epub", "application/epub+zip");
		PresignedUploadResponse res = new PresignedUploadResponse("https://s3.example.com/upload", "ebooks/uuid.epub", 900L);
		when(bookAdminService.createPresignedUpload(req, admin)).thenReturn(res);

		ResponseEntity<PresignedUploadResponse> response = controller.createPresignedUpload(req, request);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().uploadUrl()).isEqualTo("https://s3.example.com/upload");
		assertThat(response.getBody().storageKey()).isEqualTo("ebooks/uuid.epub");
	}

	@Test
	void addDigitalCreatesEdition() {
		elec5619_lab07_group02.bookStore.model.User admin =
				new elec5619_lab07_group02.bookStore.model.User("admin@test.com", "hash", "salt", "Admin");
		when(adminAccess.require(request)).thenReturn(admin);

		DigitalBookUploadRequest req = new DigitalBookUploadRequest("Dune", List.of("Frank Herbert"), "9780441172719",
				896, "Sci-Fi", "", "1965", "Chilton", new BigDecimal("15.00"), "ebooks/dune.epub");
		BookEdition created = new BookEdition("Dune");
		ReflectionTestUtils.setField(created, "id", 2L);
		when(bookAdminService.addDigital(req, admin)).thenReturn(created);

		ResponseEntity<BookResponse> response = controller.addDigital(req, request);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().title()).isEqualTo("Dune");
	}

	@Test
	void listTagsReturnsAllPredefinedTags() {
		var response = controller.listTags(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).isNotEmpty();
		assertThat(response.getBody()).anyMatch(m -> "SCIENCE_FICTION".equals(m.get("key")) && "Science Fiction".equals(m.get("label")));
	}
}
