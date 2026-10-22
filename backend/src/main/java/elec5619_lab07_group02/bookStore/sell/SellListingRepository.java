package elec5619_lab07_group02.bookStore.sell;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import elec5619_lab07_group02.bookStore.model.BookCopy;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface SellListingRepository extends JpaRepository<BookCopy, Long> {

	@Query("select c from BookCopy c join fetch c.edition where c.uploadedBy.id = :sellerId order by c.createdAt desc, c.id desc")
	List<BookCopy> findMine(@Param("sellerId") Long sellerId);

	@Query("select c from BookCopy c join fetch c.edition where c.edition.id = :editionId and c.status = elec5619_lab07_group02.bookStore.model.BookCopy.Status.AVAILABLE order by c.buyPrice, c.id")
	List<BookCopy> findAvailableByEditionId(@Param("editionId") Long editionId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from BookCopy c join fetch c.edition join fetch c.uploadedBy where c.id = :copyId")
	Optional<BookCopy> lockById(@Param("copyId") Long copyId);
}
