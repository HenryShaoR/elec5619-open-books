package elec5619_lab07_group02.bookStore.ai.tool.dto;

import java.util.List;

/**
 * Tool input parameters for triggering the frontend display of book cards.
 *
 * @param bookIds list of book edition IDs to render as interactive cards
 */
public record DisplayBookCardsInput(List<Long> bookIds) {

	public DisplayBookCardsInput {
		bookIds = (bookIds == null) ? List.of() : List.copyOf(bookIds);
	}
}

