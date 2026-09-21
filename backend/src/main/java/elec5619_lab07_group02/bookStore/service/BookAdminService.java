package elec5619_lab07_group02.bookStore.service;

import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.request.BookRequest;
import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;
import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.model.Author;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.provider.BookProviderClient;
import elec5619_lab07_group02.bookStore.repository.AuthorRepository;
import elec5619_lab07_group02.bookStore.repository.BookCopyRepository;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.dto.response.AdminCopyResponse;

/**
 * The catalogue half of the admin console: what books exist on the platform.
 *
 * <p>This manages editions, not copies. Adding a book here says "this title
 * exists and here is its cover and blurb"; it does not put anybody's
 * second-hand copy up for sale, which is what {@code book_copies} is for.
 */
@Service
public class BookAdminService {

	private static final Logger log = LoggerFactory.getLogger(BookAdminService.class);

	private final BookEditionRepository editions;
	private final BookCopyRepository copies;
	private final AuthorRepository authors;
	private final BookProviderClient bookProviderClient;
	private final S3StorageService s3StorageService;
	private final elec5619_lab07_group02.bookStore.repository.UserRepository users;

	public BookAdminService(
			BookEditionRepository editions,
			BookCopyRepository copies,
			AuthorRepository authors,
			BookProviderClient bookProviderClient,
			S3StorageService s3StorageService,
			elec5619_lab07_group02.bookStore.repository.UserRepository users) {
		this.editions = editions;
		this.copies = copies;
		this.authors = authors;
		this.bookProviderClient = bookProviderClient;
		this.s3StorageService = s3StorageService;
		this.users = users;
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
			Optional<BookEdition> local = editions.findByIsbnAny(cleaned);
			if (local.isPresent()) {
				return List.of(mapToLocalCandidate(local.get()));
			}
			return bookProviderClient.findByIsbn(cleaned).map(List::of).orElse(List.of());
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

		Optional<BookEdition> local = editions.findByIsbnAny(cleaned);
		if (local.isPresent()) {
			return Optional.of(mapToLocalCandidate(local.get()));
		}

		return bookProviderClient.findByIsbn(cleaned);
	}

	private BookCandidateDto mapToLocalCandidate(BookEdition edition) {
		String year = null;
		if (edition.getPublishDate() != null) {
			year = String.valueOf(edition.getPublishDate().atZone(ZoneOffset.UTC).getYear());
		}

		return new BookCandidateDto(
				edition.getTitle(),
				edition.getAuthors().stream().map(Author::getName).toList(),
				edition.getIsbn13(),
				edition.getIsbn10(),
				edition.getPageNumber(),
				edition.getDescription(),
				edition.getCoverImage(),
				year,
				edition.getPublisher(),
				"Local Database");
	}

	/** The whole catalogue, newest first. Unpaged while it is small. */
	@Transactional(readOnly = true)
	public List<BookEdition> list() {
		return editions.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
	}

	@Transactional
	public BookEdition add(BookRequest request) {
		String isbn13 = blankToNull(request.isbn13());

		BookEdition edition;

		if (isbn13 != null && editions.existsByIsbn13(isbn13)) {
			// Instead of throwing an error, retrieve the existing edition
			edition = editions.findByIsbn13(isbn13).orElseThrow();
		} else {
			String rawCover = blankToNull(request.coverImage());
			String storedCover = rawCover;
			if (rawCover != null && s3StorageService.isConfigured()) {
				String fileId = isbn13 != null ? isbn13 : "book_" + System.currentTimeMillis();
				storedCover = s3StorageService.uploadImageFromUrl(rawCover, fileId);
			}

			edition = new BookEdition(request.title().trim());
			edition.setIsbn13(isbn13);
			edition.setIsbn10(blankToNull(request.isbn10()));
			edition.setPrice(request.price());
			edition.setBookType(blankToNull(request.bookType()));
			edition.setPageNumber(request.pageNumber());
			edition.setDescription(blankToNull(request.description()));
			edition.setCoverImage(storedCover);
			edition.setAuthors(resolveAuthors(request.authors()));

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
				// Save as a JSON string to match the JSONB column
				edition.setPublisher("\"" + publisher.replace("\"", "\\\"") + "\"");
			}
		}

		if (request.copies() != null && !request.copies().isEmpty()) {
			// Find an admin user to assign as the uploader for these platform copies.
			elec5619_lab07_group02.bookStore.model.User platformAdmin = users.findAll().stream()
					.filter(u -> u.getRole() == elec5619_lab07_group02.bookStore.model.User.Role.ADMIN)
					.findFirst()
					.orElseThrow(() -> new IllegalStateException("No ADMIN user found in database to assign as platform uploader."));

			for (elec5619_lab07_group02.bookStore.dto.request.CopyRequest cr : request.copies()) {
				for (int i = 0; i < cr.amount(); i++) {
					edition.getCopies().add(new elec5619_lab07_group02.bookStore.model.BookCopy(
							edition, platformAdmin, cr.isNew(), cr.buyPrice(), cr.rentPrice()));
				}
			}
		}

		try {
			BookEdition saved = editions.saveAndFlush(edition);
			log.info("Added edition {} — {}", saved.getId(), saved.getTitle());
			return saved;
		} catch (DataIntegrityViolationException e) {
			// Two admins adding the same ISBN at once: both passed the check
			// above, and the unique index decides.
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
			// book_copies points here with no ON DELETE rule, so the database
			// refuses rather than orphaning someone's listing.
			throw BookAdminException.stillHasCopies();
		}

		log.info("Removed edition {} — {}", editionId, edition.getTitle());
	}

	/**
	 * Automatically syncs missing covers for existing database books by checking
	 * OpenLibrary for their jacket cover and uploading to S3.
	 */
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

	/**
	 * Turns author names into rows, reusing any that already exist.
	 *
	 * <p>Matching is case-insensitive, so re-typing a name in different case
	 * does not slowly fill the table with near-duplicates.
	 */
	private Set<Author> resolveAuthors(List<String> names) {
		Set<Author> resolved = new LinkedHashSet<>();
		for (String raw : names) {
			String name = raw.trim();
			resolved.add(authors.findByNameIgnoringCase(name)
					.orElseGet(() -> authors.save(new Author(name))));
		}
		return resolved;
	}

	@Transactional(readOnly = true)
	public List<AdminCopyResponse> listCopies() {
		return copies.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
				.map(AdminCopyResponse::from)
				.toList();
	}

	@Transactional
	public void removeCopy(long copyId) {
		elec5619_lab07_group02.bookStore.model.BookCopy copy = copies.findById(copyId)
				.orElseThrow(BookAdminException::notFound);
		copies.delete(copy);
		log.info("Removed copy {} of edition {}", copyId, copy.getEdition().getTitle());
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
