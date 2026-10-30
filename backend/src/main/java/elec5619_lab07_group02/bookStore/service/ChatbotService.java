package elec5619_lab07_group02.bookStore.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import elec5619_lab07_group02.bookStore.ai.AiMessage;
import elec5619_lab07_group02.bookStore.ai.client.AiModelClientResolver;
import elec5619_lab07_group02.bookStore.ai.feature.ChatbotFeature;
import elec5619_lab07_group02.bookStore.ai.feature.ChatbotInput;
import elec5619_lab07_group02.bookStore.ai.feature.ChatbotOutput;
import elec5619_lab07_group02.bookStore.ai.tool.DisplayBookCardsTool;
import elec5619_lab07_group02.bookStore.ai.tool.DisplayOrderCardsTool;
import elec5619_lab07_group02.bookStore.ai.tool.DisplayTicketCardsTool;
import elec5619_lab07_group02.bookStore.ai.tool.FindBooksByTagsTool;
import elec5619_lab07_group02.bookStore.ai.tool.FindUserTicketsTool;
import elec5619_lab07_group02.bookStore.ai.tool.GetOrderBooksTool;
import elec5619_lab07_group02.bookStore.ai.tool.ListUnreturnedBooksTool;
import elec5619_lab07_group02.bookStore.ai.tool.ListUserOrdersTool;
import elec5619_lab07_group02.bookStore.ai.tool.ProposeTicketTool;
import elec5619_lab07_group02.bookStore.dto.request.ChatMessageDto;
import elec5619_lab07_group02.bookStore.dto.request.ChatRequest;
import elec5619_lab07_group02.bookStore.dto.response.ChatResponse;

/**
 * Service orchestrating AI chatbot interactions.
 *
 * <p>Converts incoming HTTP chat turns to {@link AiMessage} history, invokes the bridged
 * {@link ChatbotFeature}, and maps output to {@link ChatResponse}.
 */
@Service
public class ChatbotService {

	private static final Logger log = LoggerFactory.getLogger(ChatbotService.class);

	private final ChatbotFeature chatbotFeature;

	@Autowired
	public ChatbotService(
			AiModelClientResolver resolver,
			FindBooksByTagsTool findBooksTool,
			DisplayBookCardsTool displayCardsTool,
			ProposeTicketTool proposeTicketTool,
			FindUserTicketsTool findUserTicketsTool,
			DisplayTicketCardsTool displayTicketCardsTool,
			ListUnreturnedBooksTool listUnreturnedBooksTool,
			ListUserOrdersTool listUserOrdersTool,
			DisplayOrderCardsTool displayOrderCardsTool,
			GetOrderBooksTool getOrderBooksTool,
			@Value("${app.ai.features.chatbot-provider:gemini}") String chatbotProvider) {
		this(new ChatbotFeature(
				resolver.resolve(chatbotProvider),
				findBooksTool,
				displayCardsTool,
				proposeTicketTool,
				findUserTicketsTool,
				displayTicketCardsTool,
				listUnreturnedBooksTool,
				listUserOrdersTool,
				displayOrderCardsTool,
				getOrderBooksTool));
	}

	public ChatbotService(ChatbotFeature chatbotFeature) {
		this.chatbotFeature = chatbotFeature;
	}

	/**
	 * Processes a chat interaction turn without authenticated user context.
	 */
	public Optional<ChatResponse> chat(ChatRequest request) {
		return chat(null, request);
	}

	/**
	 * Processes a chat interaction turn with authenticated user context.
	 *
	 * @param userId  authenticated user ID
	 * @param request conversation messages from the user
	 * @return chat response with assistant reply and frontend RPC calls, or empty if generation fails
	 */
	public Optional<ChatResponse> chat(Long userId, ChatRequest request) {
		if (request == null || request.messages() == null || request.messages().isEmpty()) {
			return Optional.empty();
		}

		List<AiMessage> aiMessages = new ArrayList<>();
		for (ChatMessageDto msg : request.messages()) {
			if (msg == null || msg.content() == null || msg.content().isBlank()) {
				continue;
			}
			String roleStr = (msg.role() != null) ? msg.role().trim().toLowerCase() : "user";
			if ("model".equals(roleStr) || "assistant".equals(roleStr)) {
				aiMessages.add(AiMessage.model(msg.content().trim()));
			} else {
				aiMessages.add(AiMessage.user(msg.content().trim()));
			}
		}

		if (aiMessages.isEmpty()) {
			return Optional.empty();
		}

		try {
			Optional<ChatbotOutput> outputOpt = chatbotFeature.execute(new ChatbotInput(userId, aiMessages));
			return outputOpt.map(output -> new ChatResponse(output.reply(), output.functionCalls()));
		} catch (Exception e) {
			log.error("Error executing ChatbotFeature: {}", e.getMessage(), e);
			return Optional.empty();
		}
	}
}
