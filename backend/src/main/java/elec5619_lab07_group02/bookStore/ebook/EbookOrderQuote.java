package elec5619_lab07_group02.bookStore.ebook;

import java.math.BigDecimal;

/** Server-priced digital offer; does not expose the private object key. */
public record EbookOrderQuote(Long editionId, Mode mode,
        String title, String isbn13, String coverImage, BigDecimal unitPrice) {
    public enum Mode { BUY, BORROW }
}
