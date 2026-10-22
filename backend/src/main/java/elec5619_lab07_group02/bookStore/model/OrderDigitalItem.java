package elec5619_lab07_group02.bookStore.model;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Snapshot of a purchased digital book edition (eBook, audiobook) in an order.
 */
@Entity
@Table(name = "order_digital_items")
public class OrderDigitalItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Orders order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "edition_id", nullable = false)
    private BookEdition edition;

    @Column(name = "actual_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal actualPrice;

    @Column(name = "format", nullable = false, length = 20)
    private String format = "EBOOK";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected OrderDigitalItem() {
        // required by JPA
    }

    public OrderDigitalItem(Orders order, BookEdition edition, BigDecimal actualPrice, String format) {
        this.order = order;
        this.edition = edition;
        this.actualPrice = actualPrice;
        this.format = format != null ? format : "EBOOK";
        this.createdAt = Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Orders getOrder() {
        return order;
    }

    public BookEdition getEdition() {
        return edition;
    }

    public BigDecimal getActualPrice() {
        return actualPrice;
    }

    public String getFormat() {
        return format;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
