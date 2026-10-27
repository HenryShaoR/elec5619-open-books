package elec5619_lab07_group02.bookStore.ai.feature;

import java.util.List;
import java.util.Optional;

import elec5619_lab07_group02.bookStore.ai.AiMessage;
import elec5619_lab07_group02.bookStore.ai.AiRequest;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.client.AiModelClient;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

/**
 * Abstraction base class in the Bridge Pattern.
 *
 * <p>Represents a high-level AI capability (e.g. book description generation, tag classification,
 * or future chat assistance). It delegates model execution to an {@link AiModelClient} (Implementor)
 * while encapsulating input validation, prompt crafting, and response parsing.
 *
 * @param <I> input domain type for this feature
 * @param <O> output domain type produced by this feature
 */
public abstract class AiFeature<I, O> {

	protected final AiModelClient modelClient;

	protected AiFeature(AiModelClient modelClient) {
		this.modelClient = modelClient;
	}

	/**
	 * Template method that validates the input, constructs an {@link AiRequest},
	 * invokes the bridged {@link AiModelClient}, and parses the response.
	 *
	 * @param input feature-specific input
	 * @return parsed result, or {@link Optional#empty()} if input was invalid, client unavailable, or parsing failed
	 */
	public final Optional<O> execute(I input) {
		if (input == null || !isValidInput(input) || modelClient == null || !modelClient.isAvailable()) {
			return Optional.empty();
		}

		AiRequest request = buildRequest(input);
		return modelClient.generate(request)
				.flatMap(response -> parseResponse(response, input));
	}

	/**
	 * Builds the request to send across the Bridge. Subclasses can customize defaults if needed.
	 */
	protected AiRequest buildRequest(I input) {
		return new AiRequest(
				getSystemInstruction(),
				buildMessages(input),
				getTemperature(),
				getMaxOutputTokens(),
				getResponseMimeType(),
				isWebSearchEnabled(),
				getTools(),
				getUserId(input));
	}

	/**
	 * Optional hook for features that operate on behalf of an authenticated user.
	 */
	protected Long getUserId(I input) {
		return null;
	}

	/**
	 * Validates whether the given input contains sufficient information to execute this feature.
	 */
	protected abstract boolean isValidInput(I input);

	/**
	 * Returns the system instruction defining the persona/role and constraints for this feature.
	 */
	protected abstract String getSystemInstruction();

	/**
	 * Builds the message sequence for this feature.
	 * Single-turn tasks return a single user message; multi-turn tasks (such as a chatbot) return conversation history.
	 */
	protected abstract List<AiMessage> buildMessages(I input);

	/**
	 * Parses and validates the raw LLM response into the desired domain output type {@code O}.
	 */
	protected abstract Optional<O> parseResponse(AiResponse response, I input);

	/**
	 * Sampling temperature (defaults to 0.4). Subclasses may override.
	 */
	protected Double getTemperature() {
		return 0.4;
	}

	/**
	 * Max output tokens (defaults to 512). Subclasses may override.
	 */
	protected Integer getMaxOutputTokens() {
		return 512;
	}

	/**
	 * Expected response MIME type (e.g. "text/plain" or "application/json"). Defaults to "text/plain".
	 */
	protected String getResponseMimeType() {
		return "text/plain";
	}

	/**
	 * Whether web search grounding (e.g. Google Search) is enabled for this feature. Defaults to false.
	 */
	protected boolean isWebSearchEnabled() {
		return false;
	}

	/**
	 * Returns the list of custom {@link AiTool}s available to the model for this feature. Defaults to empty.
	 */
	protected List<AiTool<?, ?>> getTools() {
		return List.of();
	}
}
