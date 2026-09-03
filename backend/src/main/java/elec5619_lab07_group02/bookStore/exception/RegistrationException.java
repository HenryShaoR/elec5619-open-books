package elec5619_lab07_group02.bookStore.exception;

import org.springframework.http.HttpStatus;

/** A registration attempt the caller can fix, carrying the status to return. */
public class RegistrationException extends RuntimeException {

	private final HttpStatus status;

	private RegistrationException(HttpStatus status, String message) {
		super(message);
		this.status = status;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public static RegistrationException emailAlreadyRegistered() {
		return new RegistrationException(HttpStatus.CONFLICT, "That email is already registered.");
	}

	public static RegistrationException invalidCode() {
		return new RegistrationException(
				HttpStatus.BAD_REQUEST, "That code is incorrect or has expired.");
	}
}
