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
	void getCoverImageRedirectsToPresignedUrlWhenFound() {
		when(s3StorageService.generatePresignedGetUrl("covers/test.jpg", java.time.Duration.ofHours(1), null))
				.thenReturn(Optional.of("https://s3.example.com/open-book/covers/test.jpg?sig=123"));

		ResponseEntity<Void> response = controller.getCoverImage("test.jpg");

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
		assertThat(response.getHeaders().getLocation())
				.isEqualTo(java.net.URI.create("https://s3.example.com/open-book/covers/test.jpg?sig=123"));
		assertThat(response.getHeaders().getCacheControl()).isEqualTo("public, max-age=3600");
	}

	@Test
	void getCoverImageReturnsNotFoundWhenAbsent() {
		when(s3StorageService.generatePresignedGetUrl("covers/missing.jpg", java.time.Duration.ofHours(1), null))
				.thenReturn(Optional.empty());

		ResponseEntity<Void> response = controller.getCoverImage("missing.jpg");

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
	}
}
