package elec5619_lab07_group02.bookStore.repository;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import elec5619_lab07_group02.bookStore.model.BookCopy;

public interface BookCopyRepository extends JpaRepository<BookCopy, Long> {

	@Query("SELECT c FROM BookCopy c JOIN FETCH c.edition JOIN FETCH c.uploadedBy")
	List<BookCopy> findAllWithDetails(Sort sort);

	List<BookCopy> findByEditionIdAndIsNewAndAvailableTrue(
        Long editionId, boolean isNew);
}
