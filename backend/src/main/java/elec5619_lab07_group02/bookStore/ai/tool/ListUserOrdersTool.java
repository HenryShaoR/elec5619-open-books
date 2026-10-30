package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.dto.ListUserOrdersInput;
import elec5619_lab07_group02.bookStore.ai.tool.dto.OrderSummaryDto;
import elec5619_lab07_group02.bookStore.dto.response.PurchaseOrderResponse;
import elec5619_lab07_group02.bookStore.service.PurchaseService;

/**
 * Concrete tool allowing the AI to list the signed-in user's recent orders.
 *
 * <p>Returns order-level metadata (orderId, createdAt, orderStatus, totalAmount, itemCount)
 * capped at the 10 most recent orders and seeds the {@link OrderToolCache}.
 */
@Component
public class ListUserOrdersTool extends AiTool<ListUserOrdersInput, List<OrderSummaryDto>> {

	private static final Logger log = LoggerFactory.getLogger(ListUserOrdersTool.class);
	public static final String TOOL_NAME = "list_user_orders";
	public static final int MAX_RESULTS = 10;

	private final PurchaseService purchaseService;
	private final OrderToolCache orderToolCache;

	@Autowired
	public ListUserOrdersTool(
			PurchaseService purchaseService,
			OrderToolCache orderToolCache,
			ObjectMapper objectMapper) {
		super(objectMapper);
		this.purchaseService = purchaseService;
		this.orderToolCache = orderToolCache;
	}

	public ListUserOrdersTool(PurchaseService purchaseService, OrderToolCache orderToolCache) {
		this(purchaseService, orderToolCache, AiTool.createDefaultObjectMapper());
	}

	@Override
	public String getName() {
		return TOOL_NAME;
	}

	@Override
	public String getDescription() {
		return "Lists up to 10 recent orders placed by the signed-in user. "
				+ "Returns orderId, createdAt, orderStatus, totalAmount, and itemCount. "
				+ "Use this when a user asks about their recent orders or wants to initiate a refund without providing an Order ID. "
				+ "Always call display_order_cards afterwards with the order IDs so interactive cards appear in chat.";
	}

	@Override
	public Map<String, Object> getParameterSchema() {
		return Map.of(
				"type", "object",
				"properties", Map.of());
	}

	@Override
	public Class<ListUserOrdersInput> getInputType() {
		return ListUserOrdersInput.class;
	}

	@Override
	public List<OrderSummaryDto> execute(ListUserOrdersInput input, List<AiFunctionCall> frontendRpcs) {
		return execute(input, null, frontendRpcs);
	}

	@Override
	public List<OrderSummaryDto> execute(ListUserOrdersInput input, Long userId, List<AiFunctionCall> frontendRpcs) {
		if (userId == null) {
			log.warn("list_user_orders called without authenticated userId.");
			return List.of();
		}

		try {
			List<PurchaseOrderResponse> orders = purchaseService.getPurchaseOrders(userId);
			if (orders == null || orders.isEmpty()) {
				return List.of();
			}

			List<OrderSummaryDto> summaries = orders.stream()
					.limit(MAX_RESULTS)
					.map(o -> new OrderSummaryDto(
							o.orderId(),
							o.orderDate(),
							o.orderStatus(),
							o.totalAmount(),
							o.books() != null ? o.books().size() : 0))
					.toList();

			if (orderToolCache != null) {
				orderToolCache.cacheAll(userId, summaries);
			}

			return summaries;
		} catch (Exception e) {
			log.error("Failed to query orders for user {}: {}", userId, e.getMessage(), e);
			return List.of();
		}
	}
}

