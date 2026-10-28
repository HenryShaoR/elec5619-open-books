package elec5619_lab07_group02.bookStore.ai.client;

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
import com.openai.models.responses.ResponseFunctionToolCall;
import com.openai.models.responses.ResponseInputItem;
import com.openai.models.responses.ResponseOutputItem;
import com.openai.models.responses.ResponseOutputText;
import com.openai.models.responses.ResponseReasoningItem;
import com.openai.models.responses.ResponseTextConfig;
import com.openai.models.responses.WebSearchTool;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.AiMessage;
import elec5619_lab07_group02.bookStore.ai.AiRequest;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.adapter.ChatGptToolAdapter;
import elec5619_lab07_group02.bookStore.ai.adapter.ToolExecutionResult;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

/**
 * Concrete {@link AiModelClient} implementation for OpenAI ChatGPT models using the Responses API.
 *
 * <p>Uses the official OpenAI Java SDK ({@code com.openai:openai-java}) to communicate
 * with OpenAI endpoints. Supports multi-turn tool calling via {@link ChatGptToolAdapter} and collects
 * frontend-targeted RPCs into {@link AiResponse#functionCalls()}.
 */
@Component
public class ChatGptModelClient implements AiModelClient {

	private static final Logger log = LoggerFactory.getLogger(ChatGptModelClient.class);
	private static final String PROVIDER_NAME = "ChatGPT";
	private static final int MAX_TOOL_ITERATIONS = 5;

	private final String modelName;
	private final OpenAIClient client;
	private final ChatGptToolAdapter toolAdapter;
	private final boolean configured;

	public ChatGptModelClient(String apiKey, String modelName) {
		this(apiKey, modelName, new ChatGptToolAdapter());
	}

	@Autowired
	public ChatGptModelClient(
			@Value("${app.ai.openai.api-key:}") String apiKey,
			@Value("${app.ai.openai.model:gpt-6-luna}") String modelName,
			ChatGptToolAdapter toolAdapter) {
		this.modelName = (modelName == null || modelName.isBlank()) ? "gpt-6-luna" : modelName.trim();
		this.toolAdapter = (toolAdapter != null) ? toolAdapter : new ChatGptToolAdapter();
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

	// Constructors for unit tests to inject a mock or configured Client
	public ChatGptModelClient(OpenAIClient client, String modelName) {
		this(client, modelName, new ChatGptToolAdapter());
	}

	public ChatGptModelClient(OpenAIClient client, String modelName, ChatGptToolAdapter toolAdapter) {
		this.client = client;
		this.modelName = (modelName == null || modelName.isBlank()) ? "gpt-6-luna" : modelName.trim();
		this.toolAdapter = (toolAdapter != null) ? toolAdapter : new ChatGptToolAdapter();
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
			List<AiFunctionCall> frontendRpcs = new ArrayList<>();
			boolean hasCustomTools = request.tools() != null && !request.tools().isEmpty();
			List<ResponseInputItem> conversationItems = buildInputItems(request.messages());

			boolean useSingleTurnString = !hasCustomTools
					&& request.messages().size() == 1
					&& request.messages().get(0).role() == AiMessage.Role.USER;

			ResponseCreateParams initialParams = buildCreateParams(request, conversationItems, useSingleTurnString);
			Response response = client.responses().create(initialParams);
			if (response == null || response.output() == null) {
				log.warn("Received null Response from ChatGPT model '{}'", modelName);
				return Optional.empty();
			}

			int iterations = 0;
			while (hasCustomTools && iterations < MAX_TOOL_ITERATIONS) {
				List<ResponseFunctionToolCall> toolCalls = extractFunctionCalls(response.output());
				if (toolCalls.isEmpty()) {
					break;
				}
				iterations++;

				// Preserve model output items in exact sequence so OpenAI Responses API
				// receives required reasoning items ('rs_...') directly before their
				// associated function call items ('fc_...').
				for (ResponseOutputItem item : response.output()) {
					toInputItem(item).ifPresent(conversationItems::add);
				}

				boolean executedAny = false;
				for (ResponseFunctionToolCall call : toolCalls) {
					Optional<ToolExecutionResult<ResponseInputItem>> execResult =
							toolAdapter.executeToolCall(call, request.tools(), request.userId(), frontendRpcs);
					if (execResult.isPresent()) {
						conversationItems.add(execResult.get().vendorResponseItem());
						executedAny = true;
					}
				}

				if (!executedAny) {
					break;
				}

				ResponseCreateParams followUpParams = buildCreateParams(request, conversationItems, false);
				response = client.responses().create(followUpParams);
				if (response == null || response.output() == null) {
					log.warn("Received null Response during tool loop from ChatGPT model '{}'", modelName);
					return Optional.empty();
				}
			}

			// Extract output text across output items as documented in web-search.md
			String generatedText = response.output().stream()
					.flatMap(item -> item.message().stream())
					.flatMap(message -> message.content().stream())
					.flatMap(content -> content.outputText().stream())
					.map(ResponseOutputText::text)
					.collect(Collectors.joining());

			return Optional.of(new AiResponse(generatedText, modelName, frontendRpcs));
		} catch (Exception e) {
			log.warn("ChatGPT generation failed for model '{}': {}", modelName, e.getMessage());
			return Optional.empty();
		}
	}

	private ResponseCreateParams buildCreateParams(
			AiRequest request,
			List<ResponseInputItem> conversationItems,
			boolean useSingleTurnString) {
		ResponseCreateParams.Builder paramsBuilder = ResponseCreateParams.builder()
				.model(modelName);

		if (request.systemInstruction() != null && !request.systemInstruction().isBlank()) {
			paramsBuilder.instructions(request.systemInstruction().trim());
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

		if (request.tools() != null && !request.tools().isEmpty()) {
			for (AiTool<?, ?> tool : request.tools()) {
				toolAdapter.toOpenAiTool(tool).ifPresent(paramsBuilder::addTool);
			}
		}

		if (useSingleTurnString) {
			String content = request.messages().get(0).content();
			paramsBuilder.input(content != null ? content : "");
		} else {
			paramsBuilder.inputOfResponse(List.copyOf(conversationItems));
		}

		return paramsBuilder.build();
	}

	private List<ResponseInputItem> buildInputItems(List<AiMessage> messages) {
		List<ResponseInputItem> inputItems = new ArrayList<>();
		for (AiMessage msg : messages) {
			EasyInputMessage.Role role = (msg.role() == AiMessage.Role.MODEL)
					? EasyInputMessage.Role.ASSISTANT
					: EasyInputMessage.Role.USER;
			inputItems.add(ResponseInputItem.ofEasyInputMessage(
					EasyInputMessage.builder()
							.role(role)
							.content(EasyInputMessage.Content.ofTextInput(msg.content() != null ? msg.content() : ""))
							.build()));
		}
		return inputItems;
	}

	private List<ResponseFunctionToolCall> extractFunctionCalls(List<ResponseOutputItem> outputItems) {
		if (outputItems == null || outputItems.isEmpty()) {
			return List.of();
		}
		List<ResponseFunctionToolCall> calls = new ArrayList<>();
		for (ResponseOutputItem item : outputItems) {
			if (item != null && item.isFunctionCall()) {
				calls.add(item.asFunctionCall());
			}
		}
		return calls;
	}

	private Optional<ResponseInputItem> toInputItem(ResponseOutputItem outputItem) {
		if (outputItem == null) {
			return Optional.empty();
		}
		if (outputItem.isReasoning()) {
			return Optional.of(ResponseInputItem.ofReasoning(outputItem.asReasoning()));
		}
		if (outputItem.isFunctionCall()) {
			return Optional.of(ResponseInputItem.ofFunctionCall(outputItem.asFunctionCall()));
		}
		if (outputItem.isMessage()) {
			return Optional.of(ResponseInputItem.ofResponseOutputMessage(outputItem.asMessage()));
		}
		if (outputItem.isWebSearchCall()) {
			return Optional.of(ResponseInputItem.ofWebSearchCall(outputItem.asWebSearchCall()));
		}
		if (outputItem.isFileSearchCall()) {
			return Optional.of(ResponseInputItem.ofFileSearchCall(outputItem.asFileSearchCall()));
		}
		return Optional.empty();
	}
}
