package elec5619_lab07_group02.bookStore.ai.tool.dto;

import java.math.BigDecimal;

/**
 * Validated and enriched ticket proposal rendered as a card in the chat window.
 */
public record TicketProposalDto(
		String type,
		String subject,
		String description,
		Long orderId,
		Long bookCopyId,
		String bookTitle,
		String isbn,
		BigDecimal paidAmount,
		BigDecimal refundableAmount,
		BigDecimal expectedAmount
) {}

