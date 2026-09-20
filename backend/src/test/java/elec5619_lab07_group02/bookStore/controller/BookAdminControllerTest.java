package elec5619_lab07_group02.bookStore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;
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
}
