package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.AiMessage;
import elec5619_lab07_group02.bookStore.ai.feature.ChatbotFeature;
import elec5619_lab07_group02.bookStore.ai.feature.ChatbotInput;
import elec5619_lab07_group02.bookStore.ai.feature.ChatbotOutput;
import elec5619_lab07_group02.bookStore.dto.request.ChatMessageDto;
import elec5619_lab07_group02.bookStore.dto.request.ChatRequest;
import elec5619_lab07_group02.bookStore.dto.response.ChatResponse;

class ChatbotServiceTest {

	private ChatbotFeature mockFeature;
	private ChatbotService service;

	@BeforeEach
	void setUp() {
		mockFeature = mock(ChatbotFeature.class);
		service = new ChatbotService(mockFeature);
	}

	@Test
	void filtersInvalidTurnsAndSkipsFeatureWhenNothingRemains() {
		assertThat(service.chat(new ChatRequest(List.of(
				new ChatMessageDto("user", null), new ChatMessageDto("user", " \t "))))).isEmpty();
		org.mockito.Mockito.verifyNoInteractions(mockFeature);
	}

	@Test
	void featureFailureReturnsEmptyForSafeControllerFallback() {
		when(mockFeature.execute(any())).thenThrow(new IllegalStateException("Provider unavailable"));
		assertThat(service.chat(new ChatRequest(List.of(new ChatMessageDto("user", "Hello"))))).isEmpty();
	}

	@Test
	void configuredConstructorResolvesSelectedProvider() {
		var resolver = mock(elec5619_lab07_group02.bookStore.ai.client.AiModelClientResolver.class);
		var client = mock(elec5619_lab07_group02.bookStore.ai.client.AiModelClient.class);
		when(resolver.resolve("gemini")).thenReturn(client);
		var configured = new ChatbotService(resolver,
				mock(elec5619_lab07_group02.bookStore.ai.tool.FindBooksByTagsTool.class),
				mock(elec5619_lab07_group02.bookStore.ai.tool.DisplayBookCardsTool.class),
				mock(elec5619_lab07_group02.bookStore.ai.tool.ProposeTicketTool.class),
				mock(elec5619_lab07_group02.bookStore.ai.tool.FindUserTicketsTool.class),
				mock(elec5619_lab07_group02.bookStore.ai.tool.DisplayTicketCardsTool.class),
				mock(elec5619_lab07_group02.bookStore.ai.tool.ListUnreturnedBooksTool.class),
				mock(elec5619_lab07_group02.bookStore.ai.tool.ListUserOrdersTool.class),
				mock(elec5619_lab07_group02.bookStore.ai.tool.DisplayOrderCardsTool.class),
				mock(elec5619_lab07_group02.bookStore.ai.tool.GetOrderBooksTool.class), "gemini");
		assertThat(configured.chat(new ChatRequest(List.of(new ChatMessageDto(null, "Hello"))))).isEmpty();
		verify(resolver).resolve("gemini");
	}

	@Test
	void returnsEmptyOnNullOrEmptyRequest() {
		assertThat(service.chat(null)).isEmpty();
		assertThat(service.chat(new ChatRequest(List.of()))).isEmpty();
	}

	@Test
	void convertsMessagesAndReturnsChatResponse() {
		AiFunctionCall bookCall = new AiFunctionCall("display_book_cards", List.of(10L));
		ChatbotOutput featureOutput = new ChatbotOutput(
				"Here is a great sci-fi novel!",
				List.of(bookCall));

		when(mockFeature.execute(any(ChatbotInput.class))).thenReturn(Optional.of(featureOutput));

		ChatRequest request = new ChatRequest(List.of(
				new ChatMessageDto("user", "Recommend a sci-fi book"),
				new ChatMessageDto("assistant", "Sure, what kind?"),
				new ChatMessageDto("user", "Space opera")));

		Optional<ChatResponse> responseOpt = service.chat(request);

		assertThat(responseOpt).isPresent();
		ChatResponse response = responseOpt.get();
		assertThat(response.reply()).isEqualTo("Here is a great sci-fi novel!");
		assertThat(response.functionCalls()).containsExactly(bookCall);

		ArgumentCaptor<ChatbotInput> captor = ArgumentCaptor.forClass(ChatbotInput.class);
		verify(mockFeature).execute(captor.capture());

		ChatbotInput capturedInput = captor.getValue();
		assertThat(capturedInput.messages()).hasSize(3);
		assertThat(capturedInput.messages().get(0).role()).isEqualTo(AiMessage.Role.USER);
		assertThat(capturedInput.messages().get(0).content()).isEqualTo("Recommend a sci-fi book");
		assertThat(capturedInput.messages().get(1).role()).isEqualTo(AiMessage.Role.MODEL);
		assertThat(capturedInput.messages().get(1).content()).isEqualTo("Sure, what kind?");
		assertThat(capturedInput.messages().get(2).role()).isEqualTo(AiMessage.Role.USER);
		assertThat(capturedInput.messages().get(2).content()).isEqualTo("Space opera");
	}

	@Test
	void returnsEmptyWhenFeatureReturnsEmpty() {
		when(mockFeature.execute(any())).thenReturn(Optional.empty());

		ChatRequest request = new ChatRequest(List.of(new ChatMessageDto("user", "Hello")));
		assertThat(service.chat(request)).isEmpty();
	}

	@Test
	void passesUserIdToChatbotInputWhenProvided() {
		when(mockFeature.execute(any(ChatbotInput.class)))
				.thenReturn(Optional.of(new ChatbotOutput("Response", List.of())));

		ChatRequest request = new ChatRequest(List.of(new ChatMessageDto("user", "Hello")));
		service.chat(100L, request);

		ArgumentCaptor<ChatbotInput> captor = ArgumentCaptor.forClass(ChatbotInput.class);
		verify(mockFeature).execute(captor.capture());
		assertThat(captor.getValue().userId()).isEqualTo(100L);
	}
}

