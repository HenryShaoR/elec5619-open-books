package elec5619_lab07_group02.bookStore.ai.client;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.AiMessage;
import elec5619_lab07_group02.bookStore.ai.AiRequest;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.adapter.OpenRouterToolAdapter;
import elec5619_lab07_group02.bookStore.ai.adapter.OpenRouterToolAdapter.OpenRouterToolCall;
import elec5619_lab07_group02.bookStore.ai.adapter.ToolExecutionResult;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

/**
 * Concrete {@link AiModelClient} implementation for OpenRouter communicating via
 * manual HTTP requests to the Chat Completions endpoint.
 *
 * <p>Supports multi-turn tool calling via {@link OpenRouterToolAdapter}, custom domain tools,
 * and OpenRouter's native server-side web search ({@code {"type": "openrouter:web_search"}}).
 */
@Component
public class OpenRouterModelClient implements AiModelClient {

	private static final Logger log = LoggerFactory.getLogger(OpenRouterModelClient.class);
	private static final String PROVIDER_NAME = "OpenRouter";
	private static final String DEFAULT_BASE_URL = "https://openrouter.ai/api/v1";
	private static final int MAX_TOOL_ITERATIONS = 5;

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record ChatCompletionChoice(
			@JsonProperty("index") Integer index,
			@JsonProperty("message") ChatCompletionMessage message,
			@JsonProperty("finish_reason") String finishReason) {}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record ChatCompletionMessage(
			@JsonProperty("role") String role,
			@JsonProperty("content") String content,
			@JsonProperty("tool_calls") List<OpenRouterToolCall> toolCalls) {}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record ChatCompletionResponse(
			@JsonProperty("id") String id,
			@JsonProperty("model") String model,
			@JsonProperty("choices") List<ChatCompletionChoice> choices) {}

	private final String modelName;
	private final RestClient restClient;
	private final OpenRouterToolAdapter toolAdapter;
	private final ObjectMapper objectMapper;
	private final boolean configured;

	public OpenRouterModelClient(String apiKey, String modelName) {
		this(apiKey, modelName, new OpenRouterToolAdapter(), AiTool.createDefaultObjectMapper());
	}

	@Autowired
	public OpenRouterModelClient(
			@Value("${app.ai.openrouter.api-key:}") String apiKey,
			@Value("${app.ai.openrouter.model:openai/gpt-4o-mini}") String modelName,
			OpenRouterToolAdapter toolAdapter,
			ObjectMapper objectMapper) {
		this.modelName = (modelName == null || modelName.isBlank()) ? "openai/gpt-4o-mini" : modelName.trim();
		this.toolAdapter = (toolAdapter != null) ? toolAdapter : new OpenRouterToolAdapter();
		this.objectMapper = (objectMapper != null) ? objectMapper : AiTool.createDefaultObjectMapper();

		if (apiKey != null && !apiKey.isBlank()) {
			SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
			requestFactory.setConnectTimeout(Duration.ofSeconds(10));
			requestFactory.setReadTimeout(Duration.ofSeconds(60));

			this.restClient = RestClient.builder()
					.baseUrl(DEFAULT_BASE_URL)
					.requestFactory(requestFactory)
					.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey.trim())
					.defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
					.defaultHeader("HTTP-Referer", "http://localhost:8080")
					.defaultHeader("X-Title", "OpenBooks")
					.build();
			this.configured = true;
		} else {
			this.restClient = null;
			this.configured = false;
			log.info("OPENROUTER_API_KEY is not configured. OpenRouterModelClient is disabled.");
		}
	}

	// Constructor for unit tests to inject a pre-configured or mock RestClient
	public OpenRouterModelClient(RestClient restClient, String modelName) {
		this(restClient, modelName, new OpenRouterToolAdapter(), AiTool.createDefaultObjectMapper());
	}

	public OpenRouterModelClient(
			RestClient restClient,
			String modelName,
			OpenRouterToolAdapter toolAdapter,
			ObjectMapper objectMapper) {
		this.restClient = restClient;
		this.modelName = (modelName == null || modelName.isBlank()) ? "openai/gpt-4o-mini" : modelName.trim();
		this.toolAdapter = (toolAdapter != null) ? toolAdapter : new OpenRouterToolAdapter();
		this.objectMapper = (objectMapper != null) ? objectMapper : AiTool.createDefaultObjectMapper();
		this.configured = (restClient != null);
	}

	@Override
	public String getProviderName() {
		return PROVIDER_NAME;
	}

	@Override
	public boolean isAvailable() {
		return configured && restClient != null;
	}

	@Override
	public Optional<AiResponse> generate(AiRequest request) {
		if (!isAvailable()) {
			log.debug("OpenRouterModelClient is not available. Skipping generation.");
			return Optional.empty();
		}
		if (request == null || request.messages().isEmpty()) {
			log.warn("Received empty or null AiRequest for OpenRouterModelClient.");
			return Optional.empty();
		}

		try {
			List<AiFunctionCall> frontendRpcs = new ArrayList<>();
			boolean hasCustomTools = request.tools() != null && !request.tools().isEmpty();
			List<Map<String, Object>> messages = buildInitialMessages(request);

			Map<String, Object> requestPayload = buildRequestPayload(request, messages);
			ChatCompletionResponse response = executePost(requestPayload);
			if (response == null || response.choices() == null || response.choices().isEmpty()) {
				log.warn("Received empty choices response from OpenRouter model '{}'", modelName);
				return Optional.empty();
			}

			int iterations = 0;
			ChatCompletionMessage currentMessage = response.choices().get(0).message();

			while (hasCustomTools && iterations < MAX_TOOL_ITERATIONS) {
				List<OpenRouterToolCall> toolCalls = (currentMessage != null) ? currentMessage.toolCalls() : null;
				if (toolCalls == null || toolCalls.isEmpty()) {
					break;
				}
				iterations++;

				// Append assistant message with tool calls to conversation history
				Map<String, Object> assistantTurn = new LinkedHashMap<>();
				assistantTurn.put("role", "assistant");
				assistantTurn.put("content", currentMessage.content() != null ? currentMessage.content() : "");
				assistantTurn.put("tool_calls", toolCalls);
				messages.add(assistantTurn);

				boolean executedAny = false;
				for (OpenRouterToolCall call : toolCalls) {
					Optional<ToolExecutionResult<Map<String, Object>>> execResult =
							toolAdapter.executeToolCall(call, request.tools(), request.userId(), frontendRpcs);
					if (execResult.isPresent()) {
						messages.add(execResult.get().vendorResponseItem());
						executedAny = true;
					}
				}

				if (!executedAny) {
					break;
				}

				requestPayload.put("messages", List.copyOf(messages));
				response = executePost(requestPayload);
				if (response == null || response.choices() == null || response.choices().isEmpty()) {
					log.warn("Received empty response during tool loop from OpenRouter model '{}'", modelName);
					return Optional.empty();
				}
				currentMessage = response.choices().get(0).message();
			}

			String generatedText = (currentMessage != null && currentMessage.content() != null)
					? currentMessage.content()
					: "";

			String actualModel = (response.model() != null && !response.model().isBlank())
					? response.model()
					: modelName;

			return Optional.of(new AiResponse(generatedText, actualModel, frontendRpcs));
		} catch (Exception e) {
			log.warn("OpenRouter generation failed for model '{}': {}", modelName, e.getMessage());
			return Optional.empty();
		}
	}

	private ChatCompletionResponse executePost(Map<String, Object> payload) {
		return restClient.post()
				.uri("/chat/completions")
				.contentType(MediaType.APPLICATION_JSON)
				.body(payload)
				.retrieve()
				.body(ChatCompletionResponse.class);
	}

	private List<Map<String, Object>> buildInitialMessages(AiRequest request) {
		List<Map<String, Object>> messages = new ArrayList<>();

		if (request.systemInstruction() != null && !request.systemInstruction().isBlank()) {
			Map<String, Object> sysMsg = new LinkedHashMap<>();
			sysMsg.put("role", "system");
			sysMsg.put("content", request.systemInstruction().trim());
			messages.add(sysMsg);
		}

		for (AiMessage msg : request.messages()) {
			String role = (msg.role() == AiMessage.Role.MODEL) ? "assistant" : "user";
			Map<String, Object> turn = new LinkedHashMap<>();
			turn.put("role", role);
			turn.put("content", msg.content() != null ? msg.content() : "");
			messages.add(turn);
		}

		return messages;
	}

	private Map<String, Object> buildRequestPayload(AiRequest request, List<Map<String, Object>> messages) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("model", modelName);
		payload.put("messages", messages);

		if (request.temperature() != null) {
			payload.put("temperature", request.temperature());
		}

		if (request.maxOutputTokens() != null) {
			payload.put("max_tokens", request.maxOutputTokens());
		}

		if ("application/json".equalsIgnoreCase(request.responseMimeType())) {
			payload.put("response_format", Map.of("type", "json_object"));
		}

		List<Map<String, Object>> tools = new ArrayList<>();
		if (request.webSearchEnabled()) {
			tools.add(Map.of("type", "openrouter:web_search"));
		}

		if (request.tools() != null && !request.tools().isEmpty()) {
			for (AiTool<?, ?> tool : request.tools()) {
				toolAdapter.toOpenRouterTool(tool).ifPresent(tools::add);
			}
		}

		if (!tools.isEmpty()) {
			payload.put("tools", tools);
		}

		return payload;
	}
}

