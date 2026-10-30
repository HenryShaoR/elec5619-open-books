package elec5619_lab07_group02.bookStore.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import elec5619_lab07_group02.bookStore.model.UserBorrowedBook;

@Repository
public interface UserBorrowedBookRepository extends JpaRepository<UserBorrowedBook, Long> {

    boolean existsByUserId(Long userId);

    Optional<UserBorrowedBook> findByUserId(Long userId);

    @Modifying
    @Transactional
    @Query("DELETE FROM UserBorrowedBook u WHERE u.orderId = :orderId")
    void deleteByOrderId(Long orderId);

    @Modifying
    @Transactional
    @Query("DELETE FROM UserBorrowedBook u WHERE u.orderId = :orderId AND u.bookCopyId = :bookCopyId")
    void deleteByOrderIdAndBookCopyId(Long orderId, Long bookCopyId);
}

