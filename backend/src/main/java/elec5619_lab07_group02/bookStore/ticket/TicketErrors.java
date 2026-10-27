package elec5619_lab07_group02.bookStore.ticket;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class TicketErrors {
    private TicketErrors() {}
    static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    static ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    static ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket or order item not found."); }
}
