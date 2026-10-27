package elec5619_lab07_group02.bookStore.ai;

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
	void resolvesGeminiWhenRequested() {
		assertThat(resolver.resolve("gemini")).isSameAs(geminiClient);
		assertThat(resolver.resolve("Gemini")).isSameAs(geminiClient);
		assertThat(resolver.resolve("GEMINI")).isSameAs(geminiClient);
	}

	@Test
	void resolvesChatGptWhenRequested() {
		assertThat(resolver.resolve("chatgpt")).isSameAs(chatGptClient);
		assertThat(resolver.resolve("ChatGPT")).isSameAs(chatGptClient);
		assertThat(resolver.resolve("CHATGPT")).isSameAs(chatGptClient);
	}

	@Test
	void defaultsToGeminiWhenNullOrUnrecognized() {
		assertThat(resolver.resolve(null)).isSameAs(geminiClient);
		assertThat(resolver.resolve("")).isSameAs(geminiClient);
		assertThat(resolver.resolve("unknown")).isSameAs(geminiClient);
	}
}
