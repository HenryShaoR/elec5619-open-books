package elec5619_lab07_group02.bookStore.exception;

import org.springframework.http.HttpStatus;

/** A reset that cannot go through, carrying the status to return. */
public class PasswordResetException extends RuntimeException {

	private final HttpStatus status;

	private PasswordResetException(HttpStatus status, String message) {
		super(message);
		this.status = status;
	}

	public HttpStatus getStatus() {
		return status;
	}

	/**
	 * The single answer to a wrong code, an expired one, and a code submitted
	 * for an address that has no account.
	 *
	 * <p>Requesting a code already answers 202 whether or not the address is
	 * registered; saying "no such account" here would give that back.
	 */
	public static PasswordResetException invalidCode() {
		return new PasswordResetException(
				HttpStatus.BAD_REQUEST, "That code is incorrect or has expired.");
	}
}
