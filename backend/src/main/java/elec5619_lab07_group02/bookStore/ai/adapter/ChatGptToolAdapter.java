package elec5619_lab07_group02.bookStore.ai.adapter;

import java.util.ArrayList;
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
 * and executes incoming OpenAI {@link ResponseFunctionToolCall} invocations against the registered tools,
 * returning an OpenAI {@link ResponseInputItem} representing the function call output.
 */
@Component
public class ChatGptToolAdapter {

	private static final Logger log = LoggerFactory.getLogger(ChatGptToolAdapter.class);

	private final ObjectMapper objectMapper;

	public ChatGptToolAdapter() {
		this(AiTool.createDefaultObjectMapper());
	}

	@Autowired
	public ChatGptToolAdapter(ObjectMapper objectMapper) {
		this.objectMapper = (objectMapper != null) ? objectMapper : AiTool.createDefaultObjectMapper();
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

	/**
	 * Executes an OpenAI {@link ResponseFunctionToolCall} against registered tools and returns a {@link ResponseInputItem}.
	 */
	public Optional<ToolExecutionResult<ResponseInputItem>> executeToolCall(
			ResponseFunctionToolCall toolCall,
			List<AiTool<?, ?>> tools) {
		return executeToolCall(toolCall, tools, new ArrayList<>());
	}

	/**
	 * Executes an OpenAI {@link ResponseFunctionToolCall} against registered tools, passing the request-scoped
	 * {@code frontendRpcs} collecting parameter, and returns a {@link ResponseInputItem}.
	 */
	public Optional<ToolExecutionResult<ResponseInputItem>> executeToolCall(
			ResponseFunctionToolCall toolCall,
			List<AiTool<?, ?>> tools,
			List<AiFunctionCall> frontendRpcs) {
		return executeToolCall(toolCall, tools, null, frontendRpcs);
	}

	/**
	 * Executes an OpenAI {@link ResponseFunctionToolCall} against registered tools, passing the authenticated
	 * {@code userId} and request-scoped {@code frontendRpcs} collecting parameter, and returns a {@link ResponseInputItem}.
	 */
	public Optional<ToolExecutionResult<ResponseInputItem>> executeToolCall(
			ResponseFunctionToolCall toolCall,
			List<AiTool<?, ?>> tools,
			Long userId,
			List<AiFunctionCall> frontendRpcs) {
		if (toolCall == null || tools == null || tools.isEmpty()) {
			return Optional.empty();
		}

		String callName = toolCall.name();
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
			log.warn("OpenAI requested execution of unknown tool: '{}'", callName);
			return Optional.empty();
		}

		try {
			String argsJson = toolCall.arguments();
			Object domainOutput = matchedTool.executeFromJson(argsJson, userId, frontendRpcs);

			String outputJson = objectMapper.writeValueAsString(Map.of("result", domainOutput != null ? domainOutput : "ok"));

			ResponseInputItem item = ResponseInputItem.ofFunctionCallOutput(
					ResponseInputItem.FunctionCallOutput.builder()
							.callId(toolCall.callId())
							.output(outputJson)
							.build());

			return Optional.of(new ToolExecutionResult<>(callName, item, domainOutput));
		} catch (Exception e) {
			log.error("Error executing tool '{}' for OpenAI: {}", callName, e.getMessage(), e);
			String errorJson;
			try {
				errorJson = objectMapper.writeValueAsString(Map.of("error", e.getMessage() != null ? e.getMessage() : "Execution failed"));
			} catch (Exception ex) {
				errorJson = "{\"error\":\"Execution failed\"}";
			}

			ResponseInputItem item = ResponseInputItem.ofFunctionCallOutput(
					ResponseInputItem.FunctionCallOutput.builder()
							.callId(toolCall.callId())
							.output(errorJson)
							.build());

			return Optional.of(new ToolExecutionResult<>(callName, item, null));
		}
	}
}
