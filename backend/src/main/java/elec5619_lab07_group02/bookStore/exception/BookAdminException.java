package elec5619_lab07_group02.bookStore.exception;

import org.springframework.http.HttpStatus;

/** A catalogue change that cannot go through, with the status to return. */
public class BookAdminException extends RuntimeException {

	private final HttpStatus status;

	private BookAdminException(HttpStatus status, String message) {
		super(message);
		this.status = status;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public static BookAdminException badRequest(String message) {
		return new BookAdminException(HttpStatus.BAD_REQUEST, message);
	}

	public static BookAdminException notFound() {
		return new BookAdminException(HttpStatus.NOT_FOUND, "No such book.");
	}

	public static BookAdminException isbnAlreadyListed() {
		return new BookAdminException(
				HttpStatus.CONFLICT, "That ISBN is already in the catalogue.");
	}

	public static BookAdminException invalidDigitalBook(String message) {
		return new BookAdminException(HttpStatus.BAD_REQUEST, message);
	}

	public static BookAdminException storageUnavailable() {
		return new BookAdminException(HttpStatus.SERVICE_UNAVAILABLE,
				"Private book storage is not configured.");
	}

	/**
	 * book_copies references an edition with no ON DELETE rule, so the database
	 * refuses rather than orphaning somebody's listing. Say so plainly instead
	 * of returning the constraint violation.
	 */
	public static BookAdminException stillHasCopies() {
		return new BookAdminException(
				HttpStatus.CONFLICT,
				"People have copies of this book listed. Remove those first.");
	}
}
