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
 * and executes incoming Gemini {@link FunctionCall} invocations against registered tools,
 * returning a Gemini {@link Part} with {@link FunctionResponse}.
 */
@Component
public class GeminiToolAdapter extends AiToolAdapter<FunctionCall, Part> {

	private static final Logger log = LoggerFactory.getLogger(GeminiToolAdapter.class);

	public GeminiToolAdapter() {
		this(AiTool.createDefaultObjectMapper());
	}

	@Autowired
	public GeminiToolAdapter(ObjectMapper objectMapper) {
		super(objectMapper);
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

	@Override
	protected String extractCallName(FunctionCall functionCall) {
		return (functionCall != null) ? functionCall.name().orElse(null) : null;
	}

	@Override
	protected Object invokeTool(
			AiTool<?, ?> tool,
			FunctionCall functionCall,
			Long userId,
			List<AiFunctionCall> frontendRpcs) throws Exception {
		Map<String, Object> args = functionCall.args().orElse(Map.of());
		return tool.executeFromMap(args, userId, frontendRpcs);
	}

	@Override
	protected Part buildSuccessResponse(
			String callName,
			FunctionCall functionCall,
			Object domainOutput) throws Exception {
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

		return Part.builder()
				.functionResponse(responseBuilder.build())
				.build();
	}

	@Override
	protected Part buildErrorResponse(
			String callName,
			FunctionCall functionCall,
			Exception exception) {
		String callId = functionCall.id().orElse(null);
		FunctionResponse.Builder responseBuilder = FunctionResponse.builder()
				.name(callName)
				.response(Map.of("error", exception.getMessage() != null ? exception.getMessage() : "Execution failed"));

		if (callId != null && !callId.isBlank()) {
			responseBuilder.id(callId);
		}

		return Part.builder()
				.functionResponse(responseBuilder.build())
				.build();
	}
}
