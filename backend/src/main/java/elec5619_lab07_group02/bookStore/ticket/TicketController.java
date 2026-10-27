package elec5619_lab07_group02.bookStore.ticket;

import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;

@RestController @RequestMapping("/api/tickets")
public class TicketController {
    private final TicketService tickets;
    public TicketController(TicketService tickets) { this.tickets = tickets; }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public TicketResponse create(@Valid @RequestBody TicketRequests.Create body, HttpServletRequest request) {
        return tickets.create(user(request), body);
    }
    @GetMapping public List<TicketResponse> mine(HttpServletRequest request) { return tickets.mine(user(request)); }
    @GetMapping("/{id}") public TicketResponse get(@PathVariable long id, HttpServletRequest request) { return tickets.get(user(request), id); }
    @PutMapping("/{id}") public TicketResponse edit(@PathVariable long id, @Valid @RequestBody TicketRequests.Edit body, HttpServletRequest request) {
        return tickets.edit(user(request), id, body);
    }
    @PostMapping("/{id}/submit") public TicketResponse submit(@PathVariable long id, @Valid @RequestBody TicketRequests.Version body, HttpServletRequest request) {
        return tickets.submit(user(request), id, body.version());
    }
    @PostMapping("/{id}/cancel") public TicketResponse cancel(@PathVariable long id, @Valid @RequestBody TicketRequests.Version body, HttpServletRequest request) {
        return tickets.cancel(user(request), id, body.version());
    }
    private static long user(HttpServletRequest request) {
        Long id = (Long) request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
        if (id == null) throw LoginException.notSignedIn();
        return id;
    }
}
