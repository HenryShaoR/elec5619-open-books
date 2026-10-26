package elec5619_lab07_group02.bookStore.dto.request;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * A book being added to the catalogue.
 *
 * <p>Authors arrive as names, not ids: the person typing this in has a book in
 * front of them, not a foreign key. The service turns each name into a row,
 * reusing one that already matches.
 */
public record BookRequest(
		@NotBlank @Size(max = 200) String title,

		List<@NotBlank @Size(max = 100) String> authors,

		// 13 digits, or nothing at all — a book with no ISBN still has to be
		// listable, which is why edition_id and not the ISBN is the key.
		@Pattern(regexp = "^$|^[\\d-]{13,17}$|^\\d{13}$", message = "An ISBN-13 is 13 digits")
		String isbn13,

		@DecimalMin(value = "0.0", message = "Price cannot be negative")
		@Digits(integer = 8, fraction = 2)
		BigDecimal price,

		@Size(max = 20) String bookType,

		Integer pageNumber,

		String description,

		@Size(max = 2000) String coverImage,

		String publishYear,

		String publisher,

		List<CopyRequest> copies,

		List<String> tags) {

	public BookRequest(
			String title,
			List<String> authors,
			String isbn13,
			BigDecimal price,
			String bookType,
			Integer pageNumber,
			String description,
			String coverImage,
			String publishYear,
			String publisher,
			List<CopyRequest> copies) {
		this(title, authors, isbn13, price, bookType, pageNumber, description, coverImage, publishYear, publisher, copies, List.of());
	}
}
