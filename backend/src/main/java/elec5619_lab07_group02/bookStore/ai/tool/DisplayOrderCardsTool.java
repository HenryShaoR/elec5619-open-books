package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.dto.DisplayOrderCardsInput;
import elec5619_lab07_group02.bookStore.ai.tool.dto.OrderSummaryDto;

/**
 * Concrete tool allowing the AI to select and display interactive order cards in the frontend chat UI.
 *
 * <p>Receives a list of order IDs, fetches authentic order summary details from {@link OrderToolCache}
 * (with fallback to PurchaseService and ownership verification), appends an {@link AiFunctionCall} to the
 * request-scoped {@code frontendRpcs}, and returns {@code null} ({@link Void}) so no payload is sent back to the LLM.
 */
@Component
public class DisplayOrderCardsTool extends AiTool<DisplayOrderCardsInput, Void> {

	public static final String TOOL_NAME = "display_order_cards";

	private final OrderToolCache orderToolCache;

	@Autowired
	public DisplayOrderCardsTool(OrderToolCache orderToolCache, ObjectMapper objectMapper) {
		super(objectMapper);
		this.orderToolCache = orderToolCache;
	}

	public DisplayOrderCardsTool(OrderToolCache orderToolCache) {
		this(orderToolCache, AiTool.createDefaultObjectMapper());
	}

	@Override
	public String getName() {
		return TOOL_NAME;
	}

	@Override
	public String getDescription() {
		return "Triggers the frontend chat UI to display interactive order cards for the specified order IDs. "
				+ "Call this tool using the order IDs obtained from list_user_orders so the user can easily view and select an order. "
				+ "This tool has no output.";
	}

	@Override
	public Map<String, Object> getParameterSchema() {
		return Map.of(
				"type", "object",
				"properties", Map.of(
						"orderIds", Map.of(
								"type", "array",
								"description", "List of order IDs to display to the user as cards",
								"items", Map.of("type", "integer"))),
				"required", List.of("orderIds"));
	}

	@Override
	public Class<DisplayOrderCardsInput> getInputType() {
		return DisplayOrderCardsInput.class;
	}

	@Override
	public Void execute(DisplayOrderCardsInput input, List<AiFunctionCall> frontendRpcs) {
		return execute(input, null, frontendRpcs);
	}

	@Override
	public Void execute(DisplayOrderCardsInput input, Long userId, List<AiFunctionCall> frontendRpcs) {
		if (input == null || input.orderIds() == null || input.orderIds().isEmpty() || userId == null || orderToolCache == null) {
			return null;
		}

		List<OrderSummaryDto> resolved = orderToolCache.resolveByIds(userId, input.orderIds());
		if (resolved != null && !resolved.isEmpty() && frontendRpcs != null) {
			frontendRpcs.add(new AiFunctionCall(TOOL_NAME, resolved));
		}

		return null;
	}
}

