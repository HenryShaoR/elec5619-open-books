package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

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
 */
@Component
public class BookToolCache extends AiEntityToolCache<BookToolResult> {

	private static final Logger log = LoggerFactory.getLogger(BookToolCache.class);
	public static final String KEY_PREFIX = "ai:book-tool:";

	private final BookEditionRepository editions;

	@Autowired
	public BookToolCache(ExpiringStore store, BookEditionRepository editions, ObjectMapper objectMapper) {
		super(store, objectMapper, BookToolResult.class, KEY_PREFIX, BookToolResult::id);
		this.editions = editions;
	}

	public BookToolCache(ExpiringStore store, BookEditionRepository editions) {
		this(store, editions, AiTool.createDefaultObjectMapper());
	}

	// Overload for un-scoped book caching
	public void cacheAll(Collection<BookToolResult> books) {
		super.cacheAll(null, books);
	}

	public Optional<BookToolResult> resolveById(Long id) {
		return super.resolveById(null, id);
	}

	public List<BookToolResult> resolveByIds(List<Long> ids) {
		return super.resolveByIds(null, ids);
	}

	@Override
	protected Optional<BookToolResult> loadFallback(Long userId, Long id) {
		if (editions == null || id == null) {
			return Optional.empty();
		}
		try {
			Optional<BookEdition> optEdition = editions.findById(id);
			if (optEdition.isPresent()) {
				BookToolResult result = BookToolResult.from(optEdition.get());
				return Optional.ofNullable(result);
			}
		} catch (Exception e) {
			log.debug("Database lookup failed for book ID {}: {}", id, e.getMessage());
		}
		return Optional.empty();
	}
}
