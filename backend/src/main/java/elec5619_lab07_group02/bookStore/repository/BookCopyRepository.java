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

	List<BookCopy> findByEditionIdAndIsNewAndStatus(
        Long editionId, boolean isNew, BookCopy.Status status);

	@Query(
		value = "SELECT c FROM BookCopy c JOIN FETCH c.edition JOIN FETCH c.uploadedBy WHERE c.edition.id = :editionId AND (:copyId IS NULL OR c.id = :copyId)",
		countQuery = "SELECT count(c) FROM BookCopy c WHERE c.edition.id = :editionId AND (:copyId IS NULL OR c.id = :copyId)"
	)
	Page<BookCopy> findByEditionIdWithDetails(@Param("editionId") Long editionId, @Param("copyId") Long copyId, Pageable pageable);

	List<BookCopy> findByIdInAndEditionId(Collection<Long> ids, Long editionId);
}
