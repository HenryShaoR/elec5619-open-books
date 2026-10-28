package elec5619_lab07_group02.bookStore.ai.tool.dto;

import java.math.BigDecimal;

/**
 * Parameter input for {@code ProposeTicketTool}.
 */
public record ProposeTicketInput(
		String type,
		String subject,
		String description,
		Long orderId,
		Long bookCopyId,
		BigDecimal expectedAmount
) {}

