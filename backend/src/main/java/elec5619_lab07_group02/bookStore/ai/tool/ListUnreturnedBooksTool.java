package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.dto.ListUnreturnedBooksInput;
import elec5619_lab07_group02.bookStore.ai.tool.dto.UnreturnedBookDto;
import elec5619_lab07_group02.bookStore.service.PurchaseService;

/**
 * Concrete tool allowing the AI to list the signed-in user's active unreturned borrowed books.
 *
 * <p>Enables the AI to resolve orderId and bookCopyId for RETURN ticket proposals without
 * asking the user to look up IDs.
 */
@Component
public class ListUnreturnedBooksTool extends AiTool<ListUnreturnedBooksInput, List<UnreturnedBookDto>> {

	private static final Logger log = LoggerFactory.getLogger(ListUnreturnedBooksTool.class);
	public static final String TOOL_NAME = "list_unreturned_books";

	private final PurchaseService purchaseService;

	@Autowired
	public ListUnreturnedBooksTool(PurchaseService purchaseService, ObjectMapper objectMapper) {
		super(objectMapper);
		this.purchaseService = purchaseService;
	}

	public ListUnreturnedBooksTool(PurchaseService purchaseService) {
		this(purchaseService, AiTool.createDefaultObjectMapper());
	}

	@Override
	public String getName() {
		return TOOL_NAME;
	}

	@Override
	public String getDescription() {
		return "Lists all currently borrowed books for the signed-in user that have not yet been returned. "
				+ "Returns the orderId, bookCopyId, title, isbn, paidAmount, weeklyRent, and borrowedAt. "
				+ "Use this tool when a user mentions wanting to return a book to automatically look up their "
				+ "orderId and bookCopyId before proposing a RETURN ticket.";
	}

	@Override
	public Map<String, Object> getParameterSchema() {
		return Map.of(
				"type", "object",
				"properties", Map.of());
	}

	@Override
	public Class<ListUnreturnedBooksInput> getInputType() {
		return ListUnreturnedBooksInput.class;
	}

	@Override
	public List<UnreturnedBookDto> execute(ListUnreturnedBooksInput input, List<AiFunctionCall> frontendRpcs) {
		return execute(input, null, frontendRpcs);
	}

	@Override
	public List<UnreturnedBookDto> execute(ListUnreturnedBooksInput input, Long userId, List<AiFunctionCall> frontendRpcs) {
		if (userId == null) {
			log.warn("list_unreturned_books called without authenticated userId.");
			return List.of();
		}

		try {
			return purchaseService.getUnreturnedBooks(userId);
		} catch (Exception e) {
			log.error("Failed to query unreturned books for user {}: {}", userId, e.getMessage(), e);
			return List.of();
		}
	}
}

