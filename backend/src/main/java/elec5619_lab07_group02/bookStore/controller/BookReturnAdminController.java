package elec5619_lab07_group02.bookStore.controller;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import elec5619_lab07_group02.bookStore.dto.request.BookReturnRequest;
import elec5619_lab07_group02.bookStore.dto.response.BookReturnResponse;
import elec5619_lab07_group02.bookStore.security.AdminAccess;
import elec5619_lab07_group02.bookStore.service.BookReturnService;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/admin/orders/{orderId}/returns")
public class BookReturnAdminController {
    private final BookReturnService returns;
    private final AdminAccess adminAccess;

    public BookReturnAdminController(BookReturnService returns, AdminAccess adminAccess) {
        this.returns = returns;
        this.adminAccess = adminAccess;
    }

    @PostMapping("/preview")
    public BookReturnResponse preview(@PathVariable long orderId, @RequestBody BookReturnRequest body,
            HttpServletRequest request) {
        adminAccess.require(request);
        return returns.preview(orderId, body);
    }

    @PostMapping
    public BookReturnResponse confirm(@PathVariable long orderId, @RequestBody BookReturnRequest body,
            HttpServletRequest request) {
        var admin = adminAccess.require(request);
        return returns.confirm(orderId, admin.getId(), body);
    }

    @GetMapping
    public BookReturnResponse history(@PathVariable long orderId, HttpServletRequest request) {
        adminAccess.require(request);
        return returns.history(orderId);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> failure(ResponseStatusException failure) {
        return ResponseEntity.status(failure.getStatusCode())
                .body(Map.of("message", failure.getReason() == null ? "Book return failed." : failure.getReason()));
    }
}
