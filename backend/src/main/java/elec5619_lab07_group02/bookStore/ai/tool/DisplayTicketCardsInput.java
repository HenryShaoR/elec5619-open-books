package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.List;

/**
 * Parameter input for {@link DisplayTicketCardsTool}.
 */
public record DisplayTicketCardsInput(List<Long> ticketIds) {

	public DisplayTicketCardsInput {
		ticketIds = (ticketIds == null) ? List.of() : List.copyOf(ticketIds);
	}
}

