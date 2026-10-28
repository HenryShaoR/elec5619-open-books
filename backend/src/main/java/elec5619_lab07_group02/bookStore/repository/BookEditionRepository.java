package elec5619_lab07_group02.bookStore.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import elec5619_lab07_group02.bookStore.model.BookEdition;

public interface BookEditionRepository extends JpaRepository<BookEdition, Long> {

	Optional<BookEdition> findByIsbn13(String isbn13);

	boolean existsByIsbn13(String isbn13);

	boolean existsByIsbn13AndIdNot(String isbn13, Long id);

	@Query("SELECT e FROM BookEdition e LEFT JOIN FETCH e.authors WHERE e.isbn13 = :isbn")
	Optional<BookEdition> findByIsbn13WithAuthors(@Param("isbn") String isbn);

	default Optional<BookEdition> findByIsbnAny(String isbn) {
		if (isbn == null || isbn.isBlank()) {
			return Optional.empty();
		}
		String cleaned = elec5619_lab07_group02.bookStore.provider.BookProviderClient.cleanIsbn(isbn);
		if (cleaned == null) {
			return Optional.empty();
		}
		String target = elec5619_lab07_group02.bookStore.provider.BookProviderClient.isValidIsbn10(cleaned)
				? elec5619_lab07_group02.bookStore.provider.BookProviderClient.isbn10ToIsbn13(cleaned)
				: cleaned;
		return findByIsbn13WithAuthors(target);
	}

	@Query("SELECT DISTINCT e FROM BookEdition e LEFT JOIN FETCH e.authors JOIN e.tags t WHERE t IN :tags")
	java.util.List<BookEdition> findByTagsIn(@Param("tags") java.util.Collection<elec5619_lab07_group02.bookStore.model.BookTag> tags);

	@Query("SELECT DISTINCT e FROM BookEdition e LEFT JOIN FETCH e.authors WHERE (e.bookType IN ('EBOOK', 'AUDIOBOOK') AND e.url IS NOT NULL) OR EXISTS (SELECT 1 FROM BookCopy c WHERE c.edition = e AND c.status = elec5619_lab07_group02.bookStore.model.BookCopy.Status.AVAILABLE)")
	java.util.List<BookEdition> findAvailable(Sort sort);

	@Query("SELECT e FROM BookEdition e WHERE e.id <> :id AND ((e.bookType IN ('EBOOK', 'AUDIOBOOK') AND e.url IS NOT NULL) OR EXISTS (SELECT 1 FROM BookCopy c WHERE c.edition = e AND c.status = elec5619_lab07_group02.bookStore.model.BookCopy.Status.AVAILABLE))")
	java.util.List<BookEdition> findAvailableExcluding(@Param("id") Long id, Pageable pageable);

	@Query("SELECT DISTINCT e FROM BookEdition e LEFT JOIN FETCH e.authors WHERE ((e.bookType IN ('EBOOK', 'AUDIOBOOK') AND e.url IS NOT NULL) OR EXISTS (SELECT 1 FROM BookCopy c WHERE c.edition = e AND c.status = elec5619_lab07_group02.bookStore.model.BookCopy.Status.AVAILABLE)) AND (:search IS NULL OR :search = '' OR LOWER(e.title) LIKE LOWER(CONCAT('%', :search, '%')) OR e.isbn13 LIKE CONCAT('%', :search, '%') OR EXISTS (SELECT 1 FROM e.authors a WHERE LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%'))))")
	java.util.List<BookEdition> searchAvailable(@Param("search") String search, Sort sort);

	@Query("SELECT DISTINCT e FROM BookEdition e LEFT JOIN FETCH e.authors")
	java.util.List<BookEdition> findAllWithAuthors(Sort sort);

	@Query(
		value = "SELECT e FROM BookEdition e WHERE (:search IS NULL OR :search = '' OR LOWER(e.title) LIKE LOWER(CONCAT('%', :search, '%')) OR e.isbn13 LIKE CONCAT('%', :search, '%') OR EXISTS (SELECT 1 FROM e.authors a WHERE LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%'))))",
		countQuery = "SELECT count(e) FROM BookEdition e WHERE (:search IS NULL OR :search = '' OR LOWER(e.title) LIKE LOWER(CONCAT('%', :search, '%')) OR e.isbn13 LIKE CONCAT('%', :search, '%') OR EXISTS (SELECT 1 FROM e.authors a WHERE LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%'))))"
	)
	Page<BookEdition> searchAdmin(@Param("search") String search, Pageable pageable);

	@Query(
		value = "SELECT e FROM BookEdition e WHERE " +
				"((e.bookType IN ('EBOOK', 'AUDIOBOOK') AND e.url IS NOT NULL) OR EXISTS (SELECT 1 FROM BookCopy c WHERE c.edition = e AND c.status = elec5619_lab07_group02.bookStore.model.BookCopy.Status.AVAILABLE)) " +
				"AND (:search IS NULL OR :search = '' OR LOWER(e.title) LIKE LOWER(CONCAT('%', :search, '%')) OR e.isbn13 LIKE CONCAT('%', :search, '%') OR EXISTS (SELECT 1 FROM e.authors a WHERE LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%')))) " +
				"AND (:format IS NULL OR :format = '' OR :format = 'all' OR (:format = 'ebook' AND UPPER(e.bookType) = 'EBOOK') OR (:format = 'audiobook' AND UPPER(e.bookType) = 'AUDIOBOOK') OR (:format = 'paper' AND (e.bookType IS NULL OR UPPER(e.bookType) NOT IN ('EBOOK', 'AUDIOBOOK'))))",
		countQuery = "SELECT count(e) FROM BookEdition e WHERE " +
				"((e.bookType IN ('EBOOK', 'AUDIOBOOK') AND e.url IS NOT NULL) OR EXISTS (SELECT 1 FROM BookCopy c WHERE c.edition = e AND c.status = elec5619_lab07_group02.bookStore.model.BookCopy.Status.AVAILABLE)) " +
				"AND (:search IS NULL OR :search = '' OR LOWER(e.title) LIKE LOWER(CONCAT('%', :search, '%')) OR e.isbn13 LIKE CONCAT('%', :search, '%') OR EXISTS (SELECT 1 FROM e.authors a WHERE LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%')))) " +
				"AND (:format IS NULL OR :format = '' OR :format = 'all' OR (:format = 'ebook' AND UPPER(e.bookType) = 'EBOOK') OR (:format = 'audiobook' AND UPPER(e.bookType) = 'AUDIOBOOK') OR (:format = 'paper' AND (e.bookType IS NULL OR UPPER(e.bookType) NOT IN ('EBOOK', 'AUDIOBOOK'))))"
	)
	Page<BookEdition> findAvailablePaginated(
			@Param("search") String search,
			@Param("format") String format,
			Pageable pageable
	);

	@Query(
		value = "SELECT e FROM BookEdition e WHERE " +
				"EXISTS (SELECT 1 FROM UserBookshelf b WHERE b.id.userId = :userId AND b.id.editionId = e.id) " +
				"AND (:search IS NULL OR :search = '' OR LOWER(e.title) LIKE LOWER(CONCAT('%', :search, '%')) OR e.isbn13 LIKE CONCAT('%', :search, '%') OR EXISTS (SELECT 1 FROM e.authors a WHERE LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%')))) " +
				"AND (:format IS NULL OR :format = '' OR :format = 'all' OR (:format = 'ebook' AND UPPER(e.bookType) = 'EBOOK') OR (:format = 'audiobook' AND UPPER(e.bookType) = 'AUDIOBOOK') OR (:format = 'paper' AND (e.bookType IS NULL OR UPPER(e.bookType) NOT IN ('EBOOK', 'AUDIOBOOK'))))",
		countQuery = "SELECT count(e) FROM BookEdition e WHERE " +
				"EXISTS (SELECT 1 FROM UserBookshelf b WHERE b.id.userId = :userId AND b.id.editionId = e.id) " +
				"AND (:search IS NULL OR :search = '' OR LOWER(e.title) LIKE LOWER(CONCAT('%', :search, '%')) OR e.isbn13 LIKE CONCAT('%', :search, '%') OR EXISTS (SELECT 1 FROM e.authors a WHERE LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%')))) " +
				"AND (:format IS NULL OR :format = '' OR :format = 'all' OR (:format = 'ebook' AND UPPER(e.bookType) = 'EBOOK') OR (:format = 'audiobook' AND UPPER(e.bookType) = 'AUDIOBOOK') OR (:format = 'paper' AND (e.bookType IS NULL OR UPPER(e.bookType) NOT IN ('EBOOK', 'AUDIOBOOK'))))"
	)
	Page<BookEdition> findBookshelfPaginated(
			@Param("userId") Long userId,
			@Param("search") String search,
			@Param("format") String format,
			Pageable pageable
	);
}
