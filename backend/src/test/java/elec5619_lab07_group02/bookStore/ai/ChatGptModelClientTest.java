package elec5619_lab07_group02.bookStore.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.openai.client.OpenAIClient;
import com.openai.models.responses.Response;
import com.openai.models.responses.ResponseCreateParams;
import com.openai.models.responses.ResponseOutputItem;
import com.openai.models.responses.ResponseOutputMessage;
import com.openai.models.responses.ResponseOutputText;
import com.openai.models.responses.WebSearchTool;
import com.openai.services.blocking.ResponseService;

class ChatGptModelClientTest {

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
