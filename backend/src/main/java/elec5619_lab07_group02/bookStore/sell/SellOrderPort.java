package elec5619_lab07_group02.bookStore.sell;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.model.BookCopy;

/** Backend entry point for the order module; never trust a browser-supplied price. */
@Service
public class SellOrderPort {
	private final SellListingRepository listings;

	public SellOrderPort(SellListingRepository listings) {
		this.listings = listings;
	}

	@Transactional(readOnly = true)
	public SellOrderQuote quote(long copyId) {
		return toQuote(available(listings.findById(copyId).orElseThrow(SellException::listingNotFound)));
	}

	/** Call inside the order transaction when the copy is committed to one order. */
	@Transactional(propagation = Propagation.MANDATORY)
	public SellOrderQuote claim(long copyId) {
		BookCopy copy = available(listings.lockById(copyId).orElseThrow(SellException::listingNotFound));
		copy.setStatus(BookCopy.Status.SOLD);
		return toQuote(copy);
	}

	private static BookCopy available(BookCopy copy) {
		if (copy.getStatus() != BookCopy.Status.AVAILABLE) {
			throw SellException.listingUnavailable();
		}
		return copy;
	}

	private static SellOrderQuote toQuote(BookCopy copy) {
		return new SellOrderQuote(copy.getId(), copy.getEdition().getId(),
				copy.getUploadedBy().getId(), copy.getEdition().getTitle(),
				copy.getEdition().getIsbn13(), copy.getEdition().getCoverImage(),
				copy.getBuyPrice(), copy.isNew());
	}
}
