package elec5619_lab07_group02.bookStore.exception;

import org.springframework.http.HttpStatus;

/** A moderation action that cannot be carried out, with the status to return. */
public class UserAdminException extends RuntimeException {

	private final HttpStatus status;

	private UserAdminException(HttpStatus status, String message) {
		super(message);
		this.status = status;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public static UserAdminException notFound() {
		return new UserAdminException(HttpStatus.NOT_FOUND, "No such user.");
	}

	/** Suspending yourself locks you out of the console you are standing in. */
	public static UserAdminException cannotSuspendSelf() {
		return new UserAdminException(
				HttpStatus.CONFLICT, "You can't suspend your own account.");
	}

	public static UserAdminException cannotSuspendAdmin() {
		return new UserAdminException(
				HttpStatus.CONFLICT, "Administrators can't be suspended from here.");
	}
}
