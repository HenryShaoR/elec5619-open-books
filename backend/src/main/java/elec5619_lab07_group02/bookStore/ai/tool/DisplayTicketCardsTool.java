package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.dto.DisplayTicketCardsInput;
import elec5619_lab07_group02.bookStore.ticket.TicketResponse;

/**
 * Concrete tool allowing the AI to select and display ticket cards in the frontend chat UI.
 *
 * <p>Receives a list of ticket IDs, fetches authentic ticket details from the 1-minute {@link TicketToolCache}
 * (with fallback to TicketService), appends an {@link AiFunctionCall} to the request-scoped {@code frontendRpcs}
 * collecting parameter, and returns {@code null} ({@link Void}) so no output payload is sent back to the LLM.
 */
@Component
public class DisplayTicketCardsTool extends AiTool<DisplayTicketCardsInput, Void> {

	public static final String TOOL_NAME = "display_ticket_cards";

	private final TicketToolCache ticketToolCache;

	@Autowired
	public DisplayTicketCardsTool(TicketToolCache ticketToolCache, ObjectMapper objectMapper) {
		super(objectMapper);
		this.ticketToolCache = ticketToolCache;
	}

	public DisplayTicketCardsTool(TicketToolCache ticketToolCache) {
		this(ticketToolCache, AiTool.createDefaultObjectMapper());
	}

	@Override
	public String getName() {
		return TOOL_NAME;
	}

	@Override
	public String getDescription() {
		return "Triggers the frontend UI to display interactive ticket cards for the specified ticket IDs. "
				+ "Call this tool using the ticket IDs obtained from find_user_tickets so the user can view, edit, "
				+ "submit, or cancel their tickets directly in chat. This tool has no output.";
	}

	@Override
	public Map<String, Object> getParameterSchema() {
		return Map.of(
				"type", "object",
				"properties", Map.of(
						"ticketIds", Map.of(
								"type", "array",
								"description", "List of ticket IDs to display to the user as cards",
								"items", Map.of("type", "integer"))),
				"required", List.of("ticketIds"));
	}

	@Override
	public Class<DisplayTicketCardsInput> getInputType() {
		return DisplayTicketCardsInput.class;
	}

	@Override
	public Void execute(DisplayTicketCardsInput input, List<AiFunctionCall> frontendRpcs) {
		return execute(input, null, frontendRpcs);
	}

	@Override
	public Void execute(DisplayTicketCardsInput input, Long userId, List<AiFunctionCall> frontendRpcs) {
		if (input == null || input.ticketIds() == null || input.ticketIds().isEmpty() || userId == null || ticketToolCache == null) {
			return null;
		}

		List<TicketResponse> resolved = ticketToolCache.resolveByIds(userId, input.ticketIds());
		if (resolved != null && !resolved.isEmpty() && frontendRpcs != null) {
			frontendRpcs.add(new AiFunctionCall(TOOL_NAME, resolved));
		}

		return null;
	}
}

