package elec5619_lab07_group02.bookStore.ebook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.model.BookEdition;

class EbookOrderPortTest {
    private final EbookAssetRepository assets = mock(EbookAssetRepository.class);
    private final EbookOrderPort port = new EbookOrderPort(assets);

    @Test
    void pricesEachAvailableModeFromTheDatabase() {
        BookEdition edition = new BookEdition("Digital Book");
        ReflectionTestUtils.setField(edition, "id", 8L);
        EbookAsset asset = new EbookAsset(edition, "private/book.epub",
                new BigDecimal("12.00"), new BigDecimal("3.00"));
        when(assets.findByEditionIdAndAvailableTrue(8L)).thenReturn(Optional.of(asset));

        assertThat(port.quote(8L, EbookOrderQuote.Mode.BUY).unitPrice())
                .isEqualByComparingTo("12.00");
        assertThat(port.quote(8L, EbookOrderQuote.Mode.BORROW).unitPrice())
                .isEqualByComparingTo("3.00");
        assertThat(port.quote(8L, EbookOrderQuote.Mode.BUY).title()).isEqualTo("Digital Book");
    }

    @Test
    void rejectsAChoiceThatWasNotOffered() {
        BookEdition edition = new BookEdition("Digital Book");
        EbookAsset asset = new EbookAsset(edition, "private/book.epub", new BigDecimal("12.00"), null);
        when(assets.findByEditionIdAndAvailableTrue(8L)).thenReturn(Optional.of(asset));

        assertThatThrownBy(() -> port.quote(8L, EbookOrderQuote.Mode.BORROW))
                .isInstanceOf(EbookException.class)
                .hasMessageContaining("unavailable");
    }

    @Test
    void rejectsAnUnavailableEbook() {
        when(assets.findByEditionIdAndAvailableTrue(8L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> port.quote(8L, EbookOrderQuote.Mode.BUY))
                .isInstanceOf(EbookException.class)
                .hasMessageContaining("No such eBook");
    }
}
