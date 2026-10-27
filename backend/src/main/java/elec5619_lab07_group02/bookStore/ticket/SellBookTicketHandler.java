package elec5619_lab07_group02.bookStore.ticket;

import org.springframework.stereotype.Component;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.sell.SellService;
import elec5619_lab07_group02.bookStore.sell.SellerConnectService;
import elec5619_lab07_group02.bookStore.sell.SellerPaymentRepository;
import static elec5619_lab07_group02.bookStore.ticket.TicketErrors.*;

@Component
public class SellBookTicketHandler implements TicketHandler {
    private final SellService sell;
    private final SellerConnectService connect;
    private final SellerPaymentRepository payments;
    public SellBookTicketHandler(SellService sell, SellerConnectService connect, SellerPaymentRepository payments) {
        this.sell = sell; this.connect = connect; this.payments = payments;
    }
    public Ticket.Type type() { return Ticket.Type.SELL; }
    public void validate(Ticket ticket, boolean submitting) {
        var request = (SellBookTicket) ticket;
        PhysicalTicketSupport.money(request.price, submitting);
        if (request.price != null && request.price.signum() <= 0) throw bad("The asking price must be greater than zero.");
        if (submitting) {
            if (request.isbn == null || request.isbn.isBlank()) throw bad("Enter the book ISBN.");
            var candidate = sell.lookup(ticket.requester.getId(), request.isbn);
            request.isbn = candidate.isbn13() == null ? request.isbn : candidate.isbn13();
        }
    }
    public void approve(Ticket ticket, User admin, TicketRequests.Resolve decision) {
        validate(ticket, true);
        var request = (SellBookTicket) ticket;
        var copy = decision.copy();
        if (copy == null) throw bad("Set the resale and borrowing details in Add Copies before approving.");
        if (copy.amount() != 1 || copy.isNew()) throw bad("A Sell ticket adds exactly one pre-owned copy.");
        request.resalePrice = PhysicalTicketSupport.money(copy.buyPrice(), true);
        request.rentPrice = PhysicalTicketSupport.money(copy.rentPrice(), false);
        String destination = connect.requireReady(ticket.requester.getId());
        request.listingId = sell.acquire(admin, request.isbn, copy).id();
        payments.enqueue(ticket.id, ticket.requester.getId(), destination, request.price.movePointRight(2).longValueExact());
    }
}
