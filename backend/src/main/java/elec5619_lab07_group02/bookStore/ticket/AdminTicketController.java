package elec5619_lab07_group02.bookStore.ticket;

import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import elec5619_lab07_group02.bookStore.security.AdminAccess;

@RestController @RequestMapping("/api/admin/tickets")
public class AdminTicketController {
    private final TicketService tickets;
    private final AdminAccess access;
    public AdminTicketController(TicketService tickets, AdminAccess access) { this.tickets = tickets; this.access = access; }
    @GetMapping public List<TicketResponse> list(@RequestParam(required = false) Ticket.Type type,
            @RequestParam(required = false) Ticket.State state, HttpServletRequest request) {
        access.require(request); return tickets.adminList(type, state);
    }
    @GetMapping("/{id}") public TicketResponse get(@PathVariable long id, HttpServletRequest request) {
        access.require(request); return tickets.adminGet(id);
    }
    @PostMapping("/{id}/preview") public TicketHandler.Preview preview(@PathVariable long id, HttpServletRequest request) {
        access.require(request); return tickets.preview(id);
    }
    @PostMapping("/{id}/resolve") public TicketResponse resolve(@PathVariable long id,
            @Valid @RequestBody TicketRequests.Resolve body, HttpServletRequest request) {
        return tickets.resolve(id, access.require(request), body);
    }
}
