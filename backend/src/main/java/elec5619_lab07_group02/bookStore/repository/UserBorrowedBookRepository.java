package elec5619_lab07_group02.bookStore.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import elec5619_lab07_group02.bookStore.ai.tool.dto.UnreturnedBookDto;
import elec5619_lab07_group02.bookStore.model.UserBorrowedBook;

@Repository
public interface UserBorrowedBookRepository extends JpaRepository<UserBorrowedBook, Long> {

    boolean existsByUserId(Long userId);

    Optional<UserBorrowedBook> findByUserId(Long userId);

    @Query("""
        SELECT new elec5619_lab07_group02.bookStore.ai.tool.dto.UnreturnedBookDto(
            ubb.orderId,
            ubb.bookCopyId,
            e.title,
            COALESCE(e.isbn13, ''),
            ob.actualPrice,
            COALESCE(ob.borrowRentPrice, c.rentPrice),
            ubb.borrowedAt
        )
        FROM UserBorrowedBook ubb, Orders o, OrderBooks ob, BookCopy c, BookEdition e
        WHERE o.id = ubb.orderId
          AND ob.order.id = ubb.orderId
          AND ob.bookCopy.id = ubb.bookCopyId
          AND c.id = ubb.bookCopyId
          AND e.id = c.edition.id
          AND ubb.userId = :userId
          AND o.orderStatus IN (elec5619_lab07_group02.bookStore.model.Orders.Status.PAID, elec5619_lab07_group02.bookStore.model.Orders.Status.COMPLETED)
          AND ob.returnTime IS NULL
        ORDER BY ubb.borrowedAt DESC
    """)
    List<UnreturnedBookDto> findUnreturnedBooksByUserId(@Param("userId") Long userId);

    @Modifying
    @Transactional
    @Query("DELETE FROM UserBorrowedBook u WHERE u.orderId = :orderId")
    void deleteByOrderId(@Param("orderId") Long orderId);

    @Modifying
    @Transactional
    @Query("DELETE FROM UserBorrowedBook u WHERE u.orderId = :orderId AND u.bookCopyId = :bookCopyId")
    void deleteByOrderIdAndBookCopyId(@Param("orderId") Long orderId, @Param("bookCopyId") Long bookCopyId);
}

