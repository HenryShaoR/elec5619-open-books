package elec5619_lab07_group02.bookStore.ai.feature;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.AiMessage;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.client.AiModelClient;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;
import elec5619_lab07_group02.bookStore.model.BookTag;

/**
 * Refined Abstraction in the Bridge Pattern for classifying a book into 1 to 3 {@link BookTag}s
 * based on its description.
 */
public class BookTagClassificationFeature extends AiFeature<BookTagClassificationInput, Set<BookTag>> {

	private static final Logger log = LoggerFactory.getLogger(BookTagClassificationFeature.class);
	private static final int MAX_TAGS = 3;

	private final ObjectMapper objectMapper;

	public BookTagClassificationFeature(AiModelClient modelClient) {
		this(modelClient, AiTool.createDefaultObjectMapper());
	}

	BookTagClassificationFeature(AiModelClient modelClient, ObjectMapper objectMapper) {
		super(modelClient);
		this.objectMapper = (objectMapper != null) ? objectMapper : AiTool.createDefaultObjectMapper();
	}

	@Override
	protected boolean isValidInput(BookTagClassificationInput input) {
		return input != null && !input.description().isBlank();
	}

	@Override
	protected String getSystemInstruction() {
		String allowedTags = Arrays.stream(BookTag.values())
				.map(BookTag::name)
				.collect(Collectors.joining(", "));

		return String.format("""
				You are an expert librarian and book classification system.
				Your task is to classify a book into 1 to 3 relevant category tags chosen STRICTLY from this list:
				[%s]

				Rules:
				- Output ONLY a JSON array of 1 to 3 uppercase strings, e.g. ["FICTION", "SCIENCE_FICTION"].
				- Do NOT include any tags that are not in the allowed list above.
				- Base your selection primarily on the provided book description and themes.
				- Do NOT include markdown code fences, headers, or any other explanatory text.
				""", allowedTags);
	}

	@Override
	protected List<AiMessage> buildMessages(BookTagClassificationInput input) {
		StringBuilder sb = new StringBuilder();
		if (!input.title().isBlank()) {
			sb.append("Title: ").append(input.title()).append("\n");
		}
		if (!input.authors().isEmpty()) {
			sb.append("Author(s): ").append(String.join(", ", input.authors())).append("\n");
		}
		sb.append("Description:\n").append(input.description()).append("\n\n");
		sb.append("Classify this book into 1 to 3 allowed tags as a JSON array:");

		return List.of(AiMessage.user(sb.toString()));
	}

	@Override
	protected Optional<Set<BookTag>> parseResponse(AiResponse response, BookTagClassificationInput input) {
		if (response == null || response.content().isBlank()) {
			return Optional.empty();
		}

		String raw = response.content().trim();
		// Strip markdown code fences if present (e.g. ```json ... ```)
		if (raw.startsWith("```")) {
			raw = raw.replaceAll("^```(?:json)?\\s*", "").replaceAll("\\s*```$", "").trim();
		}

		Set<BookTag> resolvedTags = new LinkedHashSet<>();

		try {
			JsonNode root = objectMapper.readTree(raw);
			if (root.isArray()) {
				for (JsonNode item : root) {
					if (item.isTextual()) {
						BookTag.fromString(item.asText()).ifPresent(resolvedTags::add);
						if (resolvedTags.size() >= MAX_TAGS) {
							break;
						}
					}
				}
			}
		} catch (Exception e) {
			log.debug("Failed to parse JSON array from model output '{}', attempting token extraction fallback", raw);
			// Fallback: extract any valid tag names from the raw text
			for (BookTag tag : BookTag.values()) {
				if (raw.toUpperCase().contains(tag.name()) || raw.toUpperCase().contains(tag.getDisplayName().toUpperCase())) {
					resolvedTags.add(tag);
					if (resolvedTags.size() >= MAX_TAGS) {
						break;
					}
				}
			}
		}

		return resolvedTags.isEmpty() ? Optional.empty() : Optional.of(resolvedTags);
	}

	@Override
	protected Double getTemperature() {
		return 0.1;
	}

	@Override
	protected Integer getMaxOutputTokens() {
		return 128;
	}

	@Override
	protected String getResponseMimeType() {
		return "application/json";
	}
}
