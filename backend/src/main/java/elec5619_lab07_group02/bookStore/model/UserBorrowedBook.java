package elec5619_lab07_group02.bookStore.model;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Tracks the currently active borrowed book for a user.
 * At most one active borrowed book is allowed per user (user_id is PK).
 */
@Entity
@Table(name = "user_borrowed_books")
public class UserBorrowedBook {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "book_copy_id", nullable = false, unique = true)
    private Long bookCopyId;

    @Column(name = "borrowed_at", nullable = false)
    private Instant borrowedAt;

    protected UserBorrowedBook() {
        // required by JPA
    }

    public UserBorrowedBook(Long userId, Long orderId, Long bookCopyId, Instant borrowedAt) {
        this.userId = userId;
        this.orderId = orderId;
        this.bookCopyId = bookCopyId;
        this.borrowedAt = borrowedAt != null ? borrowedAt : Instant.now();
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public Long getBookCopyId() {
        return bookCopyId;
    }

    public void setBookCopyId(Long bookCopyId) {
        this.bookCopyId = bookCopyId;
    }

    public Instant getBorrowedAt() {
        return borrowedAt;
    }

    public void setBorrowedAt(Instant borrowedAt) {
        this.borrowedAt = borrowedAt;
    }
}

