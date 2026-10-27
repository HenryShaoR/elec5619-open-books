package elec5619_lab07_group02.bookStore.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AiModelClientResolverTest {

	private GeminiModelClient geminiClient;
	private ChatGptModelClient chatGptClient;
	private AiModelClientResolver resolver;

	@BeforeEach
	void setUp() {
		geminiClient = mock(GeminiModelClient.class);
		chatGptClient = mock(ChatGptModelClient.class);
		resolver = new AiModelClientResolver(geminiClient, chatGptClient);
	}

	@Test
	void defaultsToGeminiWhenNull() {
		assertThat(resolver.resolve(null)).isSameAs(geminiClient);
	}

	@Test
	void resolvesGeminiCaseInsensitively() {
		assertThat(resolver.resolve("gemini")).isSameAs(geminiClient);
		assertThat(resolver.resolve("GEMINI")).isSameAs(geminiClient);
		assertThat(resolver.resolve(" Gemini ")).isSameAs(geminiClient);
	}

	@Test
	void resolvesChatGptCaseInsensitively() {
		assertThat(resolver.resolve("chatgpt")).isSameAs(chatGptClient);
		assertThat(resolver.resolve("CHATGPT")).isSameAs(chatGptClient);
		assertThat(resolver.resolve(" ChatGPT ")).isSameAs(chatGptClient);
	}

	@Test
	void defaultsToGeminiOnUnknownProvider() {
		assertThat(resolver.resolve("unknown")).isSameAs(geminiClient);
		assertThat(resolver.resolve("claude")).isSameAs(geminiClient);
	}
}
