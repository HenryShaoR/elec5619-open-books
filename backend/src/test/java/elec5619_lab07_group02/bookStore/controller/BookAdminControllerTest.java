package elec5619_lab07_group02.bookStore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.dto.request.BookRequest;
import elec5619_lab07_group02.bookStore.dto.response.AdminCopyResponse;
import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;
import elec5619_lab07_group02.bookStore.dto.response.BookResponse;
import elec5619_lab07_group02.bookStore.model.BookEdition;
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
				"Dune", List.of("Frank Herbert"), "9780441172719", "0441172717",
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
				"Dune", List.of("Frank Herbert"), "9780441172719", "0441172717",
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
	void listReturnsAllEditions() {
		BookEdition edition = new BookEdition("Dune");
		ReflectionTestUtils.setField(edition, "id", 1L);
		when(bookAdminService.list()).thenReturn(List.of(edition));

		ResponseEntity<List<BookResponse>> response = controller.list(request);

		verify(adminAccess).require(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).hasSize(1);
		assertThat(response.getBody().get(0).title()).isEqualTo("Dune");
	}

	@Test
	void addCreatesEdition() {
		elec5619_lab07_group02.bookStore.model.User admin =
				new elec5619_lab07_group02.bookStore.model.User("admin@test.com", "hash", "salt", "Admin");
		when(adminAccess.require(request)).thenReturn(admin);

		BookRequest bookReq = new BookRequest("Dune", List.of("Frank Herbert"), "9780441172719", "",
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
	void removeDeletesEdition() {
		ResponseEntity<Void> response = controller.remove(1L, request);

		verify(adminAccess).require(request);
		verify(bookAdminService).remove(1L);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
	}

	@Test
	void listCopiesReturnsAdminCopies() {
		AdminCopyResponse copy = new AdminCopyResponse(1L, 10L, "Dune", "9780441172719", true,
				new BigDecimal("25.00"), null, true, "admin@bookstore.com");
		when(bookAdminService.listCopies()).thenReturn(List.of(copy));

		ResponseEntity<List<AdminCopyResponse>> response = controller.listCopies(request);

		verify(adminAccess).require(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).containsExactly(copy);
	}

	@Test
	void removeCopyDeletesCopy() {
		ResponseEntity<Void> response = controller.removeCopy(100L, request);

		verify(adminAccess).require(request);
		verify(bookAdminService).removeCopy(100L);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
	}
}
