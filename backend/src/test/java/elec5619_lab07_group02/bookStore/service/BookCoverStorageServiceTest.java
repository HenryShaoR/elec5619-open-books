package elec5619_lab07_group02.bookStore.service;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookCoverStorageServiceTest {

	@Mock
	private BookEditionRepository editions;

	@Mock
	private S3StorageService s3StorageService;

	private BookCoverStorageService service;

	@BeforeEach
	void setUp() {
		service = new BookCoverStorageService(editions, s3StorageService);
	}

	@Test
	void storeExternalCoverAsync_whenUnconfigured_completesImmediatelyWithoutUpload() {
		when(s3StorageService.isConfigured()).thenReturn(false);

		var future = service.storeExternalCoverAsync(1L, "https://example.com/cover.jpg", "9781234567890");

		assertThat(future).isCompleted();
		verify(s3StorageService, never()).uploadImageFromUrl(anyString(), anyString());
		verify(editions, never()).save(any());
	}

	@Test
	void storeExternalCoverAsync_whenAlreadyInternalUrl_doesNotReupload() {
		when(s3StorageService.isConfigured()).thenReturn(true);
		when(s3StorageService.isInternalOrPublicUrl("/api/books/covers/test.jpg")).thenReturn(true);

		var future = service.storeExternalCoverAsync(1L, "/api/books/covers/test.jpg", "9781234567890");

		assertThat(future).isCompleted();
		verify(s3StorageService, never()).uploadImageFromUrl(anyString(), anyString());
		verify(editions, never()).save(any());
	}

	@Test
	void storeExternalCoverAsync_whenExternalUrl_downloadsAndUploadsToS3AndSaves() {
		when(s3StorageService.isConfigured()).thenReturn(true);
		when(s3StorageService.isInternalOrPublicUrl("https://covers.openlibrary.org/123.jpg")).thenReturn(false);
		when(s3StorageService.uploadImageFromUrl("https://covers.openlibrary.org/123.jpg", "9781234567890"))
				.thenReturn("/api/books/covers/9781234567890.jpg");

		BookEdition edition = new BookEdition("Test Book");
		edition.setCoverImage("https://covers.openlibrary.org/123.jpg");
		when(editions.findById(1L)).thenReturn(Optional.of(edition));

		var future = service.storeExternalCoverAsync(1L, "https://covers.openlibrary.org/123.jpg", "9781234567890");

		assertThat(future).isCompleted();
		assertThat(edition.getCoverImage()).isEqualTo("/api/books/covers/9781234567890.jpg");
		verify(editions).save(edition);
	}

	@Test
	void storeExternalCoverAsync_whenUploadFailsOrReturnsSame_doesNotSave() {
		when(s3StorageService.isConfigured()).thenReturn(true);
		when(s3StorageService.isInternalOrPublicUrl("https://covers.openlibrary.org/123.jpg")).thenReturn(false);
		when(s3StorageService.uploadImageFromUrl("https://covers.openlibrary.org/123.jpg", "9781234567890"))
				.thenReturn("https://covers.openlibrary.org/123.jpg");

		var future = service.storeExternalCoverAsync(1L, "https://covers.openlibrary.org/123.jpg", "9781234567890");

		assertThat(future).isCompleted();
		verify(editions, never()).save(any());
	}
}

