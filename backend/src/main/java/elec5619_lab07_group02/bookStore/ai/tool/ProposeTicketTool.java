package elec5619_lab07_group02.bookStore.ai.tool;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.dto.ProposeTicketInput;
import elec5619_lab07_group02.bookStore.ai.tool.dto.ProposeTicketResult;
import elec5619_lab07_group02.bookStore.ai.tool.dto.TicketProposalDto;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository;
import elec5619_lab07_group02.bookStore.ticket.Ticket;
import elec5619_lab07_group02.bookStore.ticket.TicketDataRepository;
import elec5619_lab07_group02.bookStore.ticket.TicketRepository;

/**
 * AI tool that validates ticket creation parameters (RETURN, REFUND, GENERAL) on the backend
 * and emits a readonly proposal card RPC to the user's chat window.
 */
@Component
public class ProposeTicketTool extends AiTool<ProposeTicketInput, ProposeTicketResult> {

	private static final Logger log = LoggerFactory.getLogger(ProposeTicketTool.class);
	public static final String TOOL_NAME = "propose_ticket";

	private final TicketRepository ticketRepository;
	private final TicketDataRepository dataRepository;
	private final BookReturnRepository returnRepository;

	@Autowired
	public ProposeTicketTool(
			TicketRepository ticketRepository,
			TicketDataRepository dataRepository,
			BookReturnRepository returnRepository,
			ObjectMapper objectMapper) {
		super(objectMapper);
		this.ticketRepository = ticketRepository;
		this.dataRepository = dataRepository;
		this.returnRepository = returnRepository;
	}

	public ProposeTicketTool(
			TicketRepository ticketRepository,
			TicketDataRepository dataRepository,
			BookReturnRepository returnRepository) {
		this(ticketRepository, dataRepository, returnRepository, AiTool.createDefaultObjectMapper());
	}

	@Override
	public String getName() {
		return TOOL_NAME;
	}

	@Override
	public String getDescription() {
		return "Validates and proposes a customer support ticket (RETURN, REFUND, or GENERAL) and renders an interactive "
				+ "proposal card in the user's chat window with Save Draft and Submit buttons. "
				+ "For RETURN tickets, orderId and bookCopyId can be obtained by calling list_unreturned_books. "
				+ "For REFUND tickets, orderId and bookCopyId can be obtained using list_user_orders / display_order_cards and get_order_books. "
				+ "For REFUND tickets, expectedAmount is optional (user can enter it on the card). "
				+ "Pre-owned book selling requests cannot be raised here; direct users to /sell.";
	}

	@Override
	public Map<String, Object> getParameterSchema() {
		return Map.of(
				"type", "object",
				"properties", Map.of(
						"type", Map.of(
								"type", "string",
								"enum", List.of("RETURN", "REFUND", "GENERAL"),
								"description", "The ticket type to raise (RETURN for borrowed books, REFUND for purchased books, GENERAL for general inquiries)"),
						"subject", Map.of(
								"type", "string",
								"description", "Concise subject line summarizing the request (max 200 chars)"),
						"description", Map.of(
								"type", "string",
								"description", "Detailed description of the user's inquiry or reason for return/refund (max 5000 chars)"),
						"orderId", Map.of(
								"type", "integer",
								"description", "The order ID containing the physical book copy (required for RETURN and REFUND)"),
						"bookCopyId", Map.of(
								"type", "integer",
								"description", "The specific physical book copy ID (required for RETURN and REFUND)"),
						"expectedAmount", Map.of(
								"type", "number",
								"description", "Optional expected refund amount in AUD (for REFUND tickets only)")),
				"required", List.of("type", "subject"));
	}

	@Override
	public Class<ProposeTicketInput> getInputType() {
		return ProposeTicketInput.class;
	}

	@Override
	public ProposeTicketResult execute(ProposeTicketInput input, List<AiFunctionCall> frontendRpcs) {
		return execute(input, null, frontendRpcs);
	}

	@Override
	public ProposeTicketResult execute(ProposeTicketInput input, Long userId, List<AiFunctionCall> frontendRpcs) {
		if (userId == null) {
			return ProposeTicketResult.invalid("User is not signed in. Please sign in to raise a ticket.");
		}
		if (input == null) {
			return ProposeTicketResult.invalid("Invalid tool input.");
		}

		String rawType = input.type() != null ? input.type().trim().toUpperCase() : "";
		if ("SELL".equals(rawType)) {
			return ProposeTicketResult.invalid("Pre-owned book sales cannot be initiated through the chatbot. "
					+ "Please direct the user to the 'Sell a book' page at /sell.");
		}

		Ticket.Type ticketType;
		try {
			ticketType = Ticket.Type.valueOf(rawType);
		} catch (Exception e) {
			return ProposeTicketResult.invalid("Invalid ticket type '" + input.type() + "'. Allowed types are RETURN, REFUND, and GENERAL.");
		}

		String subject = (input.subject() != null) ? input.subject().trim() : "";
		if (subject.isBlank()) {
			return ProposeTicketResult.invalid("A subject is required to propose a ticket.");
		}
		if (subject.length() > 200) {
			subject = subject.substring(0, 200);
		}

		String description = (input.description() != null) ? input.description().trim() : "";
		if (description.length() > 5000) {
			description = description.substring(0, 5000);
		}

		if (ticketType == Ticket.Type.GENERAL) {
			TicketProposalDto proposal = new TicketProposalDto(
					ticketType.name(),
					subject,
					description,
					null,
					null,
					null,
					null,
					null,
					null,
					null);
			if (frontendRpcs != null) {
				frontendRpcs.add(new AiFunctionCall(TOOL_NAME, proposal));
			}
			return ProposeTicketResult.ok(proposal);
		}

		// RETURN or REFUND
		Long orderId = input.orderId();
		Long bookCopyId = input.bookCopyId();
		if (orderId == null || orderId <= 0 || bookCopyId == null || bookCopyId <= 0) {
			return ProposeTicketResult.invalid("Both Order ID and Copy ID are required to raise a " + ticketType
					+ " ticket. For returns, list_unreturned_books can resolve the IDs. For refunds, list_user_orders and get_order_books can resolve the IDs.");
		}

		TicketDataRepository.Item item;
		try {
			item = dataRepository.item(orderId, bookCopyId, false);
		} catch (Exception e) {
			return ProposeTicketResult.invalid("Could not find order #" + orderId + " with copy #" + bookCopyId
					+ " in your purchase history. Please verify the IDs via list_unreturned_books (for returns) or get_order_books (for refunds).");
		}

		if (item.ownerId() != userId) {
			return ProposeTicketResult.invalid("Order #" + orderId + " does not belong to your account.");
		}

		if ("EBOOK".equalsIgnoreCase(item.format()) || "AUDIOBOOK".equalsIgnoreCase(item.format())) {
			return ProposeTicketResult.invalid("Digital books (eBooks and audiobooks) cannot be returned or refunded.");
		}

		if (!Set.of("PAID", "COMPLETED").contains(item.orderStatus())) {
			return ProposeTicketResult.invalid("Only paid orders are eligible for return or refund tickets. Order #"
					+ orderId + " has status " + item.orderStatus() + ".");
		}

		if (ticketRepository.existsByTypeAndOrderIdAndBookCopyIdAndStateNot(ticketType, orderId, bookCopyId, Ticket.State.CLOSED)) {
			return ProposeTicketResult.invalid("Order #" + orderId + " copy #" + bookCopyId
					+ " already has a Draft or Open " + ticketType
					+ " ticket. You can view or edit it in My Tickets, or ask me to check its status.");
		}

		if (ticketType == Ticket.Type.RETURN) {
			if (!"borrow".equals(item.mode())) {
				return ProposeTicketResult.invalid("This copy was purchased, not borrowed. For purchased books, please request a Refund instead of a Return.");
			}
			if (item.returnedAt() != null || returnRepository.find(orderId, bookCopyId).isPresent()) {
				return ProposeTicketResult.invalid("This borrowed copy has already been returned.");
			}

			TicketProposalDto proposal = new TicketProposalDto(
					ticketType.name(),
					subject,
					description,
					orderId,
					bookCopyId,
					item.title(),
					item.isbn(),
					item.paid(),
					null,
					null);
			if (frontendRpcs != null) {
				frontendRpcs.add(new AiFunctionCall(TOOL_NAME, proposal));
			}
			return ProposeTicketResult.ok(proposal);
		}

		// REFUND
		if (!"buy".equals(item.mode())) {
			return ProposeTicketResult.invalid("This copy was borrowed, not purchased. For borrowed books, please request a Return instead of a Refund.");
		}

		BigDecimal refunded = dataRepository.itemRefunds(orderId, bookCopyId);
		BigDecimal refundable = item.paid().subtract(refunded).max(BigDecimal.ZERO);
		if (refundable.signum() <= 0) {
			return ProposeTicketResult.invalid("This book copy has no remaining refundable balance (already refunded $"
					+ refunded + " of $" + item.paid() + ").");
		}

		BigDecimal expected = null;
		if (input.expectedAmount() != null) {
			expected = input.expectedAmount().setScale(2, RoundingMode.HALF_UP);
			if (expected.signum() < 0) {
				return ProposeTicketResult.invalid("Expected refund amount cannot be negative.");
			}
			if (expected.compareTo(refundable) > 0) {
				return ProposeTicketResult.invalid("The requested refund amount ($" + expected
						+ ") exceeds the remaining refundable balance of $" + refundable + " for this book.");
			}
		}

		TicketProposalDto proposal = new TicketProposalDto(
				ticketType.name(),
				subject,
				description,
				orderId,
				bookCopyId,
				item.title(),
				item.isbn(),
				item.paid(),
				refundable,
				expected);

		if (frontendRpcs != null) {
			frontendRpcs.add(new AiFunctionCall(TOOL_NAME, proposal));
		}
		return ProposeTicketResult.ok(proposal);
	}
}

