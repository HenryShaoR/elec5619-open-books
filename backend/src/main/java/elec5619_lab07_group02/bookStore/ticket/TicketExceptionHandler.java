package elec5619_lab07_group02.bookStore.ticket;

import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = {TicketController.class, AdminTicketController.class})
public class TicketExceptionHandler {
    @ExceptionHandler(elec5619_lab07_group02.bookStore.sell.SellException.class)
    public ResponseEntity<Map<String, String>> sell(elec5619_lab07_group02.bookStore.sell.SellException failure) {
        return ResponseEntity.status(failure.getStatus()).body(Map.of("message", failure.getMessage()));
    }
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> status(ResponseStatusException failure) {
        return ResponseEntity.status(failure.getStatusCode()).body(Map.of("message",
                failure.getReason() == null ? "Ticket operation failed." : failure.getReason()));
    }
    @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
    public ResponseEntity<Map<String, String>> conflict(Exception failure) {
        return ResponseEntity.status(409).body(Map.of("message", "This request conflicts with another update. Refresh your tickets and try again."));
    }
}
