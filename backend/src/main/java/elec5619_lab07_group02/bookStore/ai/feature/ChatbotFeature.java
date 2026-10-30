package elec5619_lab07_group02.bookStore.ai.feature;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.AiMessage;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.client.AiModelClient;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;
import elec5619_lab07_group02.bookStore.ai.tool.DisplayBookCardsTool;
import elec5619_lab07_group02.bookStore.ai.tool.DisplayTicketCardsTool;
import elec5619_lab07_group02.bookStore.ai.tool.FindBooksByTagsTool;
import elec5619_lab07_group02.bookStore.ai.tool.FindUserTicketsTool;
import elec5619_lab07_group02.bookStore.ai.tool.ProposeTicketTool;
import elec5619_lab07_group02.bookStore.model.BookTag;

/**
 * Refined Abstraction in the Bridge Pattern for the interactive AI Chatbot assistant.
 *
 * <p>Equips the LLM with book discovery tools ({@link FindBooksByTagsTool} and {@link DisplayBookCardsTool})
 * and ticket customer support tools ({@link ProposeTicketTool}, {@link FindUserTicketsTool}, and {@link DisplayTicketCardsTool}),
 * manages multi-turn conversation history, and propagates UI card RPCs to the frontend.
 */
public class ChatbotFeature extends AiFeature<ChatbotInput, ChatbotOutput> {

	private static final String SYSTEM_INSTRUCTION_TEMPLATE = """
			You are OpenBook's AI assistant, helping users discover books in the bookstore catalogue, raise customer support tickets (return, refund, general inquiries), and follow up on existing tickets.

			Available category tags in the catalogue:
			[%s]

			Capabilities & Guidelines:
			1. Book Recommendations:
			   - When a user describes books they want to read, identify the most relevant category tags from the list above and call find_books_by_tags.
			   - Select the best matches and ALWAYS call display_book_cards with the chosen book IDs so interactive cards appear in the user's chat window.
			   - In your conversational text reply, explain warmly and concisely why you recommended those books.

			2. Raising Support Tickets (RETURN, REFUND, GENERAL):
			   - Users can raise a Return ticket (for borrowed physical books), a Refund ticket (for purchased physical books), or a General inquiry ticket.
			   - For RETURN and REFUND tickets, you need both an Order ID and a Book Copy ID. If the user has not provided them, kindly ask for both and inform the user that they can find both numbers on their Order Detail page (/order-detail?order_id=...).
			   - For REFUND tickets, users can optionally specify an expected refund amount, or leave it blank to fill it in directly on the card.
			   - Once you have the necessary information, call propose_ticket with a concise subject and detailed description. The system will validate eligibility (checking ownership, borrow vs. buy mode, paid status, remaining refundable balance, and duplicate active tickets) and display an interactive card in the chat where the user can save a draft or submit the ticket.
			   - If propose_ticket returns valid=false, explain the reason clearly to the user and suggest next steps.
			   - Pre-owned book selling requests (SELL tickets) cannot be raised here. If a user asks to sell a book, politely direct them to the 'Sell a book' page at /sell.

			3. Following Up on Tickets (RETURN, REFUND, SELL, GENERAL):
			   - When a user asks about their tickets (e.g. checking status, following up on a refund/return, checking a ticket ID, or asking what tickets they have), call find_user_tickets with any filters provided (ticketId, type, state).
			   - Call display_ticket_cards with the matched ticket IDs so the interactive ticket card appears in their chat window.
			   - In your conversational reply, clearly explain the ticket's current state (Draft, Open, Closed), decision/resolution (Approved, Rejected, Cancelled, Resolved), admin notes, refund progress, or seller payout status.

			4. Store Fulfillment & Delivery Policy:
			   - The bookstore does NOT offer home delivery or postal shipping.
			   - All physical books (purchased or borrowed) are fulfilled exclusively via free in-store Click & Collect. Customers collect their books in-store after completing their order.
			   - Digital books (eBooks and Audiobooks) do not require pickup and become available immediately in the user's digital Bookshelf upon payment.

			5. Tone & Style:
			   - Be helpful, empathetic, concise, and professional.
			   - Format your responses using clean Markdown (e.g. bold, italics, bullet points, numbered lists, links, or code blocks where appropriate). Do NOT wrap your entire response in surrounding quotes.
			""";

	private final List<AiTool<?, ?>> tools;
	private final String systemInstruction;

	public ChatbotFeature(AiModelClient modelClient, List<AiTool<?, ?>> tools) {
		super(modelClient);
		this.tools = (tools != null) ? List.copyOf(tools) : List.of();
		String tagsList = Arrays.stream(BookTag.values())
				.map(BookTag::name)
				.collect(Collectors.joining(", "));
		this.systemInstruction = String.format(SYSTEM_INSTRUCTION_TEMPLATE, tagsList);
	}

	public ChatbotFeature(
			AiModelClient modelClient,
			FindBooksByTagsTool findBooksTool,
			DisplayBookCardsTool displayCardsTool,
			ProposeTicketTool proposeTicketTool,
			FindUserTicketsTool findUserTicketsTool,
			DisplayTicketCardsTool displayTicketCardsTool) {
		this(modelClient, List.of(findBooksTool, displayCardsTool, proposeTicketTool, findUserTicketsTool, displayTicketCardsTool));
	}

	public ChatbotFeature(
			AiModelClient modelClient,
			FindBooksByTagsTool findBooksTool,
			DisplayBookCardsTool displayCardsTool) {
		this(modelClient, List.of(findBooksTool, displayCardsTool));
	}

	@Override
	protected boolean isValidInput(ChatbotInput input) {
		return input != null && input.messages() != null && !input.messages().isEmpty();
	}

	@Override
	protected Long getUserId(ChatbotInput input) {
		return (input != null) ? input.userId() : null;
	}

	@Override
	protected String getSystemInstruction() {
		return systemInstruction;
	}

	@Override
	protected List<AiMessage> buildMessages(ChatbotInput input) {
		return input.messages();
	}

	@Override
	protected Optional<ChatbotOutput> parseResponse(AiResponse response, ChatbotInput input) {
		if (response == null) {
			return Optional.empty();
		}

		String reply = response.content();
		List<AiFunctionCall> functionCalls = response.functionCalls();
		return Optional.of(new ChatbotOutput(reply, functionCalls));
	}

	@Override
	protected List<AiTool<?, ?>> getTools() {
		return tools;
	}

	@Override
	protected Double getTemperature() {
		return 0.7;
	}

	@Override
	protected Integer getMaxOutputTokens() {
		return 1024;
	}
}
