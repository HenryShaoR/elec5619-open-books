package elec5619_lab07_group02.bookStore.ai.feature;

import java.util.List;

import elec5619_lab07_group02.bookStore.ai.AiMessage;

/**
 * Domain input supplied to {@link ChatbotFeature}.
 *
 * @param userId   authenticated user ID (or {@code null} if unauthenticated)
 * @param messages conversation history between the user and assistant
 */
public record ChatbotInput(Long userId, List<AiMessage> messages) {

	public ChatbotInput(List<AiMessage> messages) {
		this(null, messages);
	}

	public ChatbotInput {
		messages = (messages == null) ? List.of() : List.copyOf(messages);
	}
}

