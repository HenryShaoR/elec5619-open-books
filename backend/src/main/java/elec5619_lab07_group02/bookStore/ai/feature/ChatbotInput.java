package elec5619_lab07_group02.bookStore.ai.feature;

import java.util.List;

import elec5619_lab07_group02.bookStore.ai.AiMessage;

/**
 * Domain input supplied to {@link ChatbotFeature}.
 *
 * @param messages conversation history between the user and assistant
 */
public record ChatbotInput(List<AiMessage> messages) {

	public ChatbotInput {
		messages = (messages == null) ? List.of() : List.copyOf(messages);
	}
}

