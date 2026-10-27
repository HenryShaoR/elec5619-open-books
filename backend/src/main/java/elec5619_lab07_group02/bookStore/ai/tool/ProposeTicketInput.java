package elec5619_lab07_group02.bookStore.ai.tool;

import java.math.BigDecimal;

/**
 * Parameter input for {@link ProposeTicketTool}.
 */
public record ProposeTicketInput(
		String type,
		String subject,
		String description,
		Long orderId,
		Long bookCopyId,
		BigDecimal expectedAmount
) {}

