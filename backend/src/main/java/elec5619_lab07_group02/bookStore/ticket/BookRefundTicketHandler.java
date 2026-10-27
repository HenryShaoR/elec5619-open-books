package elec5619_lab07_group02.bookStore.ticket;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Component;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.payments.StripeGateway;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository;
import static elec5619_lab07_group02.bookStore.ticket.TicketErrors.*;

@Component
public class BookRefundTicketHandler implements TicketHandler {
    private final TicketDataRepository data;
    private final BookReturnRepository returns;
    private final StripeGateway stripe;
    public BookRefundTicketHandler(TicketDataRepository data, BookReturnRepository returns, StripeGateway stripe) {
        this.data = data; this.returns = returns; this.stripe = stripe;
    }
    public Ticket.Type type() { return Ticket.Type.REFUND; }
    public void validate(Ticket ticket, boolean submitting) {
        var item = PhysicalTicketSupport.item(ticket, data, false);
        if (!"buy".equals(item.mode())) throw bad("Borrowed books can only receive refunds through a Return ticket.");
        var amount = PhysicalTicketSupport.money(((BookRefundTicket) ticket).expectedAmount, submitting);
        BigDecimal remaining = item.paid().subtract(data.itemRefunds(ticket.orderId, ticket.bookCopyId)).max(BigDecimal.ZERO);
        if (remaining.signum() == 0) throw conflict("This book has no remaining refundable balance.");
        if (amount != null && amount.compareTo(remaining) > 0) throw bad("The expected refund exceeds the remaining price paid for this book.");
    }
    public Preview preview(Ticket ticket) {
        var item = PhysicalTicketSupport.item(ticket, data, false);
        var refunded = data.itemRefunds(ticket.orderId, ticket.bookCopyId);
        return new Preview(item.paid(), refunded, item.paid().subtract(refunded).max(BigDecimal.ZERO), null, null, null, null);
    }
    public void approve(Ticket ticket, User admin, TicketRequests.Resolve request) {
        PhysicalTicketSupport.item(ticket, data, true);
        validate(ticket, true);
        BigDecimal amount = PhysicalTicketSupport.money(request.refundAmount(), true);
        if (amount.compareTo(preview(ticket).maxRefundAmount()) > 0) throw bad("The refund exceeds the remaining price paid for this book.");
        var order = returns.order(ticket.orderId, false).orElseThrow(TicketErrors::missing);
        long cents = amount.movePointRight(2).longValueExact();
        PhysicalTicketSupport.payment(order, cents, data, stripe);
        var refund = (BookRefundTicket) ticket;
        refund.approvedAmount = amount;
        if (cents > 0) {
            refund.refundId = UUID.randomUUID();
            data.queue(refund.refundId, ticket.id, ticket.orderId, ticket.bookCopyId, cents, order.currency(), order.chargeId());
        }
    }
}
