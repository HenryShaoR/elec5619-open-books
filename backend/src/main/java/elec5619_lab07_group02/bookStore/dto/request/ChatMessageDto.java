package elec5619_lab07_group02.bookStore.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * Single turn message in a chat conversation.
 *
 * @param role    "user" or "assistant"/"model"
 * @param content text body of the message
 */
public record ChatMessageDto(
		@NotBlank(message = "Message role cannot be blank")
		String role,

		@NotBlank(message = "Message content cannot be blank")
		String content) {
}

