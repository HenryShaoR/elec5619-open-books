package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.dto.BookToolResult;
import elec5619_lab07_group02.bookStore.ai.tool.dto.FindBooksByTagsInput;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.BookTag;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

/**
 * Concrete tool allowing the AI to search the bookstore catalogue by tags.
 *
 * <p>Returns matching book details to the AI and seeds the {@link BookToolCache} with a 1-minute TTL
 * so subsequent {@link DisplayBookCardsTool} calls can reliably fetch authentic book details.
 */
@Component
public class FindBooksByTagsTool extends AiTool<FindBooksByTagsInput, List<BookToolResult>> {

	public static final String TOOL_NAME = "find_books_by_tags";
	public static final int MAX_RESULTS = 10;

	private final BookEditionRepository editions;
	private final BookToolCache bookToolCache;

	@Autowired
	public FindBooksByTagsTool(
			BookEditionRepository editions,
			BookToolCache bookToolCache,
			ObjectMapper objectMapper) {
		super(objectMapper);
		this.editions = editions;
		this.bookToolCache = bookToolCache;
	}

	public FindBooksByTagsTool(BookEditionRepository editions, BookToolCache bookToolCache) {
		this(editions, bookToolCache, AiTool.createDefaultObjectMapper());
	}

	@Override
	public String getName() {
		return TOOL_NAME;
	}

	@Override
	public String getDescription() {
		String tagsList = Arrays.stream(BookTag.values())
				.map(BookTag::name)
				.collect(Collectors.joining(", "));

		return "Searches the bookstore catalogue for books matching one or more category tags. "
				+ "Input a list of tags chosen from: [" + tagsList + "]. "
				+ "Returns matching book details including id, title, authors, isbn, description, and tags.";
	}

	@Override
	public Map<String, Object> getParameterSchema() {
		List<String> allowedTags = Arrays.stream(BookTag.values())
				.map(BookTag::name)
				.toList();

		return Map.of(
				"type", "object",
				"properties", Map.of(
						"tags", Map.of(
								"type", "array",
								"description", "List of category/genre tags to search for",
								"items", Map.of(
										"type", "string",
										"enum", allowedTags))),
				"required", List.of("tags"));
	}

	@Override
	public Class<FindBooksByTagsInput> getInputType() {
		return FindBooksByTagsInput.class;
	}

	@Override
	public List<BookToolResult> execute(FindBooksByTagsInput input, List<AiFunctionCall> frontendRpcs) {
		if (input == null || input.tags() == null || input.tags().isEmpty()) {
			return List.of();
		}

		Set<BookTag> resolvedTags = new LinkedHashSet<>();
		for (String rawTag : input.tags()) {
			BookTag.fromString(rawTag).ifPresent(resolvedTags::add);
		}

		if (resolvedTags.isEmpty()) {
			return List.of();
		}

		List<BookEdition> matchedEditions = editions.findByTagsIn(resolvedTags);
		if (matchedEditions == null || matchedEditions.isEmpty()) {
			return List.of();
		}

		// Rank by count of matching tags descending, then rating descending, then id descending
		Comparator<BookEdition> comparator = Comparator
				.<BookEdition, Long>comparing(e -> countMatchingTags(e, resolvedTags))
				.reversed()
				.thenComparing(Comparator.comparing(BookEdition::getRating, Comparator.nullsLast(Comparator.reverseOrder())))
				.thenComparing(Comparator.comparing(BookEdition::getId, Comparator.nullsLast(Comparator.reverseOrder())));

		List<BookToolResult> results = matchedEditions.stream()
				.sorted(comparator)
				.limit(MAX_RESULTS)
				.map(BookToolResult::from)
				.filter(r -> r != null)
				.toList();

		if (bookToolCache != null) {
			bookToolCache.cacheAll(results);
		}

		return results;
	}

	private long countMatchingTags(BookEdition edition, Set<BookTag> requestedTags) {
		if (edition == null || edition.getTags() == null || requestedTags == null) {
			return 0L;
		}
		return edition.getTags().stream()
				.filter(requestedTags::contains)
				.count();
	}
}
