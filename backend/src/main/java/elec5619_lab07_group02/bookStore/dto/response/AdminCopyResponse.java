package elec5619_lab07_group02.bookStore.dto.response;

import java.math.BigDecimal;

import elec5619_lab07_group02.bookStore.model.BookCopy;

public record AdminCopyResponse(
		long id,
		long editionId,
		String title,
		String isbn13,
		boolean isNew,
		BigDecimal buyPrice,
		BigDecimal rentPrice,
		String status,
		String uploadedByEmail) {

	public static AdminCopyResponse from(BookCopy copy) {
		return new AdminCopyResponse(
				copy.getId(),
				copy.getEdition().getId(),
				copy.getEdition().getTitle(),
				copy.getEdition().getIsbn13(),
				copy.isNew(),
				copy.getBuyPrice(),
				copy.getRentPrice(),
				copy.getStatus() != null ? copy.getStatus().name() : BookCopy.Status.AVAILABLE.name(),
				copy.getUploadedBy().getEmail());
	}
}
