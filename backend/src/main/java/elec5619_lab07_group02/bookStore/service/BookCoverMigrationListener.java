package elec5619_lab07_group02.bookStore.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.provider.BookProviderClient;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

/**
 * Startup task: automatically syncs missing covers for existing database books by checking
 * OpenLibrary for their jacket cover and uploading to S3.
 */
@Component
public class BookCoverMigrationListener {

	private static final Logger log = LoggerFactory.getLogger(BookCoverMigrationListener.class);

	private final BookEditionRepository editions;
	private final BookProviderClient bookProviderClient;
	private final S3StorageService s3StorageService;

	public BookCoverMigrationListener(
			BookEditionRepository editions,
			BookProviderClient bookProviderClient,
			S3StorageService s3StorageService) {
		this.editions = editions;
		this.bookProviderClient = bookProviderClient;
		this.s3StorageService = s3StorageService;
	}

	@EventListener(ApplicationReadyEvent.class)
	@Transactional
	public void syncExistingBookCovers() {
		if (!s3StorageService.isConfigured()) {
			return;
		}

		try {
			List<BookEdition> existing = editions.findAll();
			for (BookEdition edition : existing) {
				String isbn = edition.getIsbn13();
				if (isbn == null || isbn.isBlank()) {
					continue;
				}

				String s3Key = "covers/" + isbn + ".jpg";
				boolean hasValidS3 = s3StorageService.hasValidCover(s3Key);

				if (!hasValidS3) {
					log.info("Checking OpenLibrary cover for existing book '{}' (ISBN: {})...",
							edition.getTitle(), isbn);
					bookProviderClient.findByIsbn(isbn).ifPresent(candidate -> {
						if (candidate.coverImage() != null) {
							String s3Url = s3StorageService.uploadImageFromUrl(candidate.coverImage(), isbn);
							if (s3Url != null && !s3Url.equals(candidate.coverImage())) {
								edition.setCoverImage(s3Url);
								editions.save(edition);
								log.info("Migrated cover for book '{}' to S3: {}", edition.getTitle(), s3Url);
							}
						}
					});
				}
			}
		} catch (Exception e) {
			log.warn("Failed to complete existing book covers migration: {}", e.getMessage());
		}
	}
}
