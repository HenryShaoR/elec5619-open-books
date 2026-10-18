package elec5619_lab07_group02.bookStore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import elec5619_lab07_group02.bookStore.service.S3StorageService;

class BookControllerTest {

	private S3StorageService s3StorageService;
	private BookController controller;

	@BeforeEach
	void setUp() {
		s3StorageService = mock(S3StorageService.class);
		controller = new BookController(s3StorageService);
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
