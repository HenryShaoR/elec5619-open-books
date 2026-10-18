package elec5619_lab07_group02.bookStore.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BookReturnResponse(long orderId, Instant calculatedAt, BigDecimal totalRefundAmount, List<Item> books) {
    public record Item(long bookCopyId, String bookTitle, String isbn13, Instant borrowedAt, Instant returnedAt,
            BigDecimal bookPrice, BigDecimal rentPrice, long borrowedWeeks, BigDecimal refundAmount,
            String refundStatus, UUID returnId) {}
}
