package elec5619_lab07_group02.bookStore.dto.request;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

/**
 * Incoming request body for {@code POST /api/chat}.
 *
 * @param messages conversation history submitted by the frontend
 */
public record ChatRequest(
		@NotEmpty(message = "Message history cannot be empty")
		@Valid
		List<ChatMessageDto> messages) {

	public ChatRequest {
		messages = (messages == null) ? List.of() : List.copyOf(messages);
	}
}

