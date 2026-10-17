package elec5619_lab07_group02.bookStore.repository;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import elec5619_lab07_group02.bookStore.model.BookCopy;

public interface BookCopyRepository extends JpaRepository<BookCopy, Long> {
	@org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT c FROM BookCopy c WHERE c.edition.id IN :editionIds AND c.available = true ORDER BY c.id")
	List<BookCopy> findAvailableForUpdate(@org.springframework.data.repository.query.Param("editionIds") List<Long> editionIds);

	@Query("SELECT c FROM BookCopy c JOIN FETCH c.edition JOIN FETCH c.uploadedBy")
	List<BookCopy> findAllWithDetails(Sort sort);

	List<BookCopy> findByEditionIdAndIsNewAndAvailableTrue(
        Long editionId, boolean isNew);
}
