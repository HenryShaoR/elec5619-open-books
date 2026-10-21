package elec5619_lab07_group02.bookStore.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import elec5619_lab07_group02.bookStore.dto.request.CheckoutRequest;
import elec5619_lab07_group02.bookStore.dto.response.CheckoutResponse;
import elec5619_lab07_group02.bookStore.payments.PaymentService;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import jakarta.servlet.http.HttpServletRequest;

@RestController
public class CheckoutController {

    private final PaymentService payments;

    public CheckoutController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping("/api/checkout")
    public CheckoutResponse checkout(
            @RequestBody CheckoutRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String key,
            HttpServletRequest http) {
        return payments.checkout(buyer(http), request, key);
    }

    @PostMapping("/api/orders/{id}/checkout")
    public CheckoutResponse resume(@PathVariable long id, HttpServletRequest http) {
        return payments.resume(buyer(http), id);
    }

    @PostMapping("/api/orders/{id}/cancel")
    public CheckoutResponse cancel(@PathVariable long id, HttpServletRequest http) {
        return payments.cancel(buyer(http), id);
    }

    @GetMapping("/api/orders/{id}/payment")
    public CheckoutResponse status(@PathVariable long id, HttpServletRequest http) {
        return payments.status(buyer(http), id);
    }

    private long buyer(HttpServletRequest http) {
        Long id = (Long) http.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to checkout");
        }
        return id;
    }

    @ExceptionHandler(ResponseStatusException.class)
    public org.springframework.http.ResponseEntity<java.util.Map<String, String>> failure(
            ResponseStatusException e) {
        return org.springframework.http.ResponseEntity.status(e.getStatusCode())
                .body(java.util.Map.of(
                        "message",
                        e.getReason() == null ? "Payment request failed" : e.getReason()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public java.util.Map<String, String> invalid(IllegalArgumentException e) {
        return java.util.Map.of("message", e.getMessage());
    }
}
