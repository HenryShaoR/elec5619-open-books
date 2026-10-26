package elec5619_lab07_group02.bookStore.sell;

import org.springframework.http.HttpStatus;

public class SellException extends RuntimeException {
	private final HttpStatus status;

	private SellException(HttpStatus status, String message) {
		super(message);
		this.status = status;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public static SellException invalidIsbn() {
		return new SellException(HttpStatus.BAD_REQUEST, "Enter a valid ISBN-10 or ISBN-13.");
	}

	public static SellException bookNotFound() {
		return new SellException(HttpStatus.NOT_FOUND, "No book details were found for this ISBN.");
	}

	public static SellException ebookIsbn() {
		return new SellException(HttpStatus.BAD_REQUEST, "eBooks and audiobooks cannot be listed for resale; only pre-owned physical books are allowed.");
	}

	public static SellException newBookNotAllowed() {
		return new SellException(HttpStatus.BAD_REQUEST, "Only pre-owned books can be listed for sale.");
	}

	public static SellException listingNotFound() {
		return new SellException(HttpStatus.NOT_FOUND, "Listing not found.");
	}

	public static SellException listingUnavailable() {
		return new SellException(HttpStatus.CONFLICT, "Listing is no longer available.");
	}

	public static SellException notOwner() {
		return new SellException(HttpStatus.FORBIDDEN, "You can only change your own listings.");
	}
}
