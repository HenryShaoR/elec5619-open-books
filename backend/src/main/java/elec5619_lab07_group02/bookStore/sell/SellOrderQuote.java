package elec5619_lab07_group02.bookStore.sell;

import java.math.BigDecimal;

/** Server-priced offer for exactly one physical copy. */
public record SellOrderQuote(Long copyId, Long editionId, Long sellerId,
		String title, String isbn13, String coverImage,
		BigDecimal unitPrice, boolean isNew) {}
