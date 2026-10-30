package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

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
 */
@Component
public class TicketToolCache extends AiEntityToolCache<TicketResponse> {

	private static final Logger log = LoggerFactory.getLogger(TicketToolCache.class);
	public static final String KEY_PREFIX = "ai:ticket-tool:";

	private final TicketService ticketService;

	@Autowired
	public TicketToolCache(ExpiringStore store, TicketService ticketService, ObjectMapper objectMapper) {
		super(store, objectMapper, TicketResponse.class, KEY_PREFIX, TicketResponse::id);
		this.ticketService = ticketService;
	}

	public TicketToolCache(ExpiringStore store, TicketService ticketService) {
		this(store, ticketService, AiTool.createDefaultObjectMapper());
	}

	@Override
	protected Optional<TicketResponse> loadFallback(Long userId, Long ticketId) {
		if (ticketService == null || userId == null || ticketId == null) {
			return Optional.empty();
		}
		try {
			TicketResponse ticket = ticketService.get(userId, ticketId);
			return Optional.ofNullable(ticket);
		} catch (Exception e) {
			log.debug("TicketService lookup failed for user {} ticket {}: {}", userId, ticketId, e.getMessage());
			return Optional.empty();
		}
	}
}
