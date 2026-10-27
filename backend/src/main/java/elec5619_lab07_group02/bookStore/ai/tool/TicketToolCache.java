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

import elec5619_lab07_group02.bookStore.ticket.TicketResponse;
import elec5619_lab07_group02.bookStore.ticket.TicketService;
import elec5619_lab07_group02.bookStore.util.ExpiringStore;

/**
 * Short-lived (1-minute TTL) cache in Redis via {@link ExpiringStore} with transparent
 * fallback to {@link TicketService}.
 *
 * <p>Shared between {@link FindUserTicketsTool} (which populates the cache) and
 * {@link DisplayTicketCardsTool} (which retrieves ticket details by ID to trigger frontend card rendering).
 */
@Component
public class TicketToolCache {

	private static final Logger log = LoggerFactory.getLogger(TicketToolCache.class);
	public static final String KEY_PREFIX = "ai:ticket-tool:";
	public static final Duration TTL = Duration.ofMinutes(1);

	private final ExpiringStore store;
	private final TicketService ticketService;
	private final ObjectMapper objectMapper;

	@Autowired
	public TicketToolCache(ExpiringStore store, TicketService ticketService, ObjectMapper objectMapper) {
		this.store = store;
		this.ticketService = ticketService;
		this.objectMapper = (objectMapper != null) ? objectMapper : AiTool.createDefaultObjectMapper();
	}

	public TicketToolCache(ExpiringStore store, TicketService ticketService) {
		this(store, ticketService, AiTool.createDefaultObjectMapper());
	}

	public void cacheAll(Long userId, Collection<TicketResponse> tickets) {
		if (userId == null || tickets == null || tickets.isEmpty() || store == null) {
			return;
		}
		for (TicketResponse ticket : tickets) {
			if (ticket != null && ticket.id() != null) {
				try {
					String json = objectMapper.writeValueAsString(ticket);
					store.put(buildKey(userId, ticket.id()), json, TTL);
				} catch (Exception e) {
					log.warn("Failed to cache TicketResponse for user {} ticket ID {}: {}", userId, ticket.id(), e.getMessage());
				}
			}
		}
	}

	public Optional<TicketResponse> resolveById(Long userId, Long ticketId) {
		if (userId == null || ticketId == null) {
			return Optional.empty();
		}

		if (store != null) {
			try {
				Optional<String> cachedJson = store.get(buildKey(userId, ticketId));
				if (cachedJson.isPresent() && !cachedJson.get().isBlank()) {
					TicketResponse cached = objectMapper.readValue(cachedJson.get(), TicketResponse.class);
					return Optional.ofNullable(cached);
				}
			} catch (Exception e) {
				log.debug("Cache read failed for ticket ID {}, falling back to TicketService: {}", ticketId, e.getMessage());
			}
		}

		if (ticketService != null) {
			try {
				TicketResponse ticket = ticketService.get(userId, ticketId);
				if (ticket != null) {
					cacheAll(userId, List.of(ticket));
					return Optional.of(ticket);
				}
			} catch (Exception e) {
				log.debug("TicketService lookup failed for user {} ticket {}: {}", userId, ticketId, e.getMessage());
			}
		}

		return Optional.empty();
	}

	public List<TicketResponse> resolveByIds(Long userId, List<Long> ticketIds) {
		if (userId == null || ticketIds == null || ticketIds.isEmpty()) {
			return List.of();
		}

		Set<Long> uniqueIds = new LinkedHashSet<>(ticketIds);
		List<TicketResponse> results = new ArrayList<>();
		for (Long id : uniqueIds) {
			resolveById(userId, id).ifPresent(results::add);
		}
		return results;
	}

	private String buildKey(Long userId, Long ticketId) {
		return KEY_PREFIX + userId + ":" + ticketId;
	}
}

