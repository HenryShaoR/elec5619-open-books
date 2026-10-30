package elec5619_lab07_group02.bookStore.ai.tool.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Details of an active unreturned borrowed book returned to the AI.
 */
public record UnreturnedBookDto(
        Long orderId,
        Long bookCopyId,
        String title,
        String isbn,
        BigDecimal paidAmount,
        BigDecimal weeklyRent,
        Instant borrowedAt) {
}

