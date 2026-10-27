package elec5619_lab07_group02.bookStore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.dto.request.ChatMessageDto;
import elec5619_lab07_group02.bookStore.dto.request.ChatRequest;
import elec5619_lab07_group02.bookStore.dto.response.ChatResponse;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import elec5619_lab07_group02.bookStore.service.ChatbotService;

class ChatbotControllerTest {

	private ChatbotService chatbotService;
	private ChatbotController controller;
	private MockHttpServletRequest httpRequest;

	@BeforeEach
	void setUp() {
		chatbotService = mock(ChatbotService.class);
		controller = new ChatbotController(chatbotService);
		httpRequest = new MockHttpServletRequest();
	}

	@Test
	void returnsUnauthorizedWhenNotSignedIn() {
		httpRequest.removeAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);

		ChatRequest request = new ChatRequest(List.of(new ChatMessageDto("user", "Hello")));
		ResponseEntity<ChatResponse> response = controller.chat(request, httpRequest);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
		verify(chatbotService, never()).chat(any(), any());
	}

	@Test
	void returnsOkWithChatResponseWhenSignedIn() {
		httpRequest.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 42L);

		AiFunctionCall bookCall = new AiFunctionCall("display_book_cards", List.of(1L));
		ChatResponse serviceResponse = new ChatResponse("I found this book!", List.of(bookCall));
		when(chatbotService.chat(eq(42L), any(ChatRequest.class))).thenReturn(Optional.of(serviceResponse));

		ChatRequest request = new ChatRequest(List.of(new ChatMessageDto("user", "Find Dune")));
		ResponseEntity<ChatResponse> response = controller.chat(request, httpRequest);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().reply()).isEqualTo("I found this book!");
		assertThat(response.getBody().functionCalls()).containsExactly(bookCall);
	}

	@Test
	void returnsServiceUnavailableWhenChatbotServiceFails() {
		httpRequest.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 42L);
		when(chatbotService.chat(eq(42L), any(ChatRequest.class))).thenReturn(Optional.empty());

		ChatRequest request = new ChatRequest(List.of(new ChatMessageDto("user", "Hello")));
		ResponseEntity<ChatResponse> response = controller.chat(request, httpRequest);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
	}
}

