package elec5619_lab07_group02.bookStore.sell;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.model.BookCopy;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.User;

class SellOrderPortTest {
	private final SellListingRepository listings = mock(SellListingRepository.class);
	private final SellOrderPort port = new SellOrderPort(listings);

	@Test
	void quotesTheServerPriceAndSnapshotFields() {
		BookCopy copy = copy();
		when(listings.findById(12L)).thenReturn(Optional.of(copy));

		SellOrderQuote quote = port.quote(12L);

		assertThat(quote.copyId()).isEqualTo(12L);
		assertThat(quote.sellerId()).isEqualTo(7L);
		assertThat(quote.title()).isEqualTo("Dune");
		assertThat(quote.unitPrice()).isEqualByComparingTo("19.95");
	}

	@Test
	void onlyTheFirstClaimSucceeds() {
		BookCopy copy = copy();
		when(listings.lockById(12L)).thenReturn(Optional.of(copy));

		assertThat(port.claim(12L).copyId()).isEqualTo(12L);
		assertThat(copy.getStatus()).isEqualTo(BookCopy.Status.SOLD);
		assertThatThrownBy(() -> port.claim(12L))
				.isInstanceOf(SellException.class)
				.hasMessageContaining("no longer available");
	}

	private static BookCopy copy() {
		BookEdition edition = new BookEdition("Dune");
		ReflectionTestUtils.setField(edition, "id", 3L);
		User seller = new User("seller@example.com", "hash", "salt", "Seller");
		ReflectionTestUtils.setField(seller, "id", 7L);
		BookCopy copy = new BookCopy(edition, seller, false, new BigDecimal("19.95"), null);
		ReflectionTestUtils.setField(copy, "id", 12L);
		return copy;
	}
}
