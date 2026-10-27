package elec5619_lab07_group02.bookStore.ticket;

import java.math.BigDecimal;
import java.util.UUID;
import jakarta.persistence.*;

@Entity @Table(name = "book_refund_tickets")
public class BookRefundTicket extends Ticket {
    @Column(name = "expected_amount", precision = 10, scale = 2) BigDecimal expectedAmount;
    @Column(name = "approved_amount", precision = 10, scale = 2) BigDecimal approvedAmount;
    @Column(name = "refund_id") UUID refundId;
    public BookRefundTicket() { super(Type.REFUND); }
}
