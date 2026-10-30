package elec5619_lab07_group02.bookStore.ai.tool;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.util.ExpiringStore;

/**
 * Generic abstract base class for AI tool entity caches.
 * Handles Redis JSON serialization via {@link ExpiringStore}, short-lived TTLs,
 * error handling, and batch resolution.
 *
 * @param <T> DTO entity type being cached
 */
public abstract class AiEntityToolCache<T> {

	private static final Logger log = LoggerFactory.getLogger(AiEntityToolCache.class);
	public static final Duration DEFAULT_TTL = Duration.ofMinutes(1);

	private final ExpiringStore store;
	private final ObjectMapper objectMapper;
	private final Class<T> entityType;
	private final String keyPrefix;
	private final Function<T, Long> idExtractor;

	protected AiEntityToolCache(
			ExpiringStore store,
			ObjectMapper objectMapper,
			Class<T> entityType,
			String keyPrefix,
			Function<T, Long> idExtractor) {
		this.store = store;
		this.objectMapper = (objectMapper != null) ? objectMapper : AiTool.createDefaultObjectMapper();
		this.entityType = entityType;
		this.keyPrefix = keyPrefix;
		this.idExtractor = idExtractor;
	}

	protected String buildKey(Long userId, Long entityId) {
		if (userId != null) {
			return keyPrefix + userId + ":" + entityId;
		}
		return keyPrefix + entityId;
	}

	public void cacheAll(Long userId, Collection<T> items) {
		if (items == null || items.isEmpty() || store == null) {
			return;
		}
		for (T item : items) {
			if (item != null) {
				Long id = idExtractor.apply(item);
				if (id != null) {
					try {
						String json = objectMapper.writeValueAsString(item);
						store.put(buildKey(userId, id), json, DEFAULT_TTL);
					} catch (Exception e) {
						log.warn("Failed to cache {} for ID {}: {}", entityType.getSimpleName(), id, e.getMessage());
					}
				}
			}
		}
	}

	public Optional<T> resolveById(Long userId, Long entityId) {
		if (entityId == null) {
			return Optional.empty();
		}

		if (store != null) {
			try {
				Optional<String> cachedJson = store.get(buildKey(userId, entityId));
				if (cachedJson.isPresent() && !cachedJson.get().isBlank()) {
					T cached = objectMapper.readValue(cachedJson.get(), entityType);
					return Optional.ofNullable(cached);
				}
			} catch (Exception e) {
				log.debug("Cache read failed for {} ID {}: {}", entityType.getSimpleName(), entityId, e.getMessage());
			}
		}

		Optional<T> fallbackResult = loadFallback(userId, entityId);
		fallbackResult.ifPresent(item -> cacheAll(userId, List.of(item)));
		return fallbackResult;
	}

	public List<T> resolveByIds(Long userId, List<Long> entityIds) {
		if (entityIds == null || entityIds.isEmpty()) {
			return List.of();
		}

		Set<Long> uniqueIds = new LinkedHashSet<>(entityIds);
		List<T> results = new ArrayList<>();
		for (Long id : uniqueIds) {
			resolveById(userId, id).ifPresent(results::add);
		}
		return results;
	}

	/**
	 * Subclasses provide their specific backend data fallback (e.g. database or service lookup).
	 */
	protected abstract Optional<T> loadFallback(Long userId, Long entityId);
}

