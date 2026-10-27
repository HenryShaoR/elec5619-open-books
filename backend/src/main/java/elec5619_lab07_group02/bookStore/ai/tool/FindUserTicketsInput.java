package elec5619_lab07_group02.bookStore.ai.tool;

/**
 * Parameter input for {@link FindUserTicketsTool}.
 */
public record FindUserTicketsInput(
		Long ticketId,
		String type,
		String state
) {}

