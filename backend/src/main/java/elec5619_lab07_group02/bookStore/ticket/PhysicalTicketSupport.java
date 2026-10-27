package elec5619_lab07_group02.bookStore.ticket;

import java.math.BigDecimal;
import elec5619_lab07_group02.bookStore.payments.StripeGateway;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository;
import static elec5619_lab07_group02.bookStore.ticket.TicketErrors.*;

final class PhysicalTicketSupport {
    private PhysicalTicketSupport() {}
    static TicketDataRepository.Item item(Ticket ticket, TicketDataRepository data, boolean lock) {
        if (ticket.orderId == null || ticket.bookCopyId == null || ticket.orderId <= 0 || ticket.bookCopyId <= 0)
            throw bad("Select a physical book from your purchase history.");
        var item = data.item(ticket.orderId, ticket.bookCopyId, lock);
        if (item.ownerId() != ticket.requester.getId()) throw missing();
        if ("EBOOK".equalsIgnoreCase(item.format()) || "AUDIOBOOK".equalsIgnoreCase(item.format()))
            throw bad("eBooks and audiobooks cannot be returned or refunded.");
        if (!java.util.Set.of("PAID", "COMPLETED").contains(item.orderStatus()))
            throw conflict("Only paid orders are eligible.");
        return item;
    }
    static BigDecimal money(BigDecimal amount, boolean required) {
        if (amount == null) {
            if (required) throw bad("Enter an amount in AUD.");
            return null;
        }
        if (amount.signum() < 0 || amount.compareTo(new BigDecimal("99999999.99")) > 0
                || amount.stripTrailingZeros().scale() > 2) throw bad("Use a non-negative amount with at most two decimal places.");
        return amount.setScale(2);
    }
    static void payment(BookReturnRepository.OrderPayment order, long cents, TicketDataRepository data, StripeGateway stripe) {
        if (cents == 0) return;
        stripe.requireConfigured();
        if (!"SUCCEEDED".equals(order.paymentStatus()) || order.chargeId() == null || !order.chargeId().startsWith("ch_")
                || order.amount() == null || order.paidAt() == null || !"aud".equals(order.currency())
                || order.livemode() == null || order.livemode() != stripe.live())
            throw conflict("This order has no matching verified Stripe payment available for an automatic refund.");
        if (Math.addExact(data.orderRefunds(order.orderId()), cents) > order.amount())
            throw conflict("The requested refunds exceed the amount paid for this order.");
    }
}
