package elec5619_lab07_group02.bookStore.ai;

import java.util.List;

import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

/**
 * Model-agnostic request parameters passed across the Bridge to {@link AiModelClient}.
 *
 * <p>Supports single-turn prompts as well as multi-turn conversation history and custom {@link AiTool}s.
 *
 * @param systemInstruction optional system prompt guiding model behavior and tone
 * @param messages          ordered list of conversation messages (user / model turns)
 * @param temperature       sampling temperature (0.0 = deterministic, 1.0 = creative)
 * @param maxOutputTokens   maximum tokens to generate
 * @param responseMimeType  expected output MIME type (e.g. "text/plain" or "application/json")
 * @param webSearchEnabled  whether to enable web search grounding (e.g. Google Search tool)
 * @param tools             list of custom domain tools exposed to the model for function calling
 */
public record AiRequest(
		String systemInstruction,
		List<AiMessage> messages,
		Double temperature,
		Integer maxOutputTokens,
		String responseMimeType,
		boolean webSearchEnabled,
		List<AiTool<?, ?>> tools,
		Long userId) {

	public AiRequest(
			String systemInstruction,
			List<AiMessage> messages,
			Double temperature,
			Integer maxOutputTokens,
			String responseMimeType,
			boolean webSearchEnabled,
			List<AiTool<?, ?>> tools) {
		this(systemInstruction, messages, temperature, maxOutputTokens, responseMimeType, webSearchEnabled, tools, null);
	}

	public AiRequest(
			String systemInstruction,
			List<AiMessage> messages,
			Double temperature,
			Integer maxOutputTokens,
			String responseMimeType) {
		this(systemInstruction, messages, temperature, maxOutputTokens, responseMimeType, false, List.of(), null);
	}

	public AiRequest(
			String systemInstruction,
			List<AiMessage> messages,
			Double temperature,
			Integer maxOutputTokens,
			String responseMimeType,
			boolean webSearchEnabled) {
		this(systemInstruction, messages, temperature, maxOutputTokens, responseMimeType, webSearchEnabled, List.of(), null);
	}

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
		tools = (tools == null) ? List.of() : List.copyOf(tools);
	}

	/**
	 * Convenience factory for a standard single-turn text prompt with an optional system instruction.
	 */
	public static AiRequest singleTurn(String systemInstruction, String userPrompt) {
		return singleTurn(systemInstruction, userPrompt, false);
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
				webSearchEnabled,
				List.of());
	}

	/**
	 * Convenience factory for a single-turn prompt requesting structured JSON output.
	 */
	public static AiRequest singleTurnJson(String systemInstruction, String userPrompt) {
		return singleTurnJson(systemInstruction, userPrompt, false);
	}

	/**
	 * Convenience factory for a single-turn prompt requesting structured JSON output with optional search grounding.
	 */
	public static AiRequest singleTurnJson(String systemInstruction, String userPrompt, boolean webSearchEnabled) {
		return new AiRequest(
				systemInstruction,
				List.of(AiMessage.user(userPrompt)),
				0.2,
				512,
				"application/json",
				webSearchEnabled,
				List.of());
	}
}
