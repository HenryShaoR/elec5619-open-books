package elec5619_lab07_group02.bookStore.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.google.common.collect.ImmutableList;
import com.google.genai.Client;
import com.google.genai.Models;
import com.google.genai.types.FunctionCall;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.AiMessage;
import elec5619_lab07_group02.bookStore.ai.AiRequest;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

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
		assertThat(response.get().functionCalls()).isEmpty();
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
	void executesToolCallsAndCollectsFrontendRpcs() throws Exception {
		Client mockClient = mock(Client.class);
		Models mockModels = mock(Models.class);
		org.springframework.test.util.ReflectionTestUtils.setField(mockClient, "models", mockModels);

		AiTool<Map<String, Object>, Void> displayTool = new AiTool<>() {
			@Override
			public String getName() {
				return "display_book_cards";
			}

			@Override
			public String getDescription() {
				return "Displays book cards";
			}

			@Override
			public Map<String, Object> getParameterSchema() {
				return Map.of("type", "object", "properties", Map.of());
			}

			@Override
			@SuppressWarnings("rawtypes")
			public Class<Map<String, Object>> getInputType() {
				return (Class) Map.class;
			}

			@Override
			public Void execute(Map<String, Object> input, List<AiFunctionCall> frontendRpcs) {
				frontendRpcs.add(new AiFunctionCall("display_book_cards", List.of("Dune")));
				return null;
			}
		};

		GenerateContentResponse turn1Response = mock(GenerateContentResponse.class);
		FunctionCall call = FunctionCall.builder()
				.id("call_1")
				.name("display_book_cards")
				.args(Map.of("bookIds", List.of(10)))
				.build();
		when(turn1Response.functionCalls()).thenReturn(ImmutableList.of(call));
		when(turn1Response.candidates()).thenReturn(Optional.empty());

		GenerateContentResponse turn2Response = mock(GenerateContentResponse.class);
		when(turn2Response.functionCalls()).thenReturn(ImmutableList.of());
		when(turn2Response.text()).thenReturn("I found Dune for you!");

		when(mockModels.generateContent(eq("gemini-2.5-flash"), any(List.class), any(GenerateContentConfig.class)))
				.thenReturn(turn1Response, turn2Response);

		GeminiModelClient client = new GeminiModelClient(mockClient, "gemini-2.5-flash");
		AiRequest request = new AiRequest(
				"System",
				List.of(AiMessage.user("Find sci-fi books")),
				0.4,
				512,
				"text/plain",
				false,
				List.of(displayTool));

		Optional<AiResponse> response = client.generate(request);

		assertThat(response).isPresent();
		assertThat(response.get().content()).isEqualTo("I found Dune for you!");
		assertThat(response.get().functionCalls()).hasSize(1);
		assertThat(response.get().functionCalls().get(0).name()).isEqualTo("display_book_cards");
		assertThat(response.get().functionCalls().get(0).parameters()).isEqualTo(List.of("Dune"));
		verify(mockModels, times(2)).generateContent(eq("gemini-2.5-flash"), any(List.class), any(GenerateContentConfig.class));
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
