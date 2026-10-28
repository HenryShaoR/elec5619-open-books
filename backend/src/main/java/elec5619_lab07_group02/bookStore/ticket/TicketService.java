package elec5619_lab07_group02.bookStore.ticket;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository;
import elec5619_lab07_group02.bookStore.service.LoginService;
import static elec5619_lab07_group02.bookStore.ticket.TicketErrors.*;

@Service
@Transactional
public class TicketService {
    private final TicketRepository tickets;
    private final TicketDataRepository data;
    private final BookReturnRepository returns;
    private final LoginService accounts;
    private final Clock clock;
    private final elec5619_lab07_group02.bookStore.sell.SellerPaymentRepository sellerPayments;
    private final Map<Ticket.Type, TicketHandler> handlers;

    public TicketService(TicketRepository tickets, TicketDataRepository data, BookReturnRepository returns,
            LoginService accounts, Clock clock, List<TicketHandler> handlers,
            elec5619_lab07_group02.bookStore.sell.SellerPaymentRepository sellerPayments) {
        this.tickets = tickets; this.data = data; this.returns = returns; this.accounts = accounts; this.clock = clock;
        this.sellerPayments = sellerPayments;
        this.handlers = handlers.stream().collect(Collectors.toMap(TicketHandler::type, Function.identity()));
    }
    public TicketResponse create(long userId, TicketRequests.Create request) {
        User user = requireCustomerAccount(userId, request.type());
        Ticket ticket = switch (request.type()) {
            case RETURN -> new BookReturnTicket();
            case REFUND -> new BookRefundTicket();
            case SELL -> new SellBookTicket();
            case GENERAL -> new GeneralTicket();
        };
        ticket.requester = user;
        ticket.orderId = request.orderId(); ticket.bookCopyId = request.bookCopyId();
        ticket.createdAt = ticket.updatedAt = Instant.now(clock);
        if (ticket.type == Ticket.Type.RETURN || ticket.type == Ticket.Type.REFUND) {
            PhysicalTicketSupport.item(ticket, data, true);
            if (tickets.existsByTypeAndOrderIdAndBookCopyIdAndStateNot(ticket.type, ticket.orderId, ticket.bookCopyId, Ticket.State.CLOSED))
                throw conflict("This book already has a Draft or Open ticket. Open that ticket to continue.");
        } else if (ticket.orderId != null || ticket.bookCopyId != null) {
            throw bad("This ticket type does not reference an order item.");
        }
        fields(ticket, request.subject(), request.description(), request.expectedAmount(), request.isbn(), request.price());
        handler(ticket).validate(ticket, false);
        return response(tickets.saveAndFlush(ticket));
    }
    @Transactional(readOnly = true)
    public List<TicketResponse> mine(long userId) {
        accounts.requireAccount(userId);
        return tickets.findByRequester_IdOrderByUpdatedAtDesc(userId).stream().map(this::response).toList();
    }
    @Transactional(readOnly = true)
    public TicketResponse get(long userId, long id) {
        accounts.requireAccount(userId);
        return response(owned(userId, id, false));
    }
    public TicketResponse edit(long userId, long id, TicketRequests.Edit request) {
        Ticket ticket = owned(userId, id, true);
        requireCustomerAccount(userId, ticket.type);
        version(ticket, request.version());
        if (ticket.state == Ticket.State.CLOSED) throw conflict("Closed tickets cannot be edited or reopened.");
        fields(ticket, request.subject(), request.description(), request.expectedAmount(), request.isbn(), request.price());
        validate(ticket, ticket.state == Ticket.State.OPEN);
        ticket.updatedAt = Instant.now(clock);
        tickets.flush();
        return response(ticket);
    }
    public TicketResponse submit(long userId, long id, long version) {
        Ticket ticket = owned(userId, id, true);
        requireCustomerAccount(userId, ticket.type);
        version(ticket, version);
        if (ticket.state != Ticket.State.DRAFT) throw conflict("Only Draft tickets can be submitted.");
        validate(ticket, true);
        ticket.state = Ticket.State.OPEN;
        ticket.submittedAt = ticket.updatedAt = Instant.now(clock);
        tickets.flush();
        return response(ticket);
    }
    private User requireCustomerAccount(long userId, Ticket.Type type) {
        User user = accounts.requireAccount(userId);
        if (user != null && user.getRole() == User.Role.ADMIN) {
            if (type == Ticket.Type.SELL) {
                throw elec5619_lab07_group02.bookStore.sell.SellException.adminCannotSell();
            }
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN,
                    "Administrators cannot create user tickets.");
        }
        return user;
    }
    public TicketResponse cancel(long userId, long id, long version) {
        accounts.requireAccount(userId);
        Ticket ticket = owned(userId, id, true);
        version(ticket, version);
        if (ticket.state != Ticket.State.OPEN) throw conflict("Only Open tickets can be cancelled.");
        close(ticket, Ticket.Resolution.CANCELLED, null, null);
        tickets.flush();
        return response(ticket);
    }
    @Transactional(readOnly = true)
    public List<TicketResponse> adminList(Ticket.Type type, Ticket.State state) {
        if (state == Ticket.State.DRAFT) throw bad("Drafts are private to their owners.");
        var found = type != null && state != null
                ? tickets.findByTypeAndStateOrderByUpdatedAtDesc(type, state)
                : tickets.findByStateNotOrderByUpdatedAtDesc(Ticket.State.DRAFT);
        return found.stream().filter(t -> type == null || t.type == type)
                .filter(t -> state == null || t.state == state).map(this::response).toList();
    }
    @Transactional(readOnly = true)
    public TicketResponse adminGet(long id) { return response(submitted(id, false)); }
    @Transactional(readOnly = true)
    public TicketHandler.Preview preview(long id) {
        Ticket ticket = submitted(id, false);
        if (ticket.state != Ticket.State.OPEN) throw conflict("Only Open tickets can be previewed.");
        return handler(ticket).preview(ticket);
    }
    public TicketResponse resolve(long id, User admin, TicketRequests.Resolve request) {
        if (admin == null || admin.getRole() != User.Role.ADMIN || admin.getStatus() != User.Status.ACTIVE)
            throw elec5619_lab07_group02.bookStore.exception.LoginException.adminOnly();
        if (request.resolution() == null) throw bad("Select a decision for this ticket.");
        Ticket ticket = submitted(id, true);
        version(ticket, request.version());
        if (ticket.state != Ticket.State.OPEN) throw conflict("This ticket has already been closed.");
        var decision = request.resolution();
        if (decision == Ticket.Resolution.CANCELLED || (decision == Ticket.Resolution.RESOLVED && ticket.type != Ticket.Type.GENERAL))
            throw bad("Select an approval or rejection for this ticket.");
        if (ticket.type == Ticket.Type.GENERAL && decision == Ticket.Resolution.APPROVED)
            decision = Ticket.Resolution.RESOLVED;
        if (decision != Ticket.Resolution.REJECTED) {
            validate(ticket, true);
            handler(ticket).approve(ticket, admin, request);
        }
        close(ticket, decision, admin, request.adminNote());
        tickets.flush();
        return response(ticket);
    }
    private void validate(Ticket ticket, boolean submitting) {
        if (submitting && ticket.subject.isBlank())
            throw bad("Enter a subject before submitting.");
        handler(ticket).validate(ticket, submitting);
    }
    private void fields(Ticket ticket, String subject, String description, BigDecimal expected, String isbn, BigDecimal price) {
        ticket.subject = subject == null ? "" : subject.trim();
        ticket.description = description == null ? "" : description.trim();
        if (ticket.subject.length() > 200 || ticket.description.length() > 5000) throw bad("The subject or description is too long.");
        if (ticket instanceof BookRefundTicket refund) refund.expectedAmount = PhysicalTicketSupport.money(expected, false);
        if (ticket instanceof SellBookTicket sell) {
            String normalized = isbn == null ? null : elec5619_lab07_group02.bookStore.provider.BookProviderClient.cleanIsbn(isbn);
            if (normalized != null && elec5619_lab07_group02.bookStore.provider.BookProviderClient.isValidIsbn10(normalized))
                normalized = elec5619_lab07_group02.bookStore.provider.BookProviderClient.isbn10ToIsbn13(normalized);
            if (normalized != null && normalized.length() > 13) throw bad("Enter an ISBN-10 or ISBN-13.");
            if (ticket.state == Ticket.State.OPEN && !Objects.equals(sell.isbn, normalized))
                throw bad("The book on a submitted Sell ticket cannot be changed.");
            sell.isbn = normalized;
            sell.price = PhysicalTicketSupport.money(price, false);
        }
    }
    private Ticket owned(long userId, long id, boolean lock) {
        Ticket ticket = (lock ? tickets.lockById(id) : tickets.findById(id)).orElseThrow(TicketErrors::missing);
        if (!ticket.requester.getId().equals(userId)) throw missing();
        return ticket;
    }
    private Ticket submitted(long id, boolean lock) {
        Ticket ticket = (lock ? tickets.lockById(id) : tickets.findById(id)).orElseThrow(TicketErrors::missing);
        if (ticket.submittedAt == null) throw missing();
        return ticket;
    }
    private void version(Ticket ticket, long expected) {
        if (ticket.version != expected) throw conflict("This ticket has changed. Refresh it before continuing.");
    }
    private TicketHandler handler(Ticket ticket) { return handlers.get(ticket.type); }
    private void close(Ticket ticket, Ticket.Resolution resolution, User admin, String note) {
        ticket.state = Ticket.State.CLOSED; ticket.resolution = resolution; ticket.resolvedBy = admin;
        ticket.adminNote = note == null ? null : note.trim();
        ticket.closedAt = ticket.updatedAt = Instant.now(clock);
    }
    private TicketResponse response(Ticket ticket) {
        String title = null, isbn = null, status = null;
        BigDecimal price = null, expected = null, approved = null, paid = null, refunded = null, remaining = null;
        Long listingId = null;
        BigDecimal resalePrice = null, rentPrice = null;
        Boolean payoutReady = null;
        TicketResponse.SellerPayment sellerPayment = null;
        if (ticket.orderId != null) {
            var item = data.item(ticket.orderId, ticket.bookCopyId, false);
            title = item.title(); isbn = item.isbn(); paid = item.paid();
            refunded = data.itemRefunds(ticket.orderId, ticket.bookCopyId);
            remaining = paid.subtract(refunded).max(BigDecimal.ZERO);
        }
        if (ticket instanceof BookRefundTicket refund) {
            expected = refund.expectedAmount; approved = refund.approvedAmount;
            status = refund.refundId != null ? data.refundStatus(refund.refundId)
                    : refund.approvedAmount != null ? "NO_REFUND" : null;
        } else if (ticket instanceof BookReturnTicket returned && returned.returnId != null) {
            var record = returns.find(ticket.orderId, ticket.bookCopyId).orElseThrow(TicketErrors::missing);
            approved = BigDecimal.valueOf(record.refundCents(), 2); status = record.status();
        } else if (ticket instanceof SellBookTicket sell) {
            isbn = sell.isbn; price = sell.price; listingId = sell.listingId;
            resalePrice = sell.resalePrice; rentPrice = sell.rentPrice;
            payoutReady = sellerPayments.account(ticket.requester.getId()).map(a -> a.ready()).orElse(false);
            var payment = sellerPayments.forTicket(ticket.id);
            if (payment.isPresent()) {
                var record = payment.get();
                sellerPayment = new TicketResponse.SellerPayment(BigDecimal.valueOf(record.cents(), 2), record.status(), record.transferId(), record.error());
            }
        }
        return new TicketResponse(ticket.id, ticket.type, ticket.state, ticket.resolution, ticket.requester.getId(),
                ticket.requester.getUsername(), ticket.subject, ticket.description, ticket.adminNote,
                ticket.createdAt, ticket.updatedAt, ticket.submittedAt, ticket.closedAt, ticket.version,
                ticket.orderId, ticket.bookCopyId, title, isbn, price, expected, approved, paid, refunded, remaining, status, listingId, resalePrice, rentPrice, payoutReady, sellerPayment);
    }
}
