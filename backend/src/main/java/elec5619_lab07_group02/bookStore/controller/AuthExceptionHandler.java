package elec5619_lab07_group02.bookStore.controller;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.exception.PasswordResetException;
import elec5619_lab07_group02.bookStore.exception.RegistrationException;
import elec5619_lab07_group02.bookStore.exception.TotpException;
import elec5619_lab07_group02.bookStore.exception.UserAdminException;

/** Turns registration and sign-in failures into JSON the React app can render. */
@RestControllerAdvice(assignableTypes = {
		RegisterController.class, SessionController.class, PasswordResetController.class, TotpController.class,
		UserAdminController.class, BookAdminController.class, OrderAdminController.class,
        elec5619_lab07_group02.bookStore.ticket.TicketController.class,
        elec5619_lab07_group02.bookStore.ticket.AdminTicketController.class })
public class AuthExceptionHandler {

	@ExceptionHandler(RegistrationException.class)
	public ResponseEntity<Map<String, Object>> handleRegistration(RegistrationException e) {
		return ResponseEntity.status(e.getStatus()).body(body(e.getStatus(), e.getMessage()));
	}

	@ExceptionHandler(LoginException.class)
	public ResponseEntity<Map<String, Object>> handleLogin(LoginException e) {
		Map<String, Object> body = body(e.getStatus(), e.getMessage());
		if (e.getMfaTicket() != null) {
			body.put("mfaTicket", e.getMfaTicket());
		}
		return ResponseEntity.status(e.getStatus()).body(body);
	}

	@ExceptionHandler(PasswordResetException.class)
	public ResponseEntity<Map<String, Object>> handlePasswordReset(PasswordResetException e) {
		return ResponseEntity.status(e.getStatus()).body(body(e.getStatus(), e.getMessage()));
	}

	@ExceptionHandler(UserAdminException.class)
	public ResponseEntity<Map<String, Object>> handleUserAdmin(UserAdminException e) {
		return ResponseEntity.status(e.getStatus()).body(body(e.getStatus(), e.getMessage()));
	}

	@ExceptionHandler(BookAdminException.class)
	public ResponseEntity<Map<String, Object>> handleBookAdmin(BookAdminException e) {
		return ResponseEntity.status(e.getStatus()).body(body(e.getStatus(), e.getMessage()));
	}

	@ExceptionHandler(TotpException.class)
	public ResponseEntity<Map<String, Object>> handleTotp(TotpException e) {
		return ResponseEntity.status(e.getStatus()).body(body(e.getStatus(), e.getMessage()));
	}

	/** Bean-validation failures, reported per field so the form can mark them. */
	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<Map<String, Object>> handleInvalidBody(MethodArgumentNotValidException e) {
		Map<String, Object> response = body(HttpStatus.BAD_REQUEST, "Please check the form.");
		response.put("fields", e.getBindingResult().getFieldErrors().stream()
				.collect(Collectors.toMap(
						FieldError::getField,
						error -> error.getDefaultMessage() == null ? "Invalid" : error.getDefaultMessage(),
						(first, second) -> first)));
		return ResponseEntity.badRequest().body(response);
	}

	private static Map<String, Object> body(HttpStatus status, String message) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("timestamp", Instant.now().toString());
		body.put("status", status.value());
		body.put("message", message);
		return body;
	}
}
