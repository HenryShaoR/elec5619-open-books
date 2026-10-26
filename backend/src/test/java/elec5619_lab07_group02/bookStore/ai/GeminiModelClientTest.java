package elec5619_lab07_group02.bookStore.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.google.genai.Client;
import com.google.genai.Models;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;

class GeminiModelClientTest {

	@Test
	void providerNameIsGemini() {
		GeminiModelClient client = new GeminiModelClient("", "gemini-2.5-flash");
		assertThat(client.getProviderName()).isEqualTo("Gemini");
	}

	@Test
	void unconfiguredWhenApiKeyIsBlank() {
		GeminiModelClient client = new GeminiModelClient("   ", "gemini-2.5-flash");
		assertThat(client.isAvailable()).isFalse();

		AiRequest request = AiRequest.singleTurn("System", "User prompt");
		Optional<AiResponse> response = client.generate(request);
		assertThat(response).isEmpty();
	}

	@Test
	void unconfiguredWhenApiKeyIsNull() {
		GeminiModelClient client = new GeminiModelClient((String) null, null);
		assertThat(client.isAvailable()).isFalse();
		assertThat(client.generate(AiRequest.singleTurn(null, "Hello"))).isEmpty();
	}

	@Test
	void returnsEmptyOnEmptyMessages() {
		Client mockClient = mock(Client.class);
		GeminiModelClient client = new GeminiModelClient(mockClient, "gemini-2.5-flash");
		assertThat(client.isAvailable()).isTrue();

		AiRequest emptyRequest = new AiRequest("System", List.of(), 0.5, 100, "text/plain");
		assertThat(client.generate(emptyRequest)).isEmpty();
		assertThat(client.generate(null)).isEmpty();
	}

	@Test
	@SuppressWarnings("unchecked")
	void generatesResponseSuccessfully() throws Exception {
		Client mockClient = mock(Client.class);
		Models mockModels = mock(Models.class);
		// In Client, 'models' is a public final field
		org.springframework.test.util.ReflectionTestUtils.setField(mockClient, "models", mockModels);

		GenerateContentResponse mockResponse = mock(GenerateContentResponse.class);
		when(mockResponse.text()).thenReturn("This is an AI-generated book description.");

		when(mockModels.generateContent(eq("gemini-2.5-flash"), any(List.class), any(GenerateContentConfig.class)))
				.thenReturn(mockResponse);

		GeminiModelClient client = new GeminiModelClient(mockClient, "gemini-2.5-flash");
		assertThat(client.isAvailable()).isTrue();

		AiRequest request = AiRequest.singleTurn("You are a helpful book editor.", "Summarize Dune.");
		Optional<AiResponse> response = client.generate(request);

		assertThat(response).isPresent();
		assertThat(response.get().content()).isEqualTo("This is an AI-generated book description.");
		assertThat(response.get().modelName()).isEqualTo("gemini-2.5-flash");
	}

	@Test
	@SuppressWarnings("unchecked")
	void configuresGoogleSearchToolWhenWebSearchEnabled() throws Exception {
		Client mockClient = mock(Client.class);
		Models mockModels = mock(Models.class);
		org.springframework.test.util.ReflectionTestUtils.setField(mockClient, "models", mockModels);

		GenerateContentResponse mockResponse = mock(GenerateContentResponse.class);
		when(mockResponse.text()).thenReturn("Found grounded answer.");

		org.mockito.ArgumentCaptor<GenerateContentConfig> configCaptor =
				org.mockito.ArgumentCaptor.forClass(GenerateContentConfig.class);

		when(mockModels.generateContent(eq("gemini-2.5-flash"), any(List.class), configCaptor.capture()))
				.thenReturn(mockResponse);

		GeminiModelClient client = new GeminiModelClient(mockClient, "gemini-2.5-flash");
		AiRequest request = AiRequest.singleTurn("System", "Prompt", true);
		Optional<AiResponse> response = client.generate(request);

		assertThat(response).isPresent();
		GenerateContentConfig captured = configCaptor.getValue();
		assertThat(captured.tools()).isPresent();
		assertThat(captured.tools().get()).hasSize(1);
		assertThat(captured.tools().get().get(0).googleSearch()).isPresent();
	}

	@Test
	@SuppressWarnings("unchecked")
	void handlesExceptionGracefullyReturningEmpty() throws Exception {
		Client mockClient = mock(Client.class);
		Models mockModels = mock(Models.class);
		org.springframework.test.util.ReflectionTestUtils.setField(mockClient, "models", mockModels);

		when(mockModels.generateContent(any(String.class), any(List.class), any(GenerateContentConfig.class)))
				.thenThrow(new RuntimeException("API quota exceeded or network failure"));

		GeminiModelClient client = new GeminiModelClient(mockClient, "gemini-2.5-flash");
		AiRequest request = AiRequest.singleTurn("System", "Prompt");

		Optional<AiResponse> response = client.generate(request);
		assertThat(response).isEmpty();
	}
}

