package elec5619_lab07_group02.bookStore.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import elec5619_lab07_group02.bookStore.model.BookCopy;

public interface BookCopyRepository extends JpaRepository<BookCopy, Long> {
	@org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT c FROM BookCopy c WHERE c.edition.id IN :editionIds AND c.status = elec5619_lab07_group02.bookStore.model.BookCopy.Status.AVAILABLE ORDER BY c.id")
	List<BookCopy> findAvailableForUpdate(@Param("editionIds") List<Long> editionIds);

	@Query("SELECT c FROM BookCopy c JOIN FETCH c.edition JOIN FETCH c.uploadedBy")
	List<BookCopy> findAllWithDetails(Sort sort);

	@Query("""
			SELECT c.edition.id AS editionId,
			       c.isNew AS isNew,
			       c.buyPrice AS buyPrice,
			       c.rentPrice AS rentPrice,
			       CASE WHEN u.role = elec5619_lab07_group02.bookStore.model.User.Role.ADMIN THEN true ELSE false END AS platformUpload,
			       COUNT(c) AS amount
			FROM BookCopy c
			LEFT JOIN c.uploadedBy u
			WHERE c.edition.id IN :editionIds
			  AND c.status = elec5619_lab07_group02.bookStore.model.BookCopy.Status.AVAILABLE
			GROUP BY c.edition.id, c.isNew, c.buyPrice, c.rentPrice, u.role
			""")
	List<CopyGroupCount> findAvailableCopyGroups(@Param("editionIds") Collection<Long> editionIds);

	List<BookCopy> findByEditionIdAndIsNewAndStatus(
        Long editionId, boolean isNew, BookCopy.Status status);

	@Query(
		value = "SELECT c FROM BookCopy c JOIN FETCH c.edition JOIN FETCH c.uploadedBy WHERE c.edition.id = :editionId AND (:copyId IS NULL OR c.id = :copyId)",
		countQuery = "SELECT count(c) FROM BookCopy c WHERE c.edition.id = :editionId AND (:copyId IS NULL OR c.id = :copyId)"
	)
	Page<BookCopy> findByEditionIdWithDetails(@Param("editionId") Long editionId, @Param("copyId") Long copyId, Pageable pageable);

	List<BookCopy> findByIdInAndEditionId(Collection<Long> ids, Long editionId);
}
