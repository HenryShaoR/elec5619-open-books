package elec5619_lab07_group02.bookStore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.exception.PasswordResetException;
import elec5619_lab07_group02.bookStore.exception.RegistrationException;
import elec5619_lab07_group02.bookStore.exception.TotpException;
import elec5619_lab07_group02.bookStore.exception.UserAdminException;

class AuthExceptionHandlerTest {

	private final AuthExceptionHandler handler = new AuthExceptionHandler();

	@Test
	void handlesDomainExceptions() {
		ResponseEntity<Map<String, Object>> regResp =
				handler.handleRegistration(RegistrationException.emailAlreadyRegistered());
		assertThat(regResp.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
		assertThat(regResp.getBody()).containsEntry("status", 409);

		ResponseEntity<Map<String, Object>> loginResp =
				handler.handleLogin(LoginException.invalidCredentials());
		assertThat(loginResp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

		ResponseEntity<Map<String, Object>> resetResp =
				handler.handlePasswordReset(PasswordResetException.invalidCode());
		assertThat(resetResp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

		ResponseEntity<Map<String, Object>> userAdminResp =
				handler.handleUserAdmin(UserAdminException.notFound());
		assertThat(userAdminResp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

		ResponseEntity<Map<String, Object>> bookAdminResp =
				handler.handleBookAdmin(BookAdminException.notFound());
		assertThat(bookAdminResp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

		ResponseEntity<Map<String, Object>> totpResp =
				handler.handleTotp(TotpException.invalidCode());
		assertThat(totpResp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
	}

	@Test
	@SuppressWarnings("unchecked")
	void handlesInvalidBodyWithNullAndNonNullMessages() {
		MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
		BindingResult bindingResult = mock(BindingResult.class);

		FieldError errWithMsg = new FieldError("object", "email", "invalid email format");
		FieldError errNullMsg = new FieldError("object", "password", null, false, null, null, null);

		when(ex.getBindingResult()).thenReturn(bindingResult);
		when(bindingResult.getFieldErrors()).thenReturn(List.of(errWithMsg, errNullMsg));

		ResponseEntity<Map<String, Object>> response = handler.handleInvalidBody(ex);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		Map<String, Object> body = response.getBody();
		assertThat(body).containsEntry("message", "Please check the form.");
		Map<String, String> fields = (Map<String, String>) body.get("fields");
		assertThat(fields).containsEntry("email", "invalid email format");
		assertThat(fields).containsEntry("password", "Invalid");
	}
}
