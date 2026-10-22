package elec5619_lab07_group02.bookStore.sell;

import java.math.BigDecimal;
import java.time.Instant;

import elec5619_lab07_group02.bookStore.model.BookCopy;

public record SellListingResponse(
		Long id,
		Long editionId,
		String title,
		String isbn13,
		String isbn10,
		String coverImage,
		BigDecimal price,
		boolean isNew,
		String status,
		Instant createdAt) {

	public static SellListingResponse from(BookCopy copy) {
		return new SellListingResponse(
				copy.getId(),
				copy.getEdition().getId(),
				copy.getEdition().getTitle(),
				copy.getEdition().getIsbn13(),
				copy.getEdition().getIsbn10(),
				copy.getEdition().getCoverImage(),
				copy.getBuyPrice(),
				copy.isNew(),
				copy.getStatus() != null ? copy.getStatus().name() : BookCopy.Status.AVAILABLE.name(),
				copy.getCreatedAt());
	}
}
