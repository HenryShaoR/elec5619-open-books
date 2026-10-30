package elec5619_lab07_group02.bookStore.ai.feature;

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
import elec5619_lab07_group02.bookStore.ai.AiRequest;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.client.AiModelClient;
import elec5619_lab07_group02.bookStore.ai.tool.DisplayBookCardsTool;
import elec5619_lab07_group02.bookStore.ai.tool.FindBooksByTagsTool;

class ChatbotFeatureTest {

	private AiModelClient mockModelClient;
	private FindBooksByTagsTool mockFindBooksTool;
	private DisplayBookCardsTool mockDisplayCardsTool;
	private ChatbotFeature feature;

	@BeforeEach
	void setUp() {
		mockModelClient = mock(AiModelClient.class);
		mockFindBooksTool = mock(FindBooksByTagsTool.class);
		mockDisplayCardsTool = mock(DisplayBookCardsTool.class);

		feature = new ChatbotFeature(mockModelClient, List.of(mockFindBooksTool, mockDisplayCardsTool));
	}

	@Test
	void returnsEmptyWhenInputIsNull() {
		assertThat(feature.execute(null)).isEmpty();
	}

	@Test
	void returnsEmptyWhenMessagesAreEmpty() {
		ChatbotInput input = new ChatbotInput(List.of());
		assertThat(feature.execute(input)).isEmpty();
	}

	@Test
	void returnsEmptyWhenModelClientNotAvailable() {
		when(mockModelClient.isAvailable()).thenReturn(false);

		ChatbotInput input = new ChatbotInput(List.of(AiMessage.user("Hello")));
		assertThat(feature.execute(input)).isEmpty();
	}

	@Test
	void buildsAiRequestWithToolsConversationHistoryAndParsesOutput() {
		when(mockModelClient.isAvailable()).thenReturn(true);

		AiFunctionCall cardRpc = new AiFunctionCall("display_book_cards", List.of(1L, 2L));
		AiResponse mockResponse = new AiResponse(
				"Here are great sci-fi books for you!",
				"gemini-test",
				List.of(cardRpc));

		when(mockModelClient.generate(any(AiRequest.class))).thenReturn(Optional.of(mockResponse));

		List<AiMessage> conversation = List.of(
				AiMessage.user("Can you recommend sci-fi books?"),
				AiMessage.model("Sure! Looking them up..."),
				AiMessage.user("Something with space exploration."));

		ChatbotInput input = new ChatbotInput(conversation);
		Optional<ChatbotOutput> outputOpt = feature.execute(input);

		assertThat(outputOpt).isPresent();
		ChatbotOutput output = outputOpt.get();
		assertThat(output.reply()).isEqualTo("Here are great sci-fi books for you!");
		assertThat(output.functionCalls()).containsExactly(cardRpc);

		ArgumentCaptor<AiRequest> captor = ArgumentCaptor.forClass(AiRequest.class);
		verify(mockModelClient).generate(captor.capture());

		AiRequest capturedRequest = captor.getValue();
		assertThat(capturedRequest.systemInstruction()).contains("Available category tags in the catalogue");
		assertThat(capturedRequest.systemInstruction()).contains("SCIENCE_FICTION");
		assertThat(capturedRequest.messages()).isEqualTo(conversation);
		assertThat(capturedRequest.tools()).containsExactly(mockFindBooksTool, mockDisplayCardsTool);
		assertThat(capturedRequest.temperature()).isEqualTo(0.7);
		assertThat(capturedRequest.maxOutputTokens()).isEqualTo(1024);
	}

	@Test
	void passesUserIdAndAllNineToolsToAiRequest() {
		when(mockModelClient.isAvailable()).thenReturn(true);
		when(mockModelClient.generate(any(AiRequest.class)))
				.thenReturn(Optional.of(new AiResponse("Ok", "model", List.of())));

		elec5619_lab07_group02.bookStore.ai.tool.ProposeTicketTool mockProposeTool =
				mock(elec5619_lab07_group02.bookStore.ai.tool.ProposeTicketTool.class);
		elec5619_lab07_group02.bookStore.ai.tool.FindUserTicketsTool mockFindTicketsTool =
				mock(elec5619_lab07_group02.bookStore.ai.tool.FindUserTicketsTool.class);
		elec5619_lab07_group02.bookStore.ai.tool.DisplayTicketCardsTool mockDisplayTicketsTool =
				mock(elec5619_lab07_group02.bookStore.ai.tool.DisplayTicketCardsTool.class);
		elec5619_lab07_group02.bookStore.ai.tool.ListUnreturnedBooksTool mockListUnreturnedTool =
				mock(elec5619_lab07_group02.bookStore.ai.tool.ListUnreturnedBooksTool.class);
		elec5619_lab07_group02.bookStore.ai.tool.ListUserOrdersTool mockListOrdersTool =
				mock(elec5619_lab07_group02.bookStore.ai.tool.ListUserOrdersTool.class);
		elec5619_lab07_group02.bookStore.ai.tool.DisplayOrderCardsTool mockDisplayOrdersTool =
				mock(elec5619_lab07_group02.bookStore.ai.tool.DisplayOrderCardsTool.class);
		elec5619_lab07_group02.bookStore.ai.tool.GetOrderBooksTool mockGetOrderBooksTool =
				mock(elec5619_lab07_group02.bookStore.ai.tool.GetOrderBooksTool.class);

		ChatbotFeature fullFeature = new ChatbotFeature(
				mockModelClient,
				mockFindBooksTool,
				mockDisplayCardsTool,
				mockProposeTool,
				mockFindTicketsTool,
				mockDisplayTicketsTool,
				mockListUnreturnedTool,
				mockListOrdersTool,
				mockDisplayOrdersTool,
				mockGetOrderBooksTool);

		ChatbotInput input = new ChatbotInput(100L, List.of(AiMessage.user("Help with ticket")));
		fullFeature.execute(input);

		ArgumentCaptor<AiRequest> captor = ArgumentCaptor.forClass(AiRequest.class);
		verify(mockModelClient).generate(captor.capture());

		AiRequest request = captor.getValue();
		assertThat(request.userId()).isEqualTo(100L);
		assertThat(request.tools()).hasSize(9);
		assertThat(request.systemInstruction()).contains("list_unreturned_books");
		assertThat(request.systemInstruction()).contains("list_user_orders");
		assertThat(request.systemInstruction()).contains("display_order_cards");
		assertThat(request.systemInstruction()).contains("get_order_books");
	}
}

