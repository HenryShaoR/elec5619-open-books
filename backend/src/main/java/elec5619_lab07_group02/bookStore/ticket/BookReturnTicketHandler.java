package elec5619_lab07_group02.bookStore.ticket;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;
import org.springframework.stereotype.Component;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.payments.StripeGateway;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository;
import static elec5619_lab07_group02.bookStore.ticket.TicketErrors.*;

@Component
public class BookReturnTicketHandler implements TicketHandler {
    private final TicketDataRepository data;
    private final BookReturnRepository returns;
    private final StripeGateway stripe;
    private final Clock clock;
    public BookReturnTicketHandler(TicketDataRepository data, BookReturnRepository returns, StripeGateway stripe, Clock clock) {
        this.data = data; this.returns = returns; this.stripe = stripe; this.clock = clock;
    }
    public Ticket.Type type() { return Ticket.Type.RETURN; }
    public void validate(Ticket ticket, boolean submitting) {
        var item = PhysicalTicketSupport.item(ticket, data, false);
        if (!"borrow".equals(item.mode())) throw bad("Only borrowed physical books can have Return tickets.");
        if (item.returnedAt() != null || returns.find(ticket.orderId, ticket.bookCopyId).isPresent())
            throw conflict("This borrowed copy has already been returned.");
    }
    public static long borrowedWeeks(Instant start, Instant end) {
        if (start == null || end.isBefore(start)) throw conflict("The borrowing dates are invalid.");
        Duration elapsed = Duration.between(start, end);
        long weeks = elapsed.getSeconds() / 604800;
        return weeks + (elapsed.getSeconds() % 604800 != 0 || elapsed.getNano() != 0 ? 1 : 0);
    }
    public static BigDecimal refundAmount(BigDecimal paid, BigDecimal rent, long weeks) {
        if (paid == null || rent == null || paid.signum() < 0 || rent.signum() < 0)
            throw conflict("The saved borrowing price or rental rate is missing or invalid.");
        return paid.subtract(rent.multiply(BigDecimal.valueOf(weeks))).max(BigDecimal.ZERO).setScale(2);
    }
    public Preview preview(Ticket ticket) { return preview(ticket, Instant.now(clock)); }
    private Preview preview(Ticket ticket, Instant returnedAt) {
        validate(ticket, true);
        var item = data.item(ticket.orderId, ticket.bookCopyId, false);
        var order = returns.order(ticket.orderId, false).orElseThrow(TicketErrors::missing);
        Instant start = order.paidAt() == null ? order.createdAt() : order.paidAt();
        long weeks = borrowedWeeks(start, returnedAt);
        BigDecimal amount = refundAmount(item.paid(), item.rent(), weeks);
        return new Preview(item.paid(), BigDecimal.ZERO.setScale(2), amount, amount, weeks, start, item.rent());
    }
    public void approve(Ticket ticket, User admin, TicketRequests.Resolve request) {
        PhysicalTicketSupport.item(ticket, data, true);
        Instant returnedAt = Instant.now(clock);
        var preview = preview(ticket, returnedAt);
        if (!Boolean.TRUE.equals(request.received())) throw bad("Confirm physical receipt before approving a return.");
        if (request.refundAmount() == null || request.refundAmount().compareTo(preview.refundAmount()) != 0)
            throw conflict("The refund amount has changed. Preview the return again before confirming.");
        var order = returns.order(ticket.orderId, false).orElseThrow(TicketErrors::missing);
        long cents = preview.refundAmount().movePointRight(2).longValueExact();
        PhysicalTicketSupport.payment(order, cents, data, stripe);
        var returned = new BookReturnRepository.ReturnRefund(UUID.randomUUID(), ticket.orderId, ticket.bookCopyId,
                preview.borrowedAt(), returnedAt, preview.paidAmount(), preview.weeklyRent(), preview.borrowedWeeks(),
                cents, order.currency(), order.chargeId(), null, cents == 0 ? "NO_REFUND" : "REQUESTED", 0, returnedAt, null);
        returns.record(returned, admin.getId());
        ((BookReturnTicket) ticket).returnId = returned.id();
    }
}
