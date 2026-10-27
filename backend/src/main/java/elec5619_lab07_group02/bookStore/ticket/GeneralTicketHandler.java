package elec5619_lab07_group02.bookStore.ticket;

import org.springframework.stereotype.Component;
import elec5619_lab07_group02.bookStore.model.User;

@Component
public class GeneralTicketHandler implements TicketHandler {
    public Ticket.Type type() { return Ticket.Type.GENERAL; }
    public void validate(Ticket ticket, boolean submitting) {}
    public void approve(Ticket ticket, User admin, TicketRequests.Resolve request) {}
}
