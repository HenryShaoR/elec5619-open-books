package elec5619_lab07_group02.bookStore.ticket;

import org.springframework.stereotype.Component;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.sell.SellService;
import elec5619_lab07_group02.bookStore.sell.SellCreateRequest;
import static elec5619_lab07_group02.bookStore.ticket.TicketErrors.*;

@Component
public class SellBookTicketHandler implements TicketHandler {
    private final SellService sell;
    public SellBookTicketHandler(SellService sell) { this.sell = sell; }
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
        request.listingId = sell.publish(ticket.requester.getId(), new SellCreateRequest(request.isbn, request.price, false)).id();
    }
}
