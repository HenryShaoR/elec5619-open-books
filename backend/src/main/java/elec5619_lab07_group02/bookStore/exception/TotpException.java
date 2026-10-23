package elec5619_lab07_group02.bookStore.exception;

import org.springframework.http.HttpStatus;

/** Domain exception for TOTP setup, verification, and disable operations. */
public class TotpException extends RuntimeException {

	private final HttpStatus status;

	private TotpException(HttpStatus status, String message) {
		super(message);
		this.status = status;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public static TotpException notSetup() {
		return new TotpException(
				HttpStatus.BAD_REQUEST, "TOTP has not been set up for this account.");
	}

	public static TotpException alreadyEnabled() {
		return new TotpException(
				HttpStatus.CONFLICT, "Two-factor authentication is already enabled for this account.");
	}

	public static TotpException invalidCode() {
		return new TotpException(
				HttpStatus.BAD_REQUEST,
				"Invalid verification code. Please check your authenticator app and try again.");
	}

	public static TotpException invalidRecoveryOrCode() {
		return new TotpException(
				HttpStatus.BAD_REQUEST,
				"Invalid recovery key or verification code.");
	}
}

