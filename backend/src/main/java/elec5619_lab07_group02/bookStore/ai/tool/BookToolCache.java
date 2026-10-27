package elec5619_lab07_group02.bookStore.ai.tool;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.tool.dto.BookToolResult;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.util.ExpiringStore;

/**
 * Short-lived (1-minute TTL) cache in Redis via {@link ExpiringStore} with transparent
 * fallback to {@link BookEditionRepository}.
 *
 * <p>Shared between {@link FindBooksByTagsTool} (which populates the cache) and
 * {@link DisplayBookCardsTool} (which retrieves book details by ID to trigger frontend book card rendering).
 */
@Component
public class BookToolCache {

	private static final Logger log = LoggerFactory.getLogger(BookToolCache.class);
	public static final String KEY_PREFIX = "ai:book-tool:";
	public static final Duration TTL = Duration.ofMinutes(1);

	private final ExpiringStore store;
	private final BookEditionRepository editions;
	private final ObjectMapper objectMapper;

	@Autowired
	public BookToolCache(ExpiringStore store, BookEditionRepository editions, ObjectMapper objectMapper) {
		this.store = store;
		this.editions = editions;
		this.objectMapper = (objectMapper != null) ? objectMapper : AiTool.createDefaultObjectMapper();
	}

	public void cacheAll(Collection<BookToolResult> books) {
		if (books == null || books.isEmpty() || store == null) {
			return;
		}
		for (BookToolResult book : books) {
			if (book != null && book.id() != null) {
				try {
					String json = objectMapper.writeValueAsString(book);
					store.put(KEY_PREFIX + book.id(), json, TTL);
				} catch (Exception e) {
					log.warn("Failed to cache BookToolResult for ID {}: {}", book.id(), e.getMessage());
				}
			}
		}
	}

	public Optional<BookToolResult> resolveById(Long id) {
		if (id == null) {
			return Optional.empty();
		}

		if (store != null) {
			try {
				Optional<String> cachedJson = store.get(KEY_PREFIX + id);
				if (cachedJson.isPresent() && !cachedJson.get().isBlank()) {
					BookToolResult cached = objectMapper.readValue(cachedJson.get(), BookToolResult.class);
					return Optional.ofNullable(cached);
				}
			} catch (Exception e) {
				log.debug("Cache read failed for book ID {}, falling back to database: {}", id, e.getMessage());
			}
		}

		if (editions != null) {
			Optional<BookEdition> optEdition = editions.findById(id);
			if (optEdition.isPresent()) {
				BookToolResult result = BookToolResult.from(optEdition.get());
				if (result != null) {
					cacheAll(List.of(result));
					return Optional.of(result);
				}
			}
		}

		return Optional.empty();
	}

	public List<BookToolResult> resolveByIds(List<Long> ids) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}

		Set<Long> uniqueIds = new LinkedHashSet<>(ids);
		List<BookToolResult> results = new ArrayList<>();
		for (Long id : uniqueIds) {
			resolveById(id).ifPresent(results::add);
		}
		return results;
	}
}

