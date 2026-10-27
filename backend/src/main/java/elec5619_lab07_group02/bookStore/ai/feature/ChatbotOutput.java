package elec5619_lab07_group02.bookStore.ai.feature;

import java.util.List;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;

/**
 * Domain output produced by {@link ChatbotFeature}.
 *
 * @param reply         natural language response for the user
 * @param functionCalls ordered list of frontend RPC calls (e.g. display_book_cards) emitted during generation
 */
public record ChatbotOutput(String reply, List<AiFunctionCall> functionCalls) {

	public ChatbotOutput {
		reply = (reply == null) ? "" : reply.trim();
		functionCalls = (functionCalls == null) ? List.of() : List.copyOf(functionCalls);
	}
}

