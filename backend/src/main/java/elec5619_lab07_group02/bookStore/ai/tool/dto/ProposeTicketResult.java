package elec5619_lab07_group02.bookStore.ai.tool.dto;

/**
 * Result returned to the LLM when executing {@code ProposeTicketTool}.
 */
public record ProposeTicketResult(
		boolean valid,
		String message,
		TicketProposalDto proposal
) {
	public static ProposeTicketResult ok(TicketProposalDto proposal) {
		return new ProposeTicketResult(true, "Ticket proposal card displayed in the user's chat window.", proposal);
	}

	public static ProposeTicketResult invalid(String reason) {
		return new ProposeTicketResult(false, reason, null);
	}
}

