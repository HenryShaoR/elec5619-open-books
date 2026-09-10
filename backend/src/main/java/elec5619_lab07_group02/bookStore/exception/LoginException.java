package elec5619_lab07_group02.bookStore.exception;

import org.springframework.http.HttpStatus;

/** A sign-in that cannot be granted, carrying the status to return. */
public class LoginException extends RuntimeException {

	private final HttpStatus status;

	private LoginException(HttpStatus status, String message) {
		super(message);
		this.status = status;
	}

	public HttpStatus getStatus() {
		return status;
	}

	/**
	 * The single answer to an unknown address, a wrong password and a deleted
	 * account alike — naming which one it was would let anyone test whether a
	 * given email has an account here.
	 */
	public static LoginException invalidCredentials() {
		return new LoginException(HttpStatus.UNAUTHORIZED, "That email or password is incorrect.");
	}

	/** No session cookie, or one that has since expired or been signed out. */
	public static LoginException notSignedIn() {
		return new LoginException(HttpStatus.UNAUTHORIZED, "You are not signed in.");
	}

	/** Signed in, but this account is not allowed in the admin area. */
	public static LoginException adminOnly() {
		return new LoginException(HttpStatus.FORBIDDEN, "This area is for administrators.");
	}

	public static LoginException accountSuspended() {
		return new LoginException(
				HttpStatus.FORBIDDEN, "This account has been suspended. Please contact support.");
	}
}
