package elec5619_lab07_group02.bookStore.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.google.genai.Client;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.GoogleSearch;
import com.google.genai.types.Part;
import com.google.genai.types.Tool;

/**
 * Concrete {@link AiModelClient} implementation for Google Gemini models.
 *
 * <p>Uses the official Google GenAI Java SDK ({@code com.google.genai:google-genai}) to communicate
 * with Gemini endpoints. If no API key is configured or an external service error occurs,
 * this client logs a warning and returns {@link Optional#empty()} gracefully so that background tasks
 * and standard book management flows never fail catastrophically.
 */
@Component
public class GeminiModelClient implements AiModelClient {

	private static final Logger log = LoggerFactory.getLogger(GeminiModelClient.class);
	private static final String PROVIDER_NAME = "Gemini";

	private final String modelName;
	private final Client client;
	private final boolean configured;

	@Autowired
	public GeminiModelClient(
			@Value("${app.ai.gemini.api-key:}") String apiKey,
			@Value("${app.ai.gemini.model:gemini-3.5-flash-lite}") String modelName) {
		this.modelName = (modelName == null || modelName.isBlank()) ? "gemini-3.5-flash-lite" : modelName.trim();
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

	// Constructor for unit tests to inject a mock or configured Client
	GeminiModelClient(Client client, String modelName) {
		this.client = client;
		this.modelName = (modelName == null || modelName.isBlank()) ? "gemini-3.5-flash-lite" : modelName.trim();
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
			if (request.webSearchEnabled()) {
				Tool searchTool = Tool.builder()
						.googleSearch(GoogleSearch.builder().build())
						.build();
				configBuilder.tools(List.of(searchTool));
			}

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
					configBuilder.build());

			if (response == null) {
				log.warn("Received null GenerateContentResponse from Gemini model '{}'", modelName);
				return Optional.empty();
			}

			String generatedText = response.text();
			return Optional.of(new AiResponse(generatedText, modelName));
		} catch (Exception e) {
			log.warn("Gemini generation failed for model '{}': {}", modelName, e.getMessage());
			return Optional.empty();
		}
	}
}

