package elec5619_lab07_group02.bookStore.ai.client;

import org.springframework.stereotype.Component;

/**
 * Resolver for obtaining the appropriate {@link AiModelClient} based on configuration.
 *
 * <p>Enables dynamic selection between available implementors (e.g. Gemini, ChatGPT)
 * while defaulting to Gemini.
 */
@Component
public class AiModelClientResolver {

	private final GeminiModelClient geminiClient;
	private final ChatGptModelClient chatGptClient;
	private final OpenRouterModelClient openRouterClient;

	public AiModelClientResolver(
			GeminiModelClient geminiClient,
			ChatGptModelClient chatGptClient,
			OpenRouterModelClient openRouterClient) {
		this.geminiClient = geminiClient;
		this.chatGptClient = chatGptClient;
		this.openRouterClient = openRouterClient;
	}

	public AiModelClient resolve(String provider) {
		if (provider == null) {
			return geminiClient;
		}
		switch (provider.trim().toLowerCase()) {
			case "chatgpt":
				return chatGptClient;
			case "openrouter":
				return openRouterClient;
			case "gemini":
			default:
				return geminiClient;
		}
	}
}
