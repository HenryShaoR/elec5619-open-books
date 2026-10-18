package elec5619_lab07_group02.bookStore.model;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

/** A purchased or borrowed physical copy within an order. */
@Entity
@Table(name = "order_books")
public class OrderBooks {

    @EmbeddedId
    private OrderBooksId id = new OrderBooksId();

    @MapsId("orderId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Orders order;

    @MapsId("bookId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "book_id", nullable = false)
    private BookCopy bookCopy;

    @Column(name = "due_time")
    private Instant dueTime;

    @Column(name = "return_time")
    private Instant returnTime;

    @Column(name = "actual_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal actualPrice;

    @Column(name = "borrow_rent_price", precision = 10, scale = 2)
    private BigDecimal borrowRentPrice;

    @Column(name = "transaction_mode", nullable = false, length = 10)
    private String transactionMode = "buy";

    protected OrderBooks() {
        // required by JPA
    }

    public OrderBooks(Orders order, BookCopy bookCopy, BigDecimal actualPrice) {
        this.order = order;
        this.bookCopy = bookCopy;
        this.actualPrice = actualPrice;
        this.id = new OrderBooksId(bookCopy.getId(), order.getId());
    }

    public OrderBooksId getId() {
        return id;
    }

    public Orders getOrder() {
        return order;
    }

    public BookCopy getBookCopy() {
        return bookCopy;
    }

    public Instant getDueTime() {
        return dueTime;
    }

    public void setDueTime(Instant dueTime) {
        this.dueTime = dueTime;
    }

    public Instant getReturnTime() {
        return returnTime;
    }

    public void setReturnTime(Instant returnTime) {
        this.returnTime = returnTime;
    }

    public BigDecimal getActualPrice() {
        return actualPrice;
    }

    public BigDecimal getBorrowRentPrice() {
        return borrowRentPrice;
    }

    public void setBorrowRentPrice(BigDecimal borrowRentPrice) {
        this.borrowRentPrice = borrowRentPrice;
    }

    public String getTransactionMode() {
        return transactionMode;
    }

    public void setTransactionMode(String transactionMode) {
        if (!"buy".equals(transactionMode) && !"borrow".equals(transactionMode)) {
            throw new IllegalArgumentException("Invalid transaction mode");
        }
        this.transactionMode = transactionMode;
    }
}
