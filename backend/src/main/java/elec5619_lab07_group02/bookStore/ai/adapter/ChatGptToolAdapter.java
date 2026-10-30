package elec5619_lab07_group02.bookStore.ai.adapter;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.openai.core.JsonValue;
import com.openai.models.responses.FunctionTool;
import com.openai.models.responses.ResponseFunctionToolCall;
import com.openai.models.responses.ResponseInputItem;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

/**
 * Concrete adapter for OpenAI ChatGPT models.
 *
 * <p>Translates abstract {@link AiTool} definitions into {@link com.openai.models.responses.FunctionTool}
 * and executes incoming OpenAI {@link ResponseFunctionToolCall} invocations against registered tools,
 * returning an OpenAI {@link ResponseInputItem} representing the function call output.
 */
@Component
public class ChatGptToolAdapter extends AiToolAdapter<ResponseFunctionToolCall, ResponseInputItem> {

	private static final Logger log = LoggerFactory.getLogger(ChatGptToolAdapter.class);

	public ChatGptToolAdapter() {
		this(AiTool.createDefaultObjectMapper());
	}

	@Autowired
	public ChatGptToolAdapter(ObjectMapper objectMapper) {
		super(objectMapper);
	}

	/**
	 * Adapts an abstract {@link AiTool} to an OpenAI {@link FunctionTool}.
	 */
	public Optional<FunctionTool> toOpenAiTool(AiTool<?, ?> tool) {
		if (tool == null) {
			return Optional.empty();
		}

		try {
			FunctionTool.Parameters.Builder paramsBuilder = FunctionTool.Parameters.builder();
			Map<String, Object> schema = tool.getParameterSchema();
			if (schema != null) {
				for (Map.Entry<String, Object> entry : schema.entrySet()) {
					paramsBuilder.putAdditionalProperty(entry.getKey(), JsonValue.from(entry.getValue()));
				}
			}

			FunctionTool functionTool = FunctionTool.builder()
					.name(tool.getName())
					.description(tool.getDescription())
					.parameters(paramsBuilder.build())
					.strict(false)
					.build();

			return Optional.of(functionTool);
		} catch (Exception e) {
			log.warn("Failed to adapt tool '{}' to OpenAI FunctionTool: {}", tool.getName(), e.getMessage());
			return Optional.empty();
		}
	}

	@Override
	protected String extractCallName(ResponseFunctionToolCall toolCall) {
		return (toolCall != null) ? toolCall.name() : null;
	}

	@Override
	protected Object invokeTool(
			AiTool<?, ?> tool,
			ResponseFunctionToolCall toolCall,
			Long userId,
			List<AiFunctionCall> frontendRpcs) throws Exception {
		String argsJson = toolCall.arguments();
		return tool.executeFromJson(argsJson, userId, frontendRpcs);
	}

	@Override
	protected ResponseInputItem buildSuccessResponse(
			String callName,
			ResponseFunctionToolCall toolCall,
			Object domainOutput) throws Exception {
		String outputJson = objectMapper.writeValueAsString(Map.of("result", domainOutput != null ? domainOutput : "ok"));

		return ResponseInputItem.ofFunctionCallOutput(
				ResponseInputItem.FunctionCallOutput.builder()
						.callId(toolCall.callId())
						.output(outputJson)
						.build());
	}

	@Override
	protected ResponseInputItem buildErrorResponse(
			String callName,
			ResponseFunctionToolCall toolCall,
			Exception exception) {
		String errorJson;
		try {
			errorJson = objectMapper.writeValueAsString(Map.of("error", exception.getMessage() != null ? exception.getMessage() : "Execution failed"));
		} catch (Exception ex) {
			errorJson = "{\"error\":\"Execution failed\"}";
		}

		return ResponseInputItem.ofFunctionCallOutput(
				ResponseInputItem.FunctionCallOutput.builder()
						.callId(toolCall.callId())
						.output(errorJson)
						.build());
	}
}
