package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.provider.BookProviderClient;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

class BookCoverMigrationListenerTest {

	private BookEditionRepository editions;
	private BookProviderClient provider;
	private S3StorageService s3StorageService;
	private BookCoverMigrationListener listener;

	@BeforeEach
	void setUp() {
		editions = mock(BookEditionRepository.class);
		provider = mock(BookProviderClient.class);
		s3StorageService = mock(S3StorageService.class);
		listener = new BookCoverMigrationListener(editions, provider, s3StorageService);
	}

	@Test
	void syncExistingBookCoversSkipsWhenS3NotConfigured() {
		when(s3StorageService.isConfigured()).thenReturn(false);

		listener.syncExistingBookCovers();

		verify(editions, never()).findAll();
	}

	@Test
	void syncExistingBookCoversSkipsWhenCoverAlreadyValidInS3() {
		when(s3StorageService.isConfigured()).thenReturn(true);
		BookEdition edition = new BookEdition("Existing Book");
		edition.setIsbn13("9780593135204");
		edition.setCoverImage("/api/books/covers/9780593135204.jpg");
		when(editions.findAll()).thenReturn(List.of(edition));
		when(s3StorageService.hasValidCover("covers/9780593135204.jpg")).thenReturn(true);

		listener.syncExistingBookCovers();

		verify(provider, never()).findByIsbn(any());
		verify(editions, never()).save(any());
	}

	@Test
	void syncExistingBookCoversDownloadsAndSavesCoverWhenMissing() {
		when(s3StorageService.isConfigured()).thenReturn(true);
		BookEdition edition = new BookEdition("Existing Book");
		edition.setIsbn13("9780593135204");
		edition.setCoverImage(null);
		when(editions.findAll()).thenReturn(List.of(edition));
		when(s3StorageService.hasValidCover("covers/9780593135204.jpg")).thenReturn(false);

		BookCandidateDto candidate = new BookCandidateDto(
				"Existing Book", List.of("Author"), "9780593135204", null,
				null, null, "https://openlibrary.org/cover.jpg", null, null, "OpenLibrary");
		when(provider.findByIsbn("9780593135204")).thenReturn(Optional.of(candidate));
		when(s3StorageService.uploadImageFromUrl("https://openlibrary.org/cover.jpg", "9780593135204"))
				.thenReturn("/api/books/covers/9780593135204.jpg");

		listener.syncExistingBookCovers();

		verify(s3StorageService).uploadImageFromUrl("https://openlibrary.org/cover.jpg", "9780593135204");
		verify(editions).save(edition);
		assertThat(edition.getCoverImage()).isEqualTo("/api/books/covers/9780593135204.jpg");
	}
}
