package elec5619_lab07_group02.bookStore.ai.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.google.genai.Client;
import com.google.genai.types.Candidate;
import com.google.genai.types.Content;
import com.google.genai.types.FunctionCall;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.GoogleSearch;
import com.google.genai.types.Part;
import com.google.genai.types.Tool;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.AiMessage;
import elec5619_lab07_group02.bookStore.ai.AiRequest;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.adapter.GeminiToolAdapter;
import elec5619_lab07_group02.bookStore.ai.adapter.ToolExecutionResult;

/**
 * Concrete {@link AiModelClient} implementation for Google Gemini models.
 *
 * <p>Uses the official Google GenAI Java SDK ({@code com.google.genai:google-genai}) to communicate
 * with Gemini endpoints. Supports multi-turn tool calling via {@link GeminiToolAdapter} and collects
 * frontend-targeted RPCs into {@link AiResponse#functionCalls()}.
 */
@Component
public class GeminiModelClient implements AiModelClient {

	private static final Logger log = LoggerFactory.getLogger(GeminiModelClient.class);
	private static final String PROVIDER_NAME = "Gemini";
	private static final int MAX_TOOL_ITERATIONS = 5;

	private final String modelName;
	private final Client client;
	private final GeminiToolAdapter toolAdapter;
	private final boolean configured;

	public GeminiModelClient(String apiKey, String modelName) {
		this(apiKey, modelName, new GeminiToolAdapter());
	}

	@Autowired
	public GeminiModelClient(
			@Value("${app.ai.gemini.api-key:}") String apiKey,
			@Value("${app.ai.gemini.model:gemini-3.5-flash-lite}") String modelName,
			GeminiToolAdapter toolAdapter) {
		this.modelName = (modelName == null || modelName.isBlank()) ? "gemini-3.5-flash-lite" : modelName.trim();
		this.toolAdapter = (toolAdapter != null) ? toolAdapter : new GeminiToolAdapter();
		if (apiKey != null && !apiKey.isBlank()) {
			Client builtClient = null;
			try {
				builtClient = Client.builder().apiKey(apiKey.trim()).build();
			} catch (Exception e) {
				log.warn("Failed to initialize Google GenAI Client with provided API key: {}", e.getMessage());
			}
			this.client = builtClient;
			this.configured = (this.client != null);
		} else {
			this.client = null;
			this.configured = false;
			log.info("GEMINI_API_KEY is not configured. GeminiModelClient is disabled.");
		}
	}

	// Constructors for unit tests to inject a mock or configured Client
	public GeminiModelClient(Client client, String modelName) {
		this(client, modelName, new GeminiToolAdapter());
	}

	public GeminiModelClient(Client client, String modelName, GeminiToolAdapter toolAdapter) {
		this.client = client;
		this.modelName = (modelName == null || modelName.isBlank()) ? "gemini-3.5-flash-lite" : modelName.trim();
		this.toolAdapter = (toolAdapter != null) ? toolAdapter : new GeminiToolAdapter();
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
			log.debug("GeminiModelClient is not available. Skipping generation.");
			return Optional.empty();
		}
		if (request == null || request.messages().isEmpty()) {
			log.warn("Received empty or null AiRequest for GeminiModelClient.");
			return Optional.empty();
		}

		try {
			List<AiFunctionCall> frontendRpcs = new ArrayList<>();
			GenerateContentConfig.Builder configBuilder = GenerateContentConfig.builder();

			if (request.systemInstruction() != null && !request.systemInstruction().isBlank()) {
				Content systemContent = Content.builder()
						.parts(List.of(Part.builder().text(request.systemInstruction().trim()).build()))
						.build();
				configBuilder.systemInstruction(systemContent);
			}

			if (request.temperature() != null) {
				configBuilder.temperature(request.temperature().floatValue());
			}
			if (request.maxOutputTokens() != null) {
				configBuilder.maxOutputTokens(request.maxOutputTokens());
			}
			if (request.responseMimeType() != null && !request.responseMimeType().isBlank()) {
				configBuilder.responseMimeType(request.responseMimeType());
			}

			List<Tool> geminiTools = new ArrayList<>();
			if (request.webSearchEnabled()) {
				geminiTools.add(Tool.builder()
						.googleSearch(GoogleSearch.builder().build())
						.build());
			}
			boolean hasCustomTools = request.tools() != null && !request.tools().isEmpty();
			if (hasCustomTools) {
				geminiTools.add(toolAdapter.toGeminiTool(request.tools()));
			}
			if (!geminiTools.isEmpty()) {
				configBuilder.tools(geminiTools);
			}

			GenerateContentConfig config = configBuilder.build();

			List<Content> contents = new ArrayList<>();
			for (AiMessage msg : request.messages()) {
				String role = (msg.role() == AiMessage.Role.MODEL) ? "model" : "user";
				contents.add(Content.builder()
						.role(role)
						.parts(List.of(Part.builder().text(msg.content() != null ? msg.content() : "").build()))
						.build());
			}

			GenerateContentResponse response = client.models.generateContent(
					modelName,
					contents,
					config);

			if (response == null) {
				log.warn("Received null GenerateContentResponse from Gemini model '{}'", modelName);
				return Optional.empty();
			}

			int iterations = 0;
			while (hasCustomTools
					&& iterations < MAX_TOOL_ITERATIONS
					&& response.functionCalls() != null
					&& !response.functionCalls().isEmpty()) {
				iterations++;

				List<FunctionCall> functionCalls = response.functionCalls();
				contents.add(extractModelTurnContent(response, functionCalls));

				List<Part> functionResponseParts = new ArrayList<>();
				for (FunctionCall call : functionCalls) {
					Optional<ToolExecutionResult<Part>> execResult =
							toolAdapter.executeToolCall(call, request.tools(), request.userId(), frontendRpcs);
					execResult.ifPresent(res -> functionResponseParts.add(res.vendorResponseItem()));
				}

				if (functionResponseParts.isEmpty()) {
					break;
				}

				contents.add(Content.builder()
						.role("user")
						.parts(functionResponseParts)
						.build());

				response = client.models.generateContent(modelName, contents, config);
				if (response == null) {
					log.warn("Received null GenerateContentResponse during tool loop from Gemini model '{}'", modelName);
					return Optional.empty();
				}
			}

			String generatedText = response.text();
			return Optional.of(new AiResponse(generatedText, modelName, frontendRpcs));
		} catch (Exception e) {
			log.warn("Gemini generation failed for model '{}': {}", modelName, e.getMessage());
			return Optional.empty();
		}
	}

	private Content extractModelTurnContent(GenerateContentResponse response, List<FunctionCall> functionCalls) {
		if (response.candidates() != null && response.candidates().isPresent()) {
			List<Candidate> candidates = response.candidates().get();
			if (!candidates.isEmpty() && candidates.get(0).content().isPresent()) {
				return candidates.get(0).content().get();
			}
		}

		List<Part> callParts = functionCalls.stream()
				.map(fc -> Part.builder().functionCall(fc).build())
				.toList();

		return Content.builder()
				.role("model")
				.parts(callParts)
				.build();
	}
}
