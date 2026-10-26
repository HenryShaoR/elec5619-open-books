package elec5619_lab07_group02.bookStore.service;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import elec5619_lab07_group02.bookStore.dto.request.BookRequest;
import elec5619_lab07_group02.bookStore.dto.request.CopyRequest;
import elec5619_lab07_group02.bookStore.dto.request.DigitalBookUploadRequest;
import elec5619_lab07_group02.bookStore.dto.request.PresignedUploadRequest;
import elec5619_lab07_group02.bookStore.dto.request.UpdateCopiesRequest;
import elec5619_lab07_group02.bookStore.dto.response.AdminCopyResponse;
import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;
import elec5619_lab07_group02.bookStore.dto.response.PresignedUploadResponse;
import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.DigitalAssetType;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.provider.BookProviderClient;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import java.time.Duration;

/**
 * The catalogue half of the admin console: what books exist on the platform.
 *
 * <p>This manages editions and coordinates with {@link AuthorService} and
 * {@link BookCopyService} for author and physical copy inventory.
 */
@Service
public class BookAdminService {

	private static final Logger log = LoggerFactory.getLogger(BookAdminService.class);

	private final BookEditionRepository editions;
	private final BookCopyService bookCopyService;
	private final AuthorService authorService;
	private final BookProviderClient bookProviderClient;
	private final S3StorageService s3StorageService;
	private final UserRepository users;
	private final BookFormatService formats;
	private final elec5619_lab07_group02.bookStore.ai.BookAiEnrichmentService aiEnrichmentService;
	private final BookCoverStorageService coverStorageService;

	@org.springframework.beans.factory.annotation.Autowired
	public BookAdminService(
			BookEditionRepository editions,
			BookCopyService bookCopyService,
			AuthorService authorService,
			BookProviderClient bookProviderClient,
			S3StorageService s3StorageService,
			UserRepository users,
			BookFormatService formats,
			elec5619_lab07_group02.bookStore.ai.BookAiEnrichmentService aiEnrichmentService,
			BookCoverStorageService coverStorageService) {
		this.editions = editions;
		this.bookCopyService = bookCopyService;
		this.authorService = authorService;
		this.bookProviderClient = bookProviderClient;
		this.s3StorageService = s3StorageService;
		this.users = users;
		this.formats = formats;
		this.aiEnrichmentService = aiEnrichmentService;
		this.coverStorageService = coverStorageService;
	}

	public BookAdminService(
			BookEditionRepository editions,
			BookCopyService bookCopyService,
			AuthorService authorService,
			BookProviderClient bookProviderClient,
			S3StorageService s3StorageService,
			UserRepository users,
			BookFormatService formats) {
		this(editions, bookCopyService, authorService, bookProviderClient, s3StorageService, users, formats, null, null);
	}

	@Transactional(readOnly = true)
	public String classifyIsbn(String rawIsbn) {
		String isbn = BookProviderClient.cleanIsbn(rawIsbn);
		if (!BookProviderClient.isValidIsbn10(isbn) && !BookProviderClient.isValidIsbn13(isbn)) {
			throw BookAdminException.invalidDigitalBook("Enter a valid ISBN-10 or ISBN-13.");
		}
		if (BookProviderClient.isValidIsbn10(isbn)) {
			isbn = BookProviderClient.isbn10ToIsbn13(isbn);
		}
		return formats.classifyIsbn(isbn);
	}

	/** Generates a presigned PUT URL and object key for direct client-to-S3 digital asset uploads. */
	public PresignedUploadResponse createPresignedUpload(PresignedUploadRequest request, User adminUser) {
		if (request == null || request.assetType() == null) {
			throw BookAdminException.invalidDigitalBook("Asset type is required.");
		}
		if (!s3StorageService.isConfigured()) {
			throw BookAdminException.storageUnavailable();
		}

		DigitalAssetType assetType = request.assetType();
		String extension = assetType.getDefaultExtension();
		if (request.filename() != null && request.filename().lastIndexOf('.') != -1) {
			String ext = request.filename().substring(request.filename().lastIndexOf('.')).toLowerCase(Locale.ROOT);
			if (ext.equals(".epub") || ext.equals(".mp3") || ext.equals(".m4b") || ext.equals(".jpg") || ext.equals(".jpeg") || ext.equals(".png") || ext.equals(".webp")) {
				extension = ext;
			}
		}

		String key = assetType.getPrefix() + UUID.randomUUID() + extension;
		String contentType = (request.contentType() != null && !request.contentType().isBlank())
				? request.contentType()
				: assetType.getDefaultContentType();

		Duration duration = Duration.ofMinutes(15);
		String uploadUrl = s3StorageService.generatePresignedPutUrl(key, contentType, duration)
				.orElseThrow(BookAdminException::storageUnavailable);

		String publicUrl = assetType == DigitalAssetType.COVER ? s3StorageService.getPublicOrProxyUrl(key) : null;
		return new PresignedUploadResponse(uploadUrl, key, publicUrl, duration.toSeconds());
	}

	/** Adds a digital asset (e.g. EPUB or Audiobook MP3/M4A/M4B) as an ordinary edition with book_type=EBOOK or AUDIOBOOK and a private S3 url key. */
	@Transactional
	public BookEdition addDigital(DigitalBookUploadRequest metadata, User adminUser) {
		if (metadata == null) {
			throw BookAdminException.invalidDigitalBook("Metadata is required.");
		}
		if (metadata.storageKey() == null || metadata.storageKey().isBlank()) {
			throw BookAdminException.invalidDigitalBook("Storage key is required. Upload the file to S3 first.");
		}
		String key = metadata.storageKey().trim();
		if (!key.startsWith("ebooks/") && !key.startsWith("audiobooks/")) {
			throw BookAdminException.invalidDigitalBook("Invalid storage key prefix.");
		}
		boolean isAudio = key.startsWith("audiobooks/");
		String derivedBookType = isAudio ? "AUDIOBOOK" : "EBOOK";

		if (!s3StorageService.isConfigured()) {
			throw BookAdminException.storageUnavailable();
		}
		if (!s3StorageService.doesObjectExist(key)) {
			throw BookAdminException.invalidDigitalBook("The uploaded digital book file was not found in storage.");
		}

		String isbn = BookProviderClient.cleanIsbn(metadata.isbn13());
		if (!BookProviderClient.isValidIsbn13(isbn)) {
			throw BookAdminException.invalidDigitalBook("A valid ISBN-13 is required for a digital edition.");
		}
		String classified = formats.classifyIsbn(isbn);
		if ("PAPER".equals(classified)) {
			throw BookAdminException.invalidDigitalBook("This ISBN is a paper book. Select Paper Book on the Add Book page.");
		}
		if (isAudio && "EBOOK".equals(classified)) {
			throw BookAdminException.invalidDigitalBook("This ISBN is an eBook. Select eBook on the Add Book page.");
		}
		if (!isAudio && "AUDIOBOOK".equals(classified)) {
			throw BookAdminException.invalidDigitalBook("This ISBN is an audiobook. Select Audiobook on the Add Book page.");
		}
		if (editions.existsByIsbn13(isbn)) throw BookAdminException.isbnAlreadyListed();
		if (metadata.buyPrice() == null) {
			throw BookAdminException.invalidDigitalBook("Enter a buy price for the " + (isAudio ? "audiobook." : "eBook."));
		}

		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if (status != STATUS_COMMITTED) {
					try { s3StorageService.deletePrivateObject(key); }
					catch (RuntimeException cleanupFailure) { log.warn("Could not remove digital asset after rollback", cleanupFailure); }
				}
			}
		});

		BookRequest request = new BookRequest(metadata.title(), metadata.authors(), isbn,
				metadata.buyPrice(), derivedBookType, metadata.pageNumber(),
				metadata.description(), metadata.coverImage(), metadata.publishYear(),
				metadata.publisher(), List.of(),
				metadata.tags() != null ? metadata.tags() : List.of());
		BookEdition edition = add(request, adminUser);
		edition.setUrl(key);
		return editions.saveAndFlush(edition);
	}

	/**
	 * Searches for candidate books:
	 * - If the query is an ISBN, checks the local database first. If found, returns it directly.
	 *   If not found in the local database, queries the external provider by ISBN.
	 * - If the query is free text (e.g. title/author), queries the external provider directly.
	 */
	@Transactional(readOnly = true)
	public List<BookCandidateDto> searchCandidates(String query, int limit) {
		if (query == null || query.trim().isEmpty()) {
			return List.of();
		}

		String trimmed = query.trim();
		String cleaned = BookProviderClient.cleanIsbn(trimmed);
		boolean isIsbn = cleaned != null && (BookProviderClient.isValidIsbn10(cleaned) || BookProviderClient.isValidIsbn13(cleaned));

		if (isIsbn) {
			String lookupIsbn = BookProviderClient.isValidIsbn10(cleaned)
					? BookProviderClient.isbn10ToIsbn13(cleaned)
					: cleaned;
			Optional<BookEdition> local = editions.findByIsbnAny(lookupIsbn);
			if (local.isPresent()) {
				return List.of(mapToLocalCandidate(local.get()));
			}
			Optional<BookCandidateDto> external = bookProviderClient.findByIsbn(lookupIsbn);
			if (external.isEmpty() && !lookupIsbn.equals(cleaned)) {
				external = bookProviderClient.findByIsbn(cleaned);
			}
			return external.map(List::of).orElse(List.of());
		}

		return bookProviderClient.search(trimmed, limit);
	}

	/**
	 * Direct candidate lookup by ISBN:
	 * Checks the local database first; if absent, falls back to the external provider.
	 */
	@Transactional(readOnly = true)
	public Optional<BookCandidateDto> lookupCandidateByIsbn(String isbn) {
		String cleaned = BookProviderClient.cleanIsbn(isbn);
		if (cleaned == null || (!BookProviderClient.isValidIsbn10(cleaned) && !BookProviderClient.isValidIsbn13(cleaned))) {
			return Optional.empty();
		}

		String lookupIsbn = BookProviderClient.isValidIsbn10(cleaned)
				? BookProviderClient.isbn10ToIsbn13(cleaned)
				: cleaned;
		Optional<BookEdition> local = editions.findByIsbnAny(lookupIsbn);
		if (local.isPresent()) {
			return Optional.of(mapToLocalCandidate(local.get()));
		}

		Optional<BookCandidateDto> external = bookProviderClient.findByIsbn(lookupIsbn);
		if (external.isEmpty() && !lookupIsbn.equals(cleaned)) {
			external = bookProviderClient.findByIsbn(cleaned);
		}
		return external;
	}

	private BookCandidateDto mapToLocalCandidate(BookEdition edition) {
		List<String> authors = edition.getAuthors().stream()
				.map(elec5619_lab07_group02.bookStore.model.Author::getName)
				.toList();

		String year = null;
		if (edition.getPublishDate() != null) {
			year = String.valueOf(edition.getPublishDate().atZone(java.time.ZoneOffset.UTC).getYear());
		}

		List<String> tags = (edition.getTags() != null)
				? edition.getTags().stream().map(elec5619_lab07_group02.bookStore.model.BookTag::name).toList()
				: List.of();

		return new BookCandidateDto(
				edition.getTitle(),
				authors,
				edition.getIsbn13(),
				edition.getPageNumber(),
				edition.getDescription(),
				edition.getCoverImage(),
				year,
				edition.getPublisher(),
				"Local Database",
				tags);
	}

	@Transactional(readOnly = true)
	public BookEdition getById(long id) {
		return editions.findById(id).orElseThrow(BookAdminException::notFound);
	}

	@Transactional(readOnly = true)
	public Page<BookEdition> list(String search, Pageable pageable) {
		return editions.searchAdmin(search, pageable);
	}

	/** The whole catalogue, newest first with authors eagerly loaded. */
	@Transactional(readOnly = true)
	public List<BookEdition> list() {
		return editions.findAllWithAuthors(Sort.by(Sort.Direction.DESC, "createdAt"));
	}

	@Transactional
	public BookEdition add(BookRequest request) {
		return add(request, null);
	}

	@Transactional
	public BookEdition add(BookRequest request, User adminUser) {
		String rawIsbn13 = blankToNull(request.isbn13());
		String cleanIsbn13 = BookProviderClient.cleanIsbn(rawIsbn13);
		if (cleanIsbn13 != null && BookProviderClient.isValidIsbn10(cleanIsbn13)) {
			cleanIsbn13 = BookProviderClient.isbn10ToIsbn13(cleanIsbn13);
		}
		String isbn13 = (cleanIsbn13 != null && BookProviderClient.isValidIsbn13(cleanIsbn13)) ? cleanIsbn13 : rawIsbn13;

		BookEdition edition;

		if (isbn13 != null && editions.existsByIsbn13(isbn13)) {
			if ("EBOOK".equalsIgnoreCase(request.bookType()) || "AUDIOBOOK".equalsIgnoreCase(request.bookType())) throw BookAdminException.isbnAlreadyListed();
			// Instead of throwing an error, retrieve the existing edition
			edition = editions.findByIsbn13(isbn13).orElseThrow();
			validateNotDigital(edition);
		} else {
			String rawCover = blankToNull(request.coverImage());

			String title = request.title().trim();
			if (title.length() > 200) {
				title = title.substring(0, 200).trim();
			}

			String bookType = blankToNull(request.bookType());
			if (bookType != null && bookType.length() > 20) {
				bookType = bookType.substring(0, 20);
			}

			Integer pageNumber = request.pageNumber();
			if (pageNumber != null && pageNumber <= 0) {
				pageNumber = null;
			}

			edition = new BookEdition(title);
			edition.setIsbn13(isbn13);
			edition.setPrice(request.price());
			edition.setBookType(bookType);
			edition.setPageNumber(pageNumber);
			edition.setDescription(blankToNull(request.description()));
			edition.setCoverImage(rawCover);
			edition.setAuthors(authorService.resolveAuthors(request.authors()));

			String publishYear = blankToNull(request.publishYear());
			if (publishYear != null) {
				try {
					int year = Integer.parseInt(publishYear);
					edition.setPublishDate(java.time.Instant.parse(year + "-01-01T00:00:00Z"));
				} catch (Exception e) {
					log.warn("Invalid publish year: {}", publishYear);
				}
			}

			String publisher = blankToNull(request.publisher());
			if (publisher != null) {
				edition.setPublisher(formatPublisherJson(publisher));
			}

			if (request.tags() != null && !request.tags().isEmpty()) {
				java.util.Set<elec5619_lab07_group02.bookStore.model.BookTag> resolvedTags = new java.util.LinkedHashSet<>();
				for (String rawTag : request.tags()) {
					elec5619_lab07_group02.bookStore.model.BookTag.fromString(rawTag).ifPresent(resolvedTags::add);
				}
				edition.setTags(resolvedTags);
			}
		}

		if (request.copies() != null && !request.copies().isEmpty()) {
			validateNotDigital(edition);
			User uploader = adminUser;
			if (uploader == null) {
				uploader = users.findFirstByRole(User.Role.ADMIN)
						.orElseThrow(() -> new IllegalStateException("No ADMIN user found in database to assign as platform uploader."));
			}
			bookCopyService.createCopies(edition, uploader, request.copies());
		}

		try {
			BookEdition saved = editions.saveAndFlush(edition);
			log.info("Added edition {} — {}", saved.getId(), saved.getTitle());
			triggerBackgroundCoverStorageIfAppropriate(saved);
			triggerAiEnrichmentIfAppropriate(saved);
			return saved;
		} catch (DataIntegrityViolationException e) {
			throw BookAdminException.isbnAlreadyListed();
		}
	}

	@Transactional
	public BookEdition update(long editionId, BookRequest request) {
		return update(editionId, request, null);
	}

	@Transactional
	public BookEdition update(long editionId, BookRequest request, User adminUser) {
		BookEdition edition = editions.findById(editionId)
				.orElseThrow(BookAdminException::notFound);

		String rawIsbn13 = blankToNull(request.isbn13());
		String cleanIsbn13 = BookProviderClient.cleanIsbn(rawIsbn13);
		if (cleanIsbn13 != null && BookProviderClient.isValidIsbn10(cleanIsbn13)) {
			cleanIsbn13 = BookProviderClient.isbn10ToIsbn13(cleanIsbn13);
		}
		String isbn13 = (cleanIsbn13 != null && BookProviderClient.isValidIsbn13(cleanIsbn13)) ? cleanIsbn13 : rawIsbn13;

		// Lock ISBN from admin editing
		if (edition.getIsbn13() != null && isbn13 != null && !edition.getIsbn13().equals(isbn13)) {
			throw BookAdminException.badRequest("ISBN cannot be modified.");
		}
		if (edition.getIsbn13() == null && isbn13 != null) {
			if (editions.existsByIsbn13AndIdNot(isbn13, editionId)) {
				throw BookAdminException.isbnAlreadyListed();
			}
			edition.setIsbn13(isbn13);
		}

		String title = request.title().trim();
		if (title.length() > 200) {
			title = title.substring(0, 200).trim();
		}

		String rawCover = blankToNull(request.coverImage());
		boolean coverChanged = !Objects.equals(rawCover, edition.getCoverImage());
		if (coverChanged) {
			edition.setCoverImage(rawCover);
		}

		Integer pageNumber = request.pageNumber();
		if (pageNumber != null && pageNumber <= 0) {
			pageNumber = null;
		}

		edition.setTitle(title);
		edition.setPrice(request.price());
		edition.setPageNumber(pageNumber);
		edition.setDescription(blankToNull(request.description()));
		if (request.authors() != null) {
			edition.setAuthors(authorService.resolveAuthors(request.authors()));
		}

		String reqBookType = blankToNull(request.bookType());
		if (reqBookType != null && (edition.getBookType() == null || "UNKNOWN".equalsIgnoreCase(edition.getBookType()))) {
			edition.setBookType(reqBookType.length() > 20 ? reqBookType.substring(0, 20) : reqBookType);
		}

		String publishYear = blankToNull(request.publishYear());
		if (publishYear != null) {
			try {
				int year = Integer.parseInt(publishYear);
				edition.setPublishDate(java.time.Instant.parse(year + "-01-01T00:00:00Z"));
			} catch (Exception e) {
				log.warn("Invalid publish year: {}", publishYear);
				edition.setPublishDate(null);
			}
		} else {
			edition.setPublishDate(null);
		}

		String publisher = blankToNull(request.publisher());
		if (publisher != null) {
			edition.setPublisher(formatPublisherJson(publisher));
		} else {
			edition.setPublisher(null);
		}

		if (request.tags() != null) {
			java.util.Set<elec5619_lab07_group02.bookStore.model.BookTag> resolvedTags = new java.util.LinkedHashSet<>();
			for (String rawTag : request.tags()) {
				elec5619_lab07_group02.bookStore.model.BookTag.fromString(rawTag).ifPresent(resolvedTags::add);
			}
			edition.setTags(resolvedTags);
		}

		if (request.copies() != null && !request.copies().isEmpty()) {
			validateNotDigital(edition);
			User uploader = adminUser;
			if (uploader == null) {
				uploader = users.findFirstByRole(User.Role.ADMIN)
						.orElseThrow(() -> new IllegalStateException("No ADMIN user found in database to assign as platform uploader."));
			}
			bookCopyService.createCopies(edition, uploader, request.copies());
		}

		try {
			BookEdition saved = editions.saveAndFlush(edition);
			log.info("Updated edition {} — {}", saved.getId(), saved.getTitle());
			if (coverChanged) {
				triggerBackgroundCoverStorageIfAppropriate(saved);
			}
			triggerAiEnrichmentIfAppropriate(saved);
			return saved;
		} catch (DataIntegrityViolationException e) {
			throw BookAdminException.isbnAlreadyListed();
		}
	}

	@Transactional
	public void remove(long editionId) {
		BookEdition edition = editions.findById(editionId)
				.orElseThrow(BookAdminException::notFound);

		try {
			editions.delete(edition);
			editions.flush();
		} catch (DataIntegrityViolationException e) {
			throw BookAdminException.stillHasCopies();
		}
		if (edition.isDigital() && edition.getUrl() != null) {
			String key = edition.getUrl();
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					try { s3StorageService.deletePrivateObject(key); }
					catch (RuntimeException cleanupFailure) { log.warn("Could not remove digital asset after catalogue deletion", cleanupFailure); }
				}
			});
		}

		log.info("Removed edition {} — {}", editionId, edition.getTitle());
	}

	@Transactional(readOnly = true)
	public Page<AdminCopyResponse> listCopiesForEdition(Long editionId, Long copyIdFilter, Pageable pageable) {
		BookEdition edition = editions.findById(editionId)
				.orElseThrow(BookAdminException::notFound);
		validateNotDigital(edition);
		return bookCopyService.listCopiesForEdition(editionId, copyIdFilter, pageable);
	}

	@Transactional
	public void addCopiesForEdition(Long editionId, User adminUser, List<CopyRequest> requests) {
		BookEdition edition = editions.findById(editionId)
				.orElseThrow(BookAdminException::notFound);
		validateNotDigital(edition);
		User uploader = adminUser;
		if (uploader == null) {
			uploader = users.findFirstByRole(User.Role.ADMIN)
					.orElseThrow(() -> new IllegalStateException("No ADMIN user found in database to assign as platform uploader."));
		}
		bookCopyService.createCopies(edition, uploader, requests);
		editions.save(edition);
	}

	@Transactional
	public void updateCopies(Long editionId, UpdateCopiesRequest req) {
		BookEdition edition = editions.findById(editionId)
				.orElseThrow(BookAdminException::notFound);
		validateNotDigital(edition);
		bookCopyService.updateCopies(editionId, req);
	}

	@Transactional
	public void batchDeleteCopies(Long editionId, List<Long> copyIds) {
		BookEdition edition = editions.findById(editionId)
				.orElseThrow(BookAdminException::notFound);
		validateNotDigital(edition);
		bookCopyService.batchDeleteCopies(editionId, copyIds);
	}

	private static void validateNotDigital(BookEdition edition) {
		if (edition.isDigital()) {
			throw BookAdminException.badRequest(edition.getFormatPlural() + " do not have physical copies.");
		}
	}

	@Transactional(readOnly = true)
	public List<AdminCopyResponse> listCopies() {
		return bookCopyService.listCopies();
	}

	@Transactional
	public void removeCopy(long copyId) {
		bookCopyService.removeCopy(copyId);
	}

	private static String formatPublisherJson(String publisher) {
		return "\"" + publisher.trim().replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	private void triggerAiEnrichmentIfAppropriate(BookEdition edition) {
		if (aiEnrichmentService == null || edition == null || edition.getId() == null) {
			return;
		}
		boolean needsDesc = (edition.getDescription() == null || edition.getDescription().isBlank());
		boolean needsTags = (edition.getTags() == null || edition.getTags().isEmpty());

		if (!needsDesc && !needsTags) {
			return;
		}

		Long editionId = edition.getId();
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					aiEnrichmentService.enrichBookInBackground(editionId);
				}
			});
		} else {
			aiEnrichmentService.enrichBookInBackground(editionId);
		}
	}

	private void triggerBackgroundCoverStorageIfAppropriate(BookEdition edition) {
		if (coverStorageService == null || edition == null || edition.getId() == null) {
			return;
		}
		String cover = edition.getCoverImage();
		if (cover == null || cover.isBlank() || s3StorageService == null || !s3StorageService.isConfigured() || s3StorageService.isInternalOrPublicUrl(cover)) {
			return;
		}
		Long editionId = edition.getId();
		String isbn13 = edition.getIsbn13();
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					coverStorageService.storeExternalCoverAsync(editionId, cover, isbn13);
				}
			});
		} else {
			coverStorageService.storeExternalCoverAsync(editionId, cover, isbn13);
		}
	}
}
