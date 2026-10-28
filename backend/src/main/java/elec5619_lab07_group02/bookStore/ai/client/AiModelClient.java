package elec5619_lab07_group02.bookStore.ai.client;

import java.util.Optional;

import elec5619_lab07_group02.bookStore.ai.AiRequest;
import elec5619_lab07_group02.bookStore.ai.AiResponse;

/**
 * Implementor interface in the Bridge Pattern.
 *
 * <p>Decouples AI capability features (e.g. description generation, tag classification, future chatbot)
 * from vendor-specific LLM implementations (e.g. Gemini, OpenAI GPT, Anthropic Claude).
 */
public interface AiModelClient {

	/**
	 * Unique identifier for the provider (e.g. "Gemini", "OpenAI").
	 */
	String getProviderName();

	/**
	 * Whether this provider is configured (e.g. valid API key present) and available for inference calls.
	 */
	boolean isAvailable();

	/**
	 * Executes a generation request across the Bridge.
	 *
	 * @param request vendor-agnostic request parameters
	 * @return generated response, or {@link Optional#empty()} if unavailable or upon failure
	 */
	Optional<AiResponse> generate(AiRequest request);
}
