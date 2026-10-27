package elec5619_lab07_group02.bookStore.service;

import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

/**
 * Background service for downloading external cover images and uploading them to S3
 * asynchronously without blocking the user response.
 */
@Service
public class BookCoverStorageService {

	private static final Logger log = LoggerFactory.getLogger(BookCoverStorageService.class);

	private final BookEditionRepository editions;
	private final S3StorageService s3StorageService;

	public BookCoverStorageService(BookEditionRepository editions, S3StorageService s3StorageService) {
		this.editions = editions;
		this.s3StorageService = s3StorageService;
	}

	@Async
	@Transactional
	public CompletableFuture<Void> storeExternalCoverAsync(long editionId, String externalUrl, String isbn13) {
		if (externalUrl == null || externalUrl.isBlank() || s3StorageService == null || !s3StorageService.isConfigured()) {
			return CompletableFuture.completedFuture(null);
		}

		if (s3StorageService.isInternalOrPublicUrl(externalUrl)) {
			return CompletableFuture.completedFuture(null);
		}

		try {
			log.info("Starting background cover upload for edition {} from {}", editionId, externalUrl);
			String fileId = (isbn13 != null && !isbn13.isBlank())
					? isbn13
					: "book_" + editionId + "_" + System.currentTimeMillis();

			String s3Url = s3StorageService.uploadImageFromUrl(externalUrl, fileId);
			if (s3Url != null && !s3Url.equals(externalUrl)) {
				editions.findById(editionId).ifPresent(edition -> {
					edition.setCoverImage(s3Url);
					editions.save(edition);
					log.info("Updated cover for edition {} to S3 URL: {}", editionId, s3Url);
				});
			}
		} catch (Exception e) {
			log.warn("Failed background cover storage for edition {}: {}", editionId, e.getMessage());
		}

		return CompletableFuture.completedFuture(null);
	}
}
