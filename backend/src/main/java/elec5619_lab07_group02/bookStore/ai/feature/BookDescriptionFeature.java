package elec5619_lab07_group02.bookStore.ai.feature;

import java.util.List;
import java.util.Optional;

import elec5619_lab07_group02.bookStore.ai.AiMessage;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.client.AiModelClient;

/**
 * Refined Abstraction in the Bridge Pattern for generating a bookstore book synopsis.
 *
 * <p>Receives {@link BookDescriptionInput} metadata, prompts the bridged {@link AiModelClient},
 * and returns a clean, publication-ready synopsis.
 */
public class BookDescriptionFeature extends AiFeature<BookDescriptionInput, String> {

	private static final String SYSTEM_INSTRUCTION = """
			You are an expert bookstore editor and copywriter.
			Your task is to write an engaging, professional, and accurate book description/synopsis suitable for a bookstore catalogue.

			Guidelines:
			- Write 1 to 2 concise paragraphs (approximately 80 to 200 words).
			- Focus on the premise, themes, and what makes the book worth reading.
			- Do NOT include major plot spoilers.
			- Markdown formatting (such as italics for titles or bold for emphasis) is permitted where appropriate.
			- Do NOT include redundant leading headers (e.g., "Synopsis:", "About the Book:").
			- Do NOT wrap the entire output in quotation marks.
			""";

	public BookDescriptionFeature(AiModelClient modelClient) {
		super(modelClient);
	}

	@Override
	protected boolean isValidInput(BookDescriptionInput input) {
		return input != null && !input.title().isBlank();
	}

	@Override
	protected String getSystemInstruction() {
		return SYSTEM_INSTRUCTION;
	}

	@Override
	protected List<AiMessage> buildMessages(BookDescriptionInput input) {
		StringBuilder sb = new StringBuilder();
		sb.append("Please write a compelling bookstore description for the following book:\n");
		sb.append("Title: ").append(input.title()).append("\n");

		if (!input.authors().isEmpty()) {
			sb.append("Author(s): ").append(String.join(", ", input.authors())).append("\n");
		}
		if (input.bookType() != null && !input.bookType().isBlank()) {
			sb.append("Format: ").append(input.bookType()).append("\n");
		}
		if (input.publisher() != null && !input.publisher().isBlank()) {
			sb.append("Publisher: ").append(input.publisher()).append("\n");
		}
		if (input.publishYear() != null && !input.publishYear().isBlank()) {
			sb.append("Publication Year: ").append(input.publishYear()).append("\n");
		}
		if (input.isbn13() != null && !input.isbn13().isBlank()) {
			sb.append("ISBN-13: ").append(input.isbn13()).append("\n");
		}

		return List.of(AiMessage.user(sb.toString()));
	}

	@Override
	protected Optional<String> parseResponse(AiResponse response, BookDescriptionInput input) {
		if (response == null || response.content().isBlank()) {
			return Optional.empty();
		}

		String text = response.content().trim();

		// Remove surrounding quotes if present
		if (text.startsWith("\"") && text.endsWith("\"") && text.length() > 2) {
			text = text.substring(1, text.length() - 1).trim();
		}

		// Remove common leading labels or conversational prefixes
		text = text.replaceAll("(?i)^(Here is a (brief |compelling |concise )?(synopsis|description|summary)( of the book)?:\\s*)", "");
		text = text.replaceAll("(?i)^(Synopsis|Description|Summary):\\s*", "");

		// In case quotes were inside
		if (text.startsWith("\"") && text.endsWith("\"") && text.length() > 2) {
			text = text.substring(1, text.length() - 1).trim();
		}

		return text.isBlank() ? Optional.empty() : Optional.of(text.trim());
	}

	@Override
	protected Double getTemperature() {
		return 0.5;
	}

	@Override
	protected Integer getMaxOutputTokens() {
		return 512;
	}

	@Override
	protected boolean isWebSearchEnabled() {
		return true;
	}
}
