package elec5619_lab07_group02.bookStore.ticket;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TicketResponse createTicket(
            @Valid @RequestBody TicketRequests.Create createRequest,
            HttpServletRequest request) {
        long userId = requireUserId(request);
        return ticketService.create(userId, createRequest);
    }

    @GetMapping
    public List<TicketResponse> listMyTickets(HttpServletRequest request) {
        long userId = requireUserId(request);
        return ticketService.mine(userId);
    }

    @GetMapping("/{id}")
    public TicketResponse getTicket(
            @PathVariable("id") long ticketId,
            HttpServletRequest request) {
        long userId = requireUserId(request);
        return ticketService.get(userId, ticketId);
    }

    @PutMapping("/{id}")
    public TicketResponse editTicket(
            @PathVariable("id") long ticketId,
            @Valid @RequestBody TicketRequests.Edit editRequest,
            HttpServletRequest request) {
        long userId = requireUserId(request);
        return ticketService.edit(userId, ticketId, editRequest);
    }

    @PostMapping("/{id}/submit")
    public TicketResponse submitTicket(
            @PathVariable("id") long ticketId,
            @Valid @RequestBody TicketRequests.Version versionRequest,
            HttpServletRequest request) {
        long userId = requireUserId(request);
        return ticketService.submit(userId, ticketId, versionRequest.version());
    }

    @PostMapping("/{id}/cancel")
    public TicketResponse cancelTicket(
            @PathVariable("id") long ticketId,
            @Valid @RequestBody TicketRequests.Version versionRequest,
            HttpServletRequest request) {
        long userId = requireUserId(request);
        return ticketService.cancel(userId, ticketId, versionRequest.version());
    }

    // SessionInterceptor sets this attribute after validating the session cookie.
    private static long requireUserId(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
        if (userId == null) {
            throw LoginException.notSignedIn();
        }
        return userId;
    }
}
