package elec5619_lab07_group02.bookStore.ebook;

import java.math.BigDecimal;
import elec5619_lab07_group02.bookStore.model.BookEdition;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "ebook_assets")
public class EbookAsset {
    @Id
    @Column(name = "edition_id")
    private Long editionId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "edition_id")
    private BookEdition edition;

    @Column(name = "object_key", nullable = false, unique = true, length = 255)
    private String objectKey;

    @Column(name = "buy_price", precision = 10, scale = 2)
    private BigDecimal buyPrice;

    @Column(name = "rent_price", precision = 10, scale = 2)
    private BigDecimal rentPrice;

    @Column(nullable = false)
    private boolean available = true;

    protected EbookAsset() {}

    public EbookAsset(BookEdition edition, String objectKey, BigDecimal buyPrice, BigDecimal rentPrice) {
        this.edition = edition;
        this.objectKey = objectKey;
        this.buyPrice = buyPrice;
        this.rentPrice = rentPrice;
    }

    public Long getEditionId() { return editionId; }
    public BookEdition getEdition() { return edition; }
    public String getObjectKey() { return objectKey; }
    public BigDecimal getBuyPrice() { return buyPrice; }
    public BigDecimal getRentPrice() { return rentPrice; }
    public boolean isAvailable() { return available; }
}
