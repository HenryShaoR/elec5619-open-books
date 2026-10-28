package elec5619_lab07_group02.bookStore.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.dto.request.ChatRequest;
import elec5619_lab07_group02.bookStore.dto.response.ChatResponse;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import elec5619_lab07_group02.bookStore.service.ChatbotService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * REST endpoint for authenticated chatbot interactions.
 */
@RestController
@RequestMapping("/api/chat")
public class ChatbotController {

	private static final Logger log = LoggerFactory.getLogger(ChatbotController.class);

	private final ChatbotService chatbotService;

	public ChatbotController(ChatbotService chatbotService) {
		this.chatbotService = chatbotService;
	}

	@PostMapping
	public ResponseEntity<ChatResponse> chat(
			@Valid @RequestBody ChatRequest request,
			HttpServletRequest httpRequest) {

		Long userId = (Long) httpRequest.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
		if (userId == null) {
			log.warn("Unauthenticated attempt to access chatbot API");
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}

		return chatbotService.chat(userId, request)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build());
	}
}
