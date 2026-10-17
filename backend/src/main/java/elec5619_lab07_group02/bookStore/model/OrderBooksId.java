package elec5619_lab07_group02.bookStore.model;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Allows the same copy to appear in later orders after it has been returned. */
@Embeddable
public class OrderBooksId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "book_id")
    private Long bookId;

    @Column(name = "order_id")
    private Long orderId;

    protected OrderBooksId() {
        // required by JPA
    }

    public OrderBooksId(Long bookId, Long orderId) {
        this.bookId = bookId;
        this.orderId = orderId;
    }

    public Long getBookId() {
        return bookId;
    }

    public Long getOrderId() {
        return orderId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof OrderBooksId that)) {
            return false;
        }
        return Objects.equals(bookId, that.bookId) && Objects.equals(orderId, that.orderId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(bookId, orderId);
    }
}
