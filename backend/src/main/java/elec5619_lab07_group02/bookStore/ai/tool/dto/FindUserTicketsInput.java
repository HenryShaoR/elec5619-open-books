package elec5619_lab07_group02.bookStore.ai.tool.dto;

/**
 * Parameter input for {@code FindUserTicketsTool}.
 */
public record FindUserTicketsInput(
		Long ticketId,
		String type,
		String state
) {}

