package elec5619_lab07_group02.bookStore.ai;

import java.util.List;

/**
 * Input metadata supplied to {@link BookDescriptionFeature} for generating a book description.
 *
 * @param title       title of the book (required)
 * @param authors     list of author names
 * @param isbn13      ISBN-13 identifier if available
 * @param publisher   publisher name if available
 * @param publishYear year of publication if available
 * @param bookType    format/type of the book (e.g. PAPERBACK, HARDCOVER, EBOOK, AUDIOBOOK)
 */
public record BookDescriptionInput(
		String title,
		List<String> authors,
		String isbn13,
		String publisher,
		String publishYear,
		String bookType) {

	public BookDescriptionInput {
		title = (title == null) ? "" : title.trim();
		authors = (authors == null) ? List.of() : List.copyOf(authors);
	}

	public static BookDescriptionInput of(String title, List<String> authors) {
		return new BookDescriptionInput(title, authors, null, null, null, null);
	}
}

