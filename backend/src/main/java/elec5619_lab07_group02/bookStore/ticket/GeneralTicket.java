package elec5619_lab07_group02.bookStore.ticket;

import jakarta.persistence.*;

@Entity @Table(name = "general_tickets")
public class GeneralTicket extends Ticket {
    public GeneralTicket() { super(Type.GENERAL); }
}
