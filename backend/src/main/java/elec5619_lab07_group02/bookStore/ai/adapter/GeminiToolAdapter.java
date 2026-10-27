package elec5619_lab07_group02.bookStore.ai.adapter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.types.FunctionCall;
import com.google.genai.types.FunctionDeclaration;
import com.google.genai.types.FunctionResponse;
import com.google.genai.types.Part;
import com.google.genai.types.Schema;
import com.google.genai.types.Tool;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

/**
 * Concrete adapter for Google Gemini models.
 *
 * <p>Translates abstract {@link AiTool} definitions into {@link com.google.genai.types.Tool}
 * and executes incoming Gemini {@link FunctionCall} invocations against the registered tools,
 * returning a Gemini {@link Part} with {@link FunctionResponse}.
 */
@Component
public class GeminiToolAdapter {

	private static final Logger log = LoggerFactory.getLogger(GeminiToolAdapter.class);

	private final ObjectMapper objectMapper;

	public GeminiToolAdapter() {
		this(AiTool.createDefaultObjectMapper());
	}

	@Autowired
	public GeminiToolAdapter(ObjectMapper objectMapper) {
		this.objectMapper = (objectMapper != null) ? objectMapper : AiTool.createDefaultObjectMapper();
	}

	/**
	 * Adapts a list of {@link AiTool} instances into a Gemini SDK {@link Tool} declaration.
	 */
	public Tool toGeminiTool(List<AiTool<?, ?>> tools) {
		if (tools == null || tools.isEmpty()) {
			return Tool.builder().build();
		}

		List<FunctionDeclaration> declarations = new ArrayList<>();
		for (AiTool<?, ?> tool : tools) {
			try {
				String schemaJson = objectMapper.writeValueAsString(tool.getParameterSchema());
				Schema parametersSchema = Schema.fromJson(schemaJson);

				FunctionDeclaration declaration = FunctionDeclaration.builder()
						.name(tool.getName())
						.description(tool.getDescription())
						.parameters(parametersSchema)
						.build();

				declarations.add(declaration);
			} catch (Exception e) {
				log.warn("Failed to adapt tool '{}' to Gemini FunctionDeclaration: {}", tool.getName(), e.getMessage());
			}
		}

		return Tool.builder()
				.functionDeclarations(declarations)
				.build();
	}

	/**
	 * Executes a Gemini {@link FunctionCall} against the registered tools and packages the result into a Gemini {@link Part}.
	 */
	public Optional<ToolExecutionResult<Part>> executeToolCall(
			FunctionCall functionCall,
			List<AiTool<?, ?>> tools) {
		return executeToolCall(functionCall, tools, new ArrayList<>());
	}

	/**
	 * Executes a Gemini {@link FunctionCall} against the registered tools, passing the request-scoped
	 * {@code frontendRpcs} collecting parameter, and packages the result into a Gemini {@link Part}.
	 */
	public Optional<ToolExecutionResult<Part>> executeToolCall(
			FunctionCall functionCall,
			List<AiTool<?, ?>> tools,
			List<AiFunctionCall> frontendRpcs) {
		return executeToolCall(functionCall, tools, null, frontendRpcs);
	}

	/**
	 * Executes a Gemini {@link FunctionCall} against the registered tools, passing the authenticated
	 * {@code userId} and request-scoped {@code frontendRpcs} collecting parameter, and packages the
	 * result into a Gemini {@link Part}.
	 */
	public Optional<ToolExecutionResult<Part>> executeToolCall(
			FunctionCall functionCall,
			List<AiTool<?, ?>> tools,
			Long userId,
			List<AiFunctionCall> frontendRpcs) {
		if (functionCall == null || tools == null || tools.isEmpty()) {
			return Optional.empty();
		}

		String callName = functionCall.name().orElse(null);
		if (callName == null || callName.isBlank()) {
			return Optional.empty();
		}

		String normalizedName = callName.contains(":")
				? callName.substring(callName.lastIndexOf(':') + 1)
				: callName;

		AiTool<?, ?> matchedTool = tools.stream()
				.filter(t -> normalizedName.equalsIgnoreCase(t.getName()))
				.findFirst()
				.orElse(null);

		if (matchedTool == null) {
			log.warn("Gemini requested execution of unknown tool: '{}'", callName);
			return Optional.empty();
		}

		try {
			Map<String, Object> args = functionCall.args().orElse(Map.of());
			Object domainOutput = matchedTool.executeFromMap(args, userId, frontendRpcs);
			Object serializedOutput = (domainOutput != null)
					? objectMapper.convertValue(domainOutput, new TypeReference<Object>() {})
					: "ok";

			String callId = functionCall.id().orElse(null);
			FunctionResponse.Builder responseBuilder = FunctionResponse.builder()
					.name(callName)
					.response(Map.of("result", serializedOutput));

			if (callId != null && !callId.isBlank()) {
				responseBuilder.id(callId);
			}

			Part part = Part.builder()
					.functionResponse(responseBuilder.build())
					.build();

			return Optional.of(new ToolExecutionResult<>(callName, part, domainOutput));
		} catch (Exception e) {
			log.error("Error executing tool '{}' for Gemini: {}", callName, e.getMessage(), e);
			String callId = functionCall.id().orElse(null);
			FunctionResponse.Builder responseBuilder = FunctionResponse.builder()
					.name(callName)
					.response(Map.of("error", e.getMessage() != null ? e.getMessage() : "Execution failed"));
			if (callId != null && !callId.isBlank()) {
				responseBuilder.id(callId);
			}
			Part part = Part.builder()
					.functionResponse(responseBuilder.build())
					.build();
			return Optional.of(new ToolExecutionResult<>(callName, part, null));
		}
	}
}
