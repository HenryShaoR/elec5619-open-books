package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.dto.FindUserTicketsInput;
import elec5619_lab07_group02.bookStore.ticket.Ticket;
import elec5619_lab07_group02.bookStore.ticket.TicketResponse;
import elec5619_lab07_group02.bookStore.ticket.TicketService;

/**
 * Concrete tool allowing the AI to search or inspect the signed-in user's customer support tickets.
 *
 * <p>Returns matching ticket details to the AI and seeds the {@link TicketToolCache} with a 1-minute TTL
 * so subsequent {@link DisplayTicketCardsTool} calls can reliably fetch authentic ticket details.
 */
@Component
public class FindUserTicketsTool extends AiTool<FindUserTicketsInput, List<TicketResponse>> {

	private static final Logger log = LoggerFactory.getLogger(FindUserTicketsTool.class);
	public static final String TOOL_NAME = "find_user_tickets";
	public static final int MAX_RESULTS = 10;

	private final TicketService ticketService;
	private final TicketToolCache ticketToolCache;

	@Autowired
	public FindUserTicketsTool(
			TicketService ticketService,
			TicketToolCache ticketToolCache,
			ObjectMapper objectMapper) {
		super(objectMapper);
		this.ticketService = ticketService;
		this.ticketToolCache = ticketToolCache;
	}

	public FindUserTicketsTool(TicketService ticketService, TicketToolCache ticketToolCache) {
		this(ticketService, ticketToolCache, AiTool.createDefaultObjectMapper());
	}

	@Override
	public String getName() {
		return TOOL_NAME;
	}

	@Override
	public String getDescription() {
		return "Searches or looks up the signed-in user's customer support tickets (RETURN, REFUND, SELL, GENERAL). "
				+ "Can filter by specific ticketId, ticket type (RETURN, REFUND, SELL, GENERAL), or ticket state (DRAFT, OPEN, CLOSED). "
				+ "Returns matching ticket details including id, type, state, subject, description, resolution, adminNote, "
				+ "expectedAmount, approvedAmount, refundStatus, and sellerPayment.";
	}

	@Override
	public Map<String, Object> getParameterSchema() {
		return Map.of(
				"type", "object",
				"properties", Map.of(
						"ticketId", Map.of(
								"type", "integer",
								"description", "Optional specific ticket ID to look up"),
						"type", Map.of(
								"type", "string",
								"enum", List.of("RETURN", "REFUND", "SELL", "GENERAL"),
								"description", "Optional ticket type filter"),
						"state", Map.of(
								"type", "string",
								"enum", List.of("DRAFT", "OPEN", "CLOSED"),
								"description", "Optional ticket state filter")));
	}

	@Override
	public Class<FindUserTicketsInput> getInputType() {
		return FindUserTicketsInput.class;
	}

	@Override
	public List<TicketResponse> execute(FindUserTicketsInput input, List<AiFunctionCall> frontendRpcs) {
		return execute(input, null, frontendRpcs);
	}

	@Override
	public List<TicketResponse> execute(FindUserTicketsInput input, Long userId, List<AiFunctionCall> frontendRpcs) {
		if (userId == null) {
			log.warn("FindUserTicketsTool called without an authenticated userId.");
			return List.of();
		}

		Ticket.Type filterType = null;
		if (input != null && input.type() != null && !input.type().isBlank()) {
			try {
				filterType = Ticket.Type.valueOf(input.type().trim().toUpperCase());
			} catch (Exception ignored) {}
		}

		Ticket.State filterState = null;
		if (input != null && input.state() != null && !input.state().isBlank()) {
			try {
				filterState = Ticket.State.valueOf(input.state().trim().toUpperCase());
			} catch (Exception ignored) {}
		}

		if (input != null && input.ticketId() != null) {
			try {
				TicketResponse ticket = ticketService.get(userId, input.ticketId());
				if (ticket != null) {
					if (filterType != null && ticket.type() != filterType) {
						return List.of();
					}
					if (filterState != null && ticket.state() != filterState) {
						return List.of();
					}
					if (ticketToolCache != null) {
						ticketToolCache.cacheAll(userId, List.of(ticket));
					}
					return List.of(ticket);
				}
			} catch (Exception e) {
				log.debug("Ticket ID {} lookup failed for user {}: {}", input.ticketId(), userId, e.getMessage());
				return List.of();
			}
		}

		List<TicketResponse> mine;
		try {
			mine = ticketService.mine(userId);
		} catch (Exception e) {
			log.warn("Failed to fetch tickets for user {}: {}", userId, e.getMessage());
			return List.of();
		}

		if (mine == null || mine.isEmpty()) {
			return List.of();
		}

		final Ticket.Type finalFilterType = filterType;
		final Ticket.State finalFilterState = filterState;

		List<TicketResponse> results = mine.stream()
				.filter(t -> finalFilterType == null || t.type() == finalFilterType)
				.filter(t -> finalFilterState == null || t.state() == finalFilterState)
				.limit(MAX_RESULTS)
				.toList();

		if (ticketToolCache != null) {
			ticketToolCache.cacheAll(userId, results);
		}

		return results;
	}
}

