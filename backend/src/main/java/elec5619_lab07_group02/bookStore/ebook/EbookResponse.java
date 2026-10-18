package elec5619_lab07_group02.bookStore.ebook;

import java.math.BigDecimal;
import java.util.List;
import elec5619_lab07_group02.bookStore.model.Author;
import elec5619_lab07_group02.bookStore.model.BookEdition;

/** Public eBook offer; the private S3 key never leaves the server. */
public record EbookResponse(Long id, String title, List<String> authors,
        String isbn13, String coverImage, String description,
        BigDecimal buyPrice, BigDecimal rentPrice) {
    public static EbookResponse from(EbookAsset asset) {
        BookEdition edition = asset.getEdition();
        return new EbookResponse(edition.getId(), edition.getTitle(),
                edition.getAuthors().stream().map(Author::getName).toList(),
                edition.getIsbn13(), edition.getCoverImage(), edition.getDescription(),
                asset.getBuyPrice(), asset.getRentPrice());
    }
}
