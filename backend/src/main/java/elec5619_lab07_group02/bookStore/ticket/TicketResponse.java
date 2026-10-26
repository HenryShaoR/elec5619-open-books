package elec5619_lab07_group02.bookStore.ticket;

import java.math.BigDecimal;
import java.time.Instant;

public record TicketResponse(Long id, Ticket.Type type, Ticket.State state, Ticket.Resolution resolution,
        Long requesterId, String requesterName, String subject, String description, String adminNote,
        Instant createdAt, Instant updatedAt, Instant submittedAt, Instant closedAt, long version,
        Long orderId, Long bookCopyId, String bookTitle, String isbn, BigDecimal price,
        BigDecimal expectedAmount, BigDecimal approvedAmount, BigDecimal paidAmount,
        BigDecimal refundedAmount, BigDecimal refundableAmount, String refundStatus, Long listingId,
        BigDecimal resalePrice, BigDecimal rentPrice, Boolean sellerPayoutReady, SellerPayment sellerPayment) {
    public record SellerPayment(BigDecimal amount, String status, String transferId, String error) {}
}
