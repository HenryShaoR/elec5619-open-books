package elec5619_lab07_group02.bookStore.ai;

/**
 * A message in a multi-turn conversation or single-turn prompt sent to or received from an LLM.
 */
public record AiMessage(Role role, String content) {

	public enum Role {
		USER,
		MODEL
	}

	public static AiMessage user(String content) {
		return new AiMessage(Role.USER, content);
	}

	public static AiMessage model(String content) {
		return new AiMessage(Role.MODEL, content);
	}
}

