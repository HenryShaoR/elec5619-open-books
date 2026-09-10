package elec5619_lab07_group02.bookStore.service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.request.BookRequest;
import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.model.Author;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.repository.AuthorRepository;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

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
	private final AuthorRepository authors;

	public BookAdminService(BookEditionRepository editions, AuthorRepository authors) {
		this.editions = editions;
		this.authors = authors;
	}

	/** The whole catalogue, newest first. Unpaged while it is small. */
	@Transactional(readOnly = true)
	public List<BookEdition> list() {
		return editions.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
	}

	@Transactional
	public BookEdition add(BookRequest request) {
		String isbn13 = blankToNull(request.isbn13());

		if (isbn13 != null && editions.existsByIsbn13(isbn13)) {
			throw BookAdminException.isbnAlreadyListed();
		}

		BookEdition edition = new BookEdition(request.title().trim());
		edition.setIsbn13(isbn13);
		edition.setIsbn10(blankToNull(request.isbn10()));
		edition.setPrice(request.price());
		edition.setBookType(blankToNull(request.bookType()));
		edition.setPageNumber(request.pageNumber());
		edition.setDescription(blankToNull(request.description()));
		edition.setCoverImage(blankToNull(request.coverImage()));
		edition.setAuthors(resolveAuthors(request.authors()));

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

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
