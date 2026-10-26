package elec5619_lab07_group02.bookStore.ai;

import java.util.List;

/**
 * Model-agnostic request parameters passed across the Bridge to {@link AiModelClient}.
 *
 * <p>Supports single-turn prompts as well as multi-turn conversation history for future chatbot extensions.
 *
 * @param systemInstruction optional system prompt guiding model behavior and tone
 * @param messages           ordered list of conversation messages (user / model turns)
 * @param temperature        sampling temperature (0.0 = deterministic, 1.0 = creative)
 * @param maxOutputTokens    maximum tokens to generate
 * @param responseMimeType   expected output MIME type (e.g. "text/plain" or "application/json")
 * @param webSearchEnabled   whether to enable web search grounding (e.g. Google Search tool)
 */
public record AiRequest(
		String systemInstruction,
		List<AiMessage> messages,
		Double temperature,
		Integer maxOutputTokens,
		String responseMimeType,
		boolean webSearchEnabled) {

	public AiRequest {
		messages = (messages == null) ? List.of() : List.copyOf(messages);
		if (temperature == null) {
			temperature = 0.4;
		}
		if (maxOutputTokens == null) {
			maxOutputTokens = 512;
		}
		if (responseMimeType == null || responseMimeType.isBlank()) {
			responseMimeType = "text/plain";
		}
	}

	/**
	 * Convenience factory for a single-turn text prompt with optional web search grounding.
	 */
	public static AiRequest singleTurn(String systemInstruction, String userPrompt, boolean webSearchEnabled) {
		return new AiRequest(
				systemInstruction,
				List.of(AiMessage.user(userPrompt)),
				0.4,
				512,
				"text/plain",
				webSearchEnabled);
	}

	/**
	 * Convenience factory for a single-turn prompt requesting structured JSON output.
	 */
	public static AiRequest singleTurnJson(String systemInstruction, String userPrompt, boolean webSearchEnabled) {
		return new AiRequest(
				systemInstruction,
				List.of(AiMessage.user(userPrompt)),
				0.2,
				512,
				"application/json",
				webSearchEnabled);
	}
}

