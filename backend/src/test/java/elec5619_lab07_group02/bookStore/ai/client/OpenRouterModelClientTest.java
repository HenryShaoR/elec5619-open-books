package elec5619_lab07_group02.bookStore.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.AiMessage;
import elec5619_lab07_group02.bookStore.ai.AiRequest;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.adapter.OpenRouterToolAdapter;
import elec5619_lab07_group02.bookStore.ai.adapter.OpenRouterToolAdapter.OpenRouterFunctionCall;
import elec5619_lab07_group02.bookStore.ai.adapter.OpenRouterToolAdapter.OpenRouterToolCall;
import elec5619_lab07_group02.bookStore.ai.adapter.ToolExecutionResult;
import elec5619_lab07_group02.bookStore.ai.client.OpenRouterModelClient.ChatCompletionChoice;
import elec5619_lab07_group02.bookStore.ai.client.OpenRouterModelClient.ChatCompletionMessage;
import elec5619_lab07_group02.bookStore.ai.client.OpenRouterModelClient.ChatCompletionResponse;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

class OpenRouterModelClientTest {

	private RestClient mockRestClient;
	private RestClient.RequestBodyUriSpec mockRequestBodyUriSpec;
	private RestClient.RequestBodySpec mockRequestBodySpec;
	private RestClient.ResponseSpec mockResponseSpec;
	private OpenRouterToolAdapter mockToolAdapter;
	private OpenRouterModelClient client;

	@BeforeEach
	void setUp() {
		mockRestClient = mock(RestClient.class);
		mockRequestBodyUriSpec = mock(RestClient.RequestBodyUriSpec.class);
		mockRequestBodySpec = mock(RestClient.RequestBodySpec.class);
		mockResponseSpec = mock(RestClient.ResponseSpec.class);
		mockToolAdapter = mock(OpenRouterToolAdapter.class);

		when(mockRestClient.post()).thenReturn(mockRequestBodyUriSpec);
		when(mockRequestBodyUriSpec.uri("/chat/completions")).thenReturn(mockRequestBodySpec);
		when(mockRequestBodySpec.contentType(MediaType.APPLICATION_JSON)).thenReturn(mockRequestBodySpec);
		when(mockRequestBodySpec.body(any(Object.class))).thenReturn(mockRequestBodySpec);
		when(mockRequestBodySpec.retrieve()).thenReturn(mockResponseSpec);

		client = new OpenRouterModelClient(
				mockRestClient,
				"openai/gpt-4o-mini",
				mockToolAdapter,
				AiTool.createDefaultObjectMapper());
	}

	@Test
	void providesCorrectProviderName() {
		assertThat(client.getProviderName()).isEqualTo("OpenRouter");
	}

	@Test
	void apiKeyEnablesClientWithoutSendingARequest() {
		var configured = new OpenRouterModelClient("test-api-key", "test-model");
		assertThat(configured.isAvailable()).isTrue();
		assertThat(configured.generate(null)).isEmpty();
		var disabled = new OpenRouterModelClient("", "test-model");
		assertThat(disabled.generate(AiRequest.singleTurn(null, "Hello"))).isEmpty();
	}

	@Test
	void emptyProviderChoicesReturnNoAnswer() {
		when(mockResponseSpec.body(ChatCompletionResponse.class)).thenReturn(new ChatCompletionResponse("id", "model", List.of()));
		assertThat(client.generate(AiRequest.singleTurn(null, "Hello"))).isEmpty();
	}

	@Test
	void availabilityReflectsConfiguration() {
		assertThat(client.isAvailable()).isTrue();

		OpenRouterModelClient unconfigured = new OpenRouterModelClient("", "openai/gpt-4o-mini");
		assertThat(unconfigured.isAvailable()).isFalse();
	}

	@Test
	void returnsEmptyWhenRequestIsNull() {
		assertThat(client.generate(null)).isEmpty();
	}

	@Test
	void returnsEmptyWhenMessagesAreEmpty() {
		AiRequest request = new AiRequest(null, List.of(), 0.5, 100, "text/plain");
		assertThat(client.generate(request)).isEmpty();
	}

	@Test
	void generatesSingleTurnResponseSuccessfully() {
		ChatCompletionMessage msg = new ChatCompletionMessage("assistant", "Hello from OpenRouter!", null);
		ChatCompletionChoice choice = new ChatCompletionChoice(0, msg, "stop");
		ChatCompletionResponse response = new ChatCompletionResponse("gen-123", "openai/gpt-4o-mini", List.of(choice));

		when(mockResponseSpec.body(ChatCompletionResponse.class)).thenReturn(response);

		AiRequest request = AiRequest.singleTurn("You are helpful.", "Hello");
		Optional<AiResponse> result = client.generate(request);

		assertThat(result).isPresent();
		assertThat(result.get().content()).isEqualTo("Hello from OpenRouter!");
		assertThat(result.get().modelName()).isEqualTo("openai/gpt-4o-mini");
		assertThat(result.get().functionCalls()).isEmpty();
	}

	@Test
	void handlesMultiTurnToolCallingAndCollectsFrontendRpcs() {
		OpenRouterToolCall toolCall = new OpenRouterToolCall(
				"call_1",
				"function",
				new OpenRouterFunctionCall("display_order_cards", "{\"orderIds\":[1]}"));

		ChatCompletionMessage toolCallMsg = new ChatCompletionMessage("assistant", null, List.of(toolCall));
		ChatCompletionChoice choice1 = new ChatCompletionChoice(0, toolCallMsg, "tool_calls");
		ChatCompletionResponse response1 = new ChatCompletionResponse("resp-1", "openai/gpt-4o-mini", List.of(choice1));

		ChatCompletionMessage finalMsg = new ChatCompletionMessage("assistant", "Here is your order card.", null);
		ChatCompletionChoice choice2 = new ChatCompletionChoice(0, finalMsg, "stop");
		ChatCompletionResponse response2 = new ChatCompletionResponse("resp-2", "openai/gpt-4o-mini", List.of(choice2));

		when(mockResponseSpec.body(ChatCompletionResponse.class)).thenReturn(response1, response2);

		AiTool<?, ?> mockTool = mock(AiTool.class);
		when(mockTool.getName()).thenReturn("display_order_cards");

		Map<String, Object> toolResponseMsg = Map.of(
				"role", "tool",
				"tool_call_id", "call_1",
				"name", "display_order_cards",
				"content", "{\"result\":\"ok\"}");

		when(mockToolAdapter.executeToolCall(any(), any(), any(), any()))
				.thenAnswer(inv -> {
					List<AiFunctionCall> rpcs = inv.getArgument(3);
					rpcs.add(new AiFunctionCall("display_order_cards", List.of(1L)));
					return Optional.of(new ToolExecutionResult<>("display_order_cards", toolResponseMsg, "ok"));
				});

		AiRequest request = new AiRequest(
				"Assistant system prompt",
				List.of(AiMessage.user("Show order 1")),
				0.3,
				256,
				"text/plain",
				false,
				List.of(mockTool),
				10L);

		Optional<AiResponse> result = client.generate(request);

		assertThat(result).isPresent();
		assertThat(result.get().content()).isEqualTo("Here is your order card.");
		assertThat(result.get().functionCalls()).hasSize(1);
		assertThat(result.get().functionCalls().get(0).name()).isEqualTo("display_order_cards");
	}

	@Test
	void returnsEmptyWhenHttpCallFails() {
		when(mockResponseSpec.body(ChatCompletionResponse.class)).thenThrow(new RuntimeException("Connection timeout"));

		AiRequest request = AiRequest.singleTurn("System", "Hi");
		Optional<AiResponse> result = client.generate(request);

		assertThat(result).isEmpty();
	}
}
