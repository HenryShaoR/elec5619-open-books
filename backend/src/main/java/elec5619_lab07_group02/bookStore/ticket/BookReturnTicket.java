package elec5619_lab07_group02.bookStore.ticket;

import java.util.UUID;
import jakarta.persistence.*;

@Entity @Table(name = "book_return_tickets")
public class BookReturnTicket extends Ticket {
    @Column(name = "return_id") UUID returnId;
    public BookReturnTicket() { super(Type.RETURN); }
}
