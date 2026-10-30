package elec5619_lab07_group02.bookStore.ai.tool.dto;

import java.math.BigDecimal;

/**
 * Item details within an order returned to the AI to resolve copy IDs for refunds/returns.
 */
public record OrderBookItemDto(
        Long bookCopyId,
        String title,
        String isbn,
        String format,
        String transactionMode,
        BigDecimal paidAmount,
        boolean returned) {
}

