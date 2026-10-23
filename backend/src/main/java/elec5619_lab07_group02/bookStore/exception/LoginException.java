package elec5619_lab07_group02.bookStore.exception;

import org.springframework.http.HttpStatus;

/** A sign-in that cannot be granted, carrying the status to return. */
public class LoginException extends RuntimeException {

	private final HttpStatus status;
	private final String mfaTicket;

	public LoginException(HttpStatus status, String message) {
		this(status, message, null);
	}

	public LoginException(HttpStatus status, String message, String mfaTicket) {
		super(message);
		this.status = status;
		this.mfaTicket = mfaTicket;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getMfaTicket() {
		return mfaTicket;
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

	/** Password matched, but the account requires a TOTP code or recovery key to finish signing in. */
	public static LoginException totpRequired(String mfaTicket) {
		return new LoginException(
				HttpStatus.PRECONDITION_REQUIRED, "Two-factor authentication code is required.", mfaTicket);
	}

	public static LoginException totpRequired() {
		return totpRequired(null);
	}

	/** The 6-digit TOTP code did not match the account's active TOTP secret. */
	public static LoginException invalidTotpCode() {
		return new LoginException(
				HttpStatus.UNAUTHORIZED, "Invalid two-factor authentication code.");
	}

	/** The recovery key did not match the account's stored recovery key. */
	public static LoginException invalidRecoveryKey() {
		return new LoginException(
				HttpStatus.UNAUTHORIZED, "Invalid recovery key.");
	}

	public static LoginException mfaSessionExpired() {
		return new LoginException(
				HttpStatus.UNAUTHORIZED, "Two-factor authentication session expired. Please sign in again.");
	}
}
