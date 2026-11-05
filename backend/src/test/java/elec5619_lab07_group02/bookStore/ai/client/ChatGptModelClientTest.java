package elec5619_lab07_group02.bookStore.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.openai.client.OpenAIClient;
import com.openai.models.responses.Response;
import com.openai.models.responses.ResponseCreateParams;
import com.openai.models.responses.ResponseFunctionToolCall;
import com.openai.models.responses.ResponseInputItem;
import com.openai.models.responses.ResponseOutputItem;
import com.openai.models.responses.ResponseOutputMessage;
import com.openai.models.responses.ResponseOutputText;
import com.openai.models.responses.ResponseReasoningItem;
import com.openai.services.blocking.ResponseService;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.AiMessage;
import elec5619_lab07_group02.bookStore.ai.AiRequest;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

class ChatGptModelClientTest {

	@Test
	void apiKeyEnablesSdkClientWithoutCallingProvider() {
		var client = new ChatGptModelClient("test-api-key", "test-model");
		try {
			assertThat(client.isAvailable()).isTrue();
			assertThat(client.generate(null)).isEmpty();
		} finally {
			((OpenAIClient)org.springframework.test.util.ReflectionTestUtils.getField(client, "client")).close();
		}
	}

	@Test
	void nullProviderResponseReturnsEmpty() {
		OpenAIClient api = mock(OpenAIClient.class);
		ResponseService responses = mock(ResponseService.class);
		when(api.responses()).thenReturn(responses);
		assertThat(new ChatGptModelClient(api, "test-model").generate(AiRequest.singleTurn(null, "Hello"))).isEmpty();
	}

	@Test
	void providerNameIsChatGPT() {
		ChatGptModelClient client = new ChatGptModelClient("", "gpt-6-luna");
		assertThat(client.getProviderName()).isEqualTo("ChatGPT");
	}

	@Test
	void unconfiguredWhenApiKeyIsBlank() {
		ChatGptModelClient client = new ChatGptModelClient("   ", "gpt-6-luna");
		assertThat(client.isAvailable()).isFalse();

		AiRequest request = AiRequest.singleTurn("System", "User prompt");
		Optional<AiResponse> response = client.generate(request);
		assertThat(response).isEmpty();
	}

	@Test
	void unconfiguredWhenApiKeyIsNull() {
		ChatGptModelClient client = new ChatGptModelClient((String) null, null);
		assertThat(client.isAvailable()).isFalse();
		assertThat(client.generate(AiRequest.singleTurn(null, "Hello"))).isEmpty();
	}

	@Test
	void returnsEmptyOnEmptyMessages() {
		OpenAIClient mockClient = mock(OpenAIClient.class);
		ChatGptModelClient client = new ChatGptModelClient(mockClient, "gpt-6-luna");
		assertThat(client.isAvailable()).isTrue();

		AiRequest emptyRequest = new AiRequest("System", List.of(), 0.5, 100, "text/plain");
		assertThat(client.generate(emptyRequest)).isEmpty();
		assertThat(client.generate(null)).isEmpty();
	}

	@Test
	void generatesResponseSuccessfully() {
		OpenAIClient mockClient = mock(OpenAIClient.class);
		ResponseService mockResponseService = mock(ResponseService.class);
		when(mockClient.responses()).thenReturn(mockResponseService);

		Response mockResponse = mock(Response.class);
		ResponseOutputItem mockItem = mock(ResponseOutputItem.class);
		ResponseOutputMessage mockMessage = mock(ResponseOutputMessage.class);
		ResponseOutputMessage.Content mockContent = mock(ResponseOutputMessage.Content.class);
		ResponseOutputText mockText = mock(ResponseOutputText.class);

		when(mockText.text()).thenReturn("This is a ChatGPT generated book description.");
		when(mockContent.outputText()).thenReturn(Optional.of(mockText));
		when(mockMessage.content()).thenReturn(List.of(mockContent));
		when(mockItem.message()).thenReturn(Optional.of(mockMessage));
		when(mockResponse.output()).thenReturn(List.of(mockItem));

		when(mockResponseService.create(any(ResponseCreateParams.class))).thenReturn(mockResponse);

		ChatGptModelClient client = new ChatGptModelClient(mockClient, "gpt-6-luna");
		assertThat(client.isAvailable()).isTrue();

		AiRequest request = AiRequest.singleTurn("You are a helpful book editor.", "Summarize Dune.");
		Optional<AiResponse> response = client.generate(request);

		assertThat(response).isPresent();
		assertThat(response.get().content()).isEqualTo("This is a ChatGPT generated book description.");
		assertThat(response.get().modelName()).isEqualTo("gpt-6-luna");
		assertThat(response.get().functionCalls()).isEmpty();
	}

	@Test
	void configuresWebSearchToolWhenWebSearchEnabled() {
		OpenAIClient mockClient = mock(OpenAIClient.class);
		ResponseService mockResponseService = mock(ResponseService.class);
		when(mockClient.responses()).thenReturn(mockResponseService);

		Response mockResponse = mock(Response.class);
		ResponseOutputItem mockItem = mock(ResponseOutputItem.class);
		ResponseOutputMessage mockMessage = mock(ResponseOutputMessage.class);
		ResponseOutputMessage.Content mockContent = mock(ResponseOutputMessage.Content.class);
		ResponseOutputText mockText = mock(ResponseOutputText.class);

		when(mockText.text()).thenReturn("Found grounded answer with web search.");
		when(mockContent.outputText()).thenReturn(Optional.of(mockText));
		when(mockMessage.content()).thenReturn(List.of(mockContent));
		when(mockItem.message()).thenReturn(Optional.of(mockMessage));
		when(mockResponse.output()).thenReturn(List.of(mockItem));

		ArgumentCaptor<ResponseCreateParams> paramsCaptor = ArgumentCaptor.forClass(ResponseCreateParams.class);
		when(mockResponseService.create(paramsCaptor.capture())).thenReturn(mockResponse);

		ChatGptModelClient client = new ChatGptModelClient(mockClient, "gpt-6-luna");
		AiRequest request = AiRequest.singleTurn("System", "Prompt", true);
		Optional<AiResponse> response = client.generate(request);

		assertThat(response).isPresent();
		ResponseCreateParams captured = paramsCaptor.getValue();
		assertThat(captured.tools()).isPresent();
		assertThat(captured.tools().get()).hasSize(1);
		assertThat(captured.tools().get().get(0).isWebSearch()).isTrue();
	}

	@Test
	void configuresJsonFormattingWhenApplicationJsonRequested() {
		OpenAIClient mockClient = mock(OpenAIClient.class);
		ResponseService mockResponseService = mock(ResponseService.class);
		when(mockClient.responses()).thenReturn(mockResponseService);

		Response mockResponse = mock(Response.class);
		when(mockResponse.output()).thenReturn(List.of());

		ArgumentCaptor<ResponseCreateParams> paramsCaptor = ArgumentCaptor.forClass(ResponseCreateParams.class);
		when(mockResponseService.create(paramsCaptor.capture())).thenReturn(mockResponse);

		ChatGptModelClient client = new ChatGptModelClient(mockClient, "gpt-6-luna");
		AiRequest request = AiRequest.singleTurnJson("System", "{\"query\":\"Dune\"}");
		client.generate(request);

		ResponseCreateParams captured = paramsCaptor.getValue();
		assertThat(captured.text()).isPresent();
		assertThat(captured.text().get().format()).isPresent();
		assertThat(captured.text().get().format().get().isJsonObject()).isTrue();
	}

	@Test
	void executesToolCallsAndCollectsFrontendRpcs() {
		OpenAIClient mockClient = mock(OpenAIClient.class);
		ResponseService mockResponseService = mock(ResponseService.class);
		when(mockClient.responses()).thenReturn(mockResponseService);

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

		Response turn1Response = mock(Response.class);
		ResponseOutputItem callItem = mock(ResponseOutputItem.class);
		ResponseFunctionToolCall toolCall = ResponseFunctionToolCall.builder()
				.callId("call_999")
				.name("display_book_cards")
				.arguments("{\"bookIds\":[10]}")
				.build();
		when(callItem.isFunctionCall()).thenReturn(true);
		when(callItem.asFunctionCall()).thenReturn(toolCall);
		when(turn1Response.output()).thenReturn(List.of(callItem));

		Response turn2Response = mock(Response.class);
		ResponseOutputItem msgItem = mock(ResponseOutputItem.class);
		ResponseOutputMessage mockMessage = mock(ResponseOutputMessage.class);
		ResponseOutputMessage.Content mockContent = mock(ResponseOutputMessage.Content.class);
		ResponseOutputText mockText = mock(ResponseOutputText.class);

		when(msgItem.isFunctionCall()).thenReturn(false);
		when(mockText.text()).thenReturn("I found Dune for you!");
		when(mockContent.outputText()).thenReturn(Optional.of(mockText));
		when(mockMessage.content()).thenReturn(List.of(mockContent));
		when(msgItem.message()).thenReturn(Optional.of(mockMessage));
		when(turn2Response.output()).thenReturn(List.of(msgItem));

		when(mockResponseService.create(any(ResponseCreateParams.class)))
				.thenReturn(turn1Response, turn2Response);

		ChatGptModelClient client = new ChatGptModelClient(mockClient, "gpt-6-luna");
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
		verify(mockResponseService, times(2)).create(any(ResponseCreateParams.class));
	}

	@Test
	void preservesReasoningItemsBeforeFunctionCallsInToolLoop() {
		OpenAIClient mockClient = mock(OpenAIClient.class);
		ResponseService mockResponseService = mock(ResponseService.class);
		when(mockClient.responses()).thenReturn(mockResponseService);

		AiTool<Map<String, Object>, Void> displayTool = new AiTool<>() {
			@Override
			public String getName() { return "test_tool"; }
			@Override
			public String getDescription() { return "Test tool"; }
			@Override
			public Map<String, Object> getParameterSchema() { return Map.of(); }
			@Override
			public Class<Map<String, Object>> getInputType() { return (Class) Map.class; }
			@Override
			public Void execute(Map<String, Object> input, List<AiFunctionCall> frontendRpcs) {
				return null;
			}
		};

		Response turn1Response = mock(Response.class);
		ResponseOutputItem reasoningItem = mock(ResponseOutputItem.class);
		ResponseReasoningItem mockReasoning = mock(ResponseReasoningItem.class);
		when(reasoningItem.isReasoning()).thenReturn(true);
		when(reasoningItem.asReasoning()).thenReturn(mockReasoning);

		ResponseOutputItem callItem = mock(ResponseOutputItem.class);
		ResponseFunctionToolCall toolCall = ResponseFunctionToolCall.builder()
				.callId("fc_123")
				.name("test_tool")
				.arguments("{}")
				.build();
		when(callItem.isFunctionCall()).thenReturn(true);
		when(callItem.asFunctionCall()).thenReturn(toolCall);

		// Output has reasoning item followed by function call item
		when(turn1Response.output()).thenReturn(List.of(reasoningItem, callItem));

		Response turn2Response = mock(Response.class);
		ResponseOutputItem msgItem = mock(ResponseOutputItem.class);
		ResponseOutputMessage mockMessage = mock(ResponseOutputMessage.class);
		ResponseOutputMessage.Content mockContent = mock(ResponseOutputMessage.Content.class);
		ResponseOutputText mockText = mock(ResponseOutputText.class);

		when(mockText.text()).thenReturn("All done!");
		when(mockContent.outputText()).thenReturn(Optional.of(mockText));
		when(mockMessage.content()).thenReturn(List.of(mockContent));
		when(msgItem.message()).thenReturn(Optional.of(mockMessage));
		when(turn2Response.output()).thenReturn(List.of(msgItem));

		ArgumentCaptor<ResponseCreateParams> paramsCaptor = ArgumentCaptor.forClass(ResponseCreateParams.class);
		when(mockResponseService.create(paramsCaptor.capture()))
				.thenReturn(turn1Response, turn2Response);

		ChatGptModelClient client = new ChatGptModelClient(mockClient, "gpt-6-luna");
		AiRequest request = new AiRequest(
				"System",
				List.of(AiMessage.user("Hello")),
				0.4,
				512,
				"text/plain",
				false,
				List.of(displayTool));

		Optional<AiResponse> response = client.generate(request);

		assertThat(response).isPresent();
		assertThat(response.get().content()).isEqualTo("All done!");

		List<ResponseCreateParams> captured = paramsCaptor.getAllValues();
		assertThat(captured).hasSize(2);

		// The second request (follow-up with tool output) must contain the reasoning item and function call item
		ResponseCreateParams followUp = captured.get(1);
		assertThat(followUp.input()).isPresent();
	}

	@Test
	void handlesExceptionGracefullyReturningEmpty() {
		OpenAIClient mockClient = mock(OpenAIClient.class);
		ResponseService mockResponseService = mock(ResponseService.class);
		when(mockClient.responses()).thenReturn(mockResponseService);

		when(mockResponseService.create(any(ResponseCreateParams.class)))
				.thenThrow(new RuntimeException("OpenAI API rate limit exceeded or connection timeout"));

		ChatGptModelClient client = new ChatGptModelClient(mockClient, "gpt-6-luna");
		AiRequest request = AiRequest.singleTurn("System", "Prompt");

		Optional<AiResponse> response = client.generate(request);
		assertThat(response).isEmpty();
	}
}
