package elec5619_lab07_group02.bookStore.ai.tool.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Concise order summary returned to the AI and rendered in chat order cards.
 */
public record OrderSummaryDto(
        Long orderId,
        Instant createdAt,
        String orderStatus,
        BigDecimal totalAmount,
        int itemCount) {
}

