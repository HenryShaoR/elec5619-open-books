package elec5619_lab07_group02.bookStore.ticket;

import java.math.BigDecimal;
import jakarta.persistence.*;

@Entity @Table(name = "sell_book_tickets")
public class SellBookTicket extends Ticket {
    @Column(length = 13) String isbn;
    @Column(precision = 10, scale = 2) BigDecimal price;
    @Column(name = "listing_id") Long listingId;
    @Column(name = "resale_price", precision = 10, scale = 2) BigDecimal resalePrice;
    @Column(name = "rent_price", precision = 10, scale = 2) BigDecimal rentPrice;
    public SellBookTicket() { super(Type.SELL); }
}
