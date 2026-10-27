package elec5619_lab07_group02.bookStore.dto.response;

import java.util.List;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;

/**
 * Response returned by {@code POST /api/chat}.
 *
 * @param reply         conversational response text from the AI assistant
 * @param functionCalls ordered list of frontend RPC operations (e.g. display_book_cards) to render in UI
 */
public record ChatResponse(
		String reply,
		List<AiFunctionCall> functionCalls) {

	public ChatResponse {
		reply = (reply == null) ? "" : reply.trim();
		functionCalls = (functionCalls == null) ? List.of() : List.copyOf(functionCalls);
	}
}

