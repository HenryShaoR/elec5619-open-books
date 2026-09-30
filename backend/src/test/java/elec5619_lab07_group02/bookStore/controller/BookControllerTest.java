package elec5619_lab07_group02.bookStore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import elec5619_lab07_group02.bookStore.dto.response.BookResponse;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.service.BookService;
import elec5619_lab07_group02.bookStore.service.S3StorageService;

class BookControllerTest {

	private BookService bookService;
	private S3StorageService s3StorageService;
	private BookController controller;

	@BeforeEach
	void setUp() {
		bookService = mock(BookService.class);
		s3StorageService = mock(S3StorageService.class);
		controller = new BookController(bookService, s3StorageService);
	}

	@Test
	void listAllReturnsBooksFromService() {
		BookEdition edition = new BookEdition("Clean Code");
		edition.setPrice(new BigDecimal("35.50"));
		when(bookService.listAll(null)).thenReturn(List.of(edition));

		ResponseEntity<List<BookResponse>> response = controller.list(null);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).hasSize(1);
		assertThat(response.getBody().get(0).title()).isEqualTo("Clean Code");
		assertThat(response.getBody().get(0).price()).isEqualByComparingTo("35.50");
	}

	@Test
	void getByIdReturnsBookWhenPresent() {
		BookEdition edition = new BookEdition("The Pragmatic Programmer");
		when(bookService.findById(42L)).thenReturn(Optional.of(edition));

		ResponseEntity<BookResponse> response = controller.getById(42L);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().title()).isEqualTo("The Pragmatic Programmer");
	}

	@Test
	void getByIdReturnsNotFoundWhenAbsent() {
		when(bookService.findById(999L)).thenReturn(Optional.empty());

		ResponseEntity<BookResponse> response = controller.getById(999L);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
	}

	@Test
	void getCoverImageReturnsStreamingBytesWhenFound() {
		byte[] mockBytes = new byte[] { 1, 2, 3, 4 };
		when(s3StorageService.getObject("test.jpg"))
				.thenReturn(Optional.of(new S3StorageService.StoredObject(mockBytes, "image/jpeg")));

		ResponseEntity<byte[]> response = controller.getCoverImage("test.jpg");

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getHeaders().getContentType().toString()).isEqualTo("image/jpeg");
		assertThat(response.getHeaders().getCacheControl()).isEqualTo("public, max-age=86400");
		assertThat(response.getBody()).isEqualTo(mockBytes);
	}

	@Test
	void getCoverImageReturnsNotFoundWhenAbsent() {
		when(s3StorageService.getObject("missing.jpg")).thenReturn(Optional.empty());

		ResponseEntity<byte[]> response = controller.getCoverImage("missing.jpg");

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
	}
}
