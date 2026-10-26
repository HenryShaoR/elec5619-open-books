package elec5619_lab07_group02.bookStore.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import com.openai.models.ResponseFormatJsonObject;
import com.openai.models.responses.EasyInputMessage;
import com.openai.models.responses.Response;
import com.openai.models.responses.ResponseCreateParams;
import com.openai.models.responses.ResponseFormatTextConfig;
import com.openai.models.responses.ResponseInputItem;
import com.openai.models.responses.ResponseOutputText;
import com.openai.models.responses.ResponseTextConfig;
import com.openai.models.responses.WebSearchTool;

/**
 * Concrete {@link AiModelClient} implementation for OpenAI ChatGPT models using the Responses API.
 *
 * <p>Uses the official OpenAI Java SDK ({@code com.openai:openai-java}) to communicate
 * with OpenAI endpoints. Built-in web search grounding is enabled via {@link WebSearchTool}
 * when requested. If no API key is configured or an external service error occurs,
 * this client logs a warning and returns {@link Optional#empty()} gracefully so that background tasks
 * and standard book management flows never fail catastrophically.
 */
@Component
public class ChatGptModelClient implements AiModelClient {

	private static final Logger log = LoggerFactory.getLogger(ChatGptModelClient.class);
	private static final String PROVIDER_NAME = "ChatGPT";

	private final String modelName;
	private final OpenAIClient client;
	private final boolean configured;

	@Autowired
	public ChatGptModelClient(
			@Value("${app.ai.openai.api-key:}") String apiKey,
			@Value("${app.ai.openai.model:gpt-6-luna}") String modelName) {
		this.modelName = (modelName == null || modelName.isBlank()) ? "gpt-6-luna" : modelName.trim();
		if (apiKey != null && !apiKey.isBlank()) {
			OpenAIClient builtClient = null;
			try {
				builtClient = OpenAIOkHttpClient.builder().apiKey(apiKey.trim()).build();
			} catch (Exception e) {
				log.warn("Failed to initialize OpenAI Client with provided API key: {}", e.getMessage());
			}
			this.client = builtClient;
			this.configured = (this.client != null);
		} else {
			this.client = null;
			this.configured = false;
			log.info("OPENAI_API_KEY is not configured. ChatGptModelClient is disabled.");
		}
	}

	// Constructor for unit tests to inject a mock or configured Client
	ChatGptModelClient(OpenAIClient client, String modelName) {
		this.client = client;
		this.modelName = (modelName == null || modelName.isBlank()) ? "gpt-6-luna" : modelName.trim();
		this.configured = (client != null);
	}

	@Override
	public String getProviderName() {
		return PROVIDER_NAME;
	}

	@Override
	public boolean isAvailable() {
		return configured && client != null;
	}

	@Override
	public Optional<AiResponse> generate(AiRequest request) {
		if (!isAvailable()) {
			log.debug("ChatGptModelClient is not available. Skipping generation.");
			return Optional.empty();
		}
		if (request == null || request.messages().isEmpty()) {
			log.warn("Received empty or null AiRequest for ChatGptModelClient.");
			return Optional.empty();
		}

		try {
			ResponseCreateParams.Builder paramsBuilder = ResponseCreateParams.builder()
					.model(modelName);

			if (request.systemInstruction() != null && !request.systemInstruction().isBlank()) {
				paramsBuilder.instructions(request.systemInstruction().trim());
			}

			if (request.temperature() != null) {
				paramsBuilder.temperature(request.temperature());
			}

			if (request.maxOutputTokens() != null) {
				paramsBuilder.maxOutputTokens(request.maxOutputTokens().longValue());
			}

			if ("application/json".equalsIgnoreCase(request.responseMimeType())) {
				paramsBuilder.text(ResponseTextConfig.builder()
						.format(ResponseFormatTextConfig.ofJsonObject(ResponseFormatJsonObject.builder().build()))
						.build());
			}

			if (request.webSearchEnabled()) {
				paramsBuilder.addTool(WebSearchTool.builder()
						.type(WebSearchTool.Type.WEB_SEARCH)
						.build());
			}

			// Single-turn optimization vs multi-turn conversation messages
			if (request.messages().size() == 1 && request.messages().get(0).role() == AiMessage.Role.USER) {
				String content = request.messages().get(0).content();
				paramsBuilder.input(content != null ? content : "");
			} else {
				List<ResponseInputItem> inputItems = new ArrayList<>();
				for (AiMessage msg : request.messages()) {
					EasyInputMessage.Role role = (msg.role() == AiMessage.Role.MODEL)
							? EasyInputMessage.Role.ASSISTANT
							: EasyInputMessage.Role.USER;
					inputItems.add(ResponseInputItem.ofEasyInputMessage(
							EasyInputMessage.builder()
									.role(role)
									.content(EasyInputMessage.Content.ofTextInput(msg.content() != null ? msg.content() : ""))
									.build()));
				}
				paramsBuilder.inputOfResponse(inputItems);
			}

			Response response = client.responses().create(paramsBuilder.build());
			if (response == null || response.output() == null) {
				log.warn("Received null Response from ChatGPT model '{}'", modelName);
				return Optional.empty();
			}

			// Extract output text across output items as documented in web-search.md
			String generatedText = response.output().stream()
					.flatMap(item -> item.message().stream())
					.flatMap(message -> message.content().stream())
					.flatMap(content -> content.outputText().stream())
					.map(ResponseOutputText::text)
					.collect(Collectors.joining());

			return Optional.of(new AiResponse(generatedText, modelName));
		} catch (Exception e) {
			log.warn("ChatGPT generation failed for model '{}': {}", modelName, e.getMessage());
			return Optional.empty();
		}
	}
}
