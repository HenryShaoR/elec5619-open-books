package elec5619_lab07_group02.bookStore.ebook;

import java.math.BigDecimal;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Backend pricing entry point for orders; eBooks have no finite copy inventory. */
@Service
public class EbookOrderPort {
    private final EbookAssetRepository assets;

    public EbookOrderPort(EbookAssetRepository assets) {
        this.assets = assets;
    }

    @Transactional(readOnly = true)
    public EbookOrderQuote quote(long editionId, EbookOrderQuote.Mode mode) {
        if (mode == null) {
            throw new IllegalArgumentException("Choose BUY or BORROW.");
        }
        EbookAsset asset = assets.findByEditionIdAndAvailableTrue(editionId)
                .orElseThrow(() -> new EbookException(HttpStatus.NOT_FOUND, "No such eBook."));
        BigDecimal price = mode == EbookOrderQuote.Mode.BUY ? asset.getBuyPrice() : asset.getRentPrice();
        if (price == null) {
            throw new EbookException(HttpStatus.CONFLICT, "This eBook option is unavailable.");
        }
        return new EbookOrderQuote(editionId, mode, asset.getEdition().getTitle(),
                asset.getEdition().getIsbn13(), asset.getEdition().getCoverImage(), price);
    }
}
