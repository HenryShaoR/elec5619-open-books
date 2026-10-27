package elec5619_lab07_group02.bookStore.ticket;

import java.math.BigDecimal;
import java.time.Instant;
import elec5619_lab07_group02.bookStore.model.User;

public interface TicketHandler {
    Ticket.Type type();
    void validate(Ticket ticket, boolean submitting);
    void approve(Ticket ticket, User admin, TicketRequests.Resolve request);
    default Preview preview(Ticket ticket) { return null; }
    record Preview(BigDecimal paidAmount, BigDecimal refundedAmount, BigDecimal maxRefundAmount,
            BigDecimal refundAmount, Long borrowedWeeks, Instant borrowedAt, BigDecimal weeklyRent) {}
}
