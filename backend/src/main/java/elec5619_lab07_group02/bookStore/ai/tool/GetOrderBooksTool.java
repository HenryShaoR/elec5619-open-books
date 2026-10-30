package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.dto.GetOrderBooksInput;
import elec5619_lab07_group02.bookStore.ai.tool.dto.OrderBookItemDto;
import elec5619_lab07_group02.bookStore.service.PurchaseService;

/**
 * Concrete tool allowing the AI to inspect all book items within a specified order.
 *
 * <p>Returns bookCopyId, title, isbn, format, transactionMode, paidAmount, and return status
 * so the AI can resolve the exact copy ID to raise a REFUND or RETURN ticket.
 */
@Component
public class GetOrderBooksTool extends AiTool<GetOrderBooksInput, List<OrderBookItemDto>> {

	private static final Logger log = LoggerFactory.getLogger(GetOrderBooksTool.class);
	public static final String TOOL_NAME = "get_order_books";

	private final PurchaseService purchaseService;

	@Autowired
	public GetOrderBooksTool(PurchaseService purchaseService, ObjectMapper objectMapper) {
		super(objectMapper);
		this.purchaseService = purchaseService;
	}

	public GetOrderBooksTool(PurchaseService purchaseService) {
		this(purchaseService, AiTool.createDefaultObjectMapper());
	}

	@Override
	public String getName() {
		return TOOL_NAME;
	}

	@Override
	public String getDescription() {
		return "Retrieves the list of books in a specific order owned by the signed-in user. "
				+ "Requires the orderId. "
				+ "Returns each book's bookCopyId (null for digital books), title, isbn, format (e.g. PAPERBACK, EBOOK, AUDIOBOOK), "
				+ "transactionMode (buy or borrow), paidAmount, and whether it has been returned. "
				+ "Use this after identifying an orderId to find the specific bookCopyId needed for propose_ticket.";
	}

	@Override
	public Map<String, Object> getParameterSchema() {
		return Map.of(
				"type", "object",
				"properties", Map.of(
						"orderId", Map.of(
								"type", "integer",
								"description", "The ID of the order to inspect")),
				"required", List.of("orderId"));
	}

	@Override
	public Class<GetOrderBooksInput> getInputType() {
		return GetOrderBooksInput.class;
	}

	@Override
	public List<OrderBookItemDto> execute(GetOrderBooksInput input, List<AiFunctionCall> frontendRpcs) {
		return execute(input, null, frontendRpcs);
	}

	@Override
	public List<OrderBookItemDto> execute(GetOrderBooksInput input, Long userId, List<AiFunctionCall> frontendRpcs) {
		if (userId == null) {
			log.warn("get_order_books called without authenticated userId.");
			return List.of();
		}
		if (input == null || input.orderId() == null || input.orderId() <= 0) {
			log.warn("get_order_books called with invalid orderId: {}", input);
			return List.of();
		}

		try {
			return purchaseService.getOrderBooksForUser(userId, input.orderId());
		} catch (Exception e) {
			log.error("Failed to query order books for user {} order {}: {}", userId, input.orderId(), e.getMessage(), e);
			return List.of();
		}
	}
}

