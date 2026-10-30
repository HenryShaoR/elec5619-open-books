package elec5619_lab07_group02.bookStore.ai.adapter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.adapter.OpenRouterToolAdapter.OpenRouterToolCall;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

/**
 * Concrete tool adapter for OpenRouter models communicating via Chat Completions API.
 *
 * <p>Translates abstract {@link AiTool} definitions into OpenRouter function tool declarations
 * and executes incoming tool calls against registered tools, returning tool response messages.
 */
@Component
public class OpenRouterToolAdapter extends AiToolAdapter<OpenRouterToolCall, Map<String, Object>> {

	private static final Logger log = LoggerFactory.getLogger(OpenRouterToolAdapter.class);

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record OpenRouterFunctionCall(
			@JsonProperty("name") String name,
			@JsonProperty("arguments") String arguments) {}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record OpenRouterToolCall(
			@JsonProperty("id") String id,
			@JsonProperty("type") String type,
			@JsonProperty("function") OpenRouterFunctionCall function) {}

	public OpenRouterToolAdapter() {
		this(AiTool.createDefaultObjectMapper());
	}

	@Autowired
	public OpenRouterToolAdapter(ObjectMapper objectMapper) {
		super(objectMapper);
	}

	/**
	 * Adapts an abstract {@link AiTool} to an OpenRouter Chat Completions tool definition.
	 */
	public Optional<Map<String, Object>> toOpenRouterTool(AiTool<?, ?> tool) {
		if (tool == null) {
			return Optional.empty();
		}

		try {
			Map<String, Object> function = new LinkedHashMap<>();
			function.put("name", tool.getName());
			function.put("description", tool.getDescription());
			function.put("parameters", tool.getParameterSchema() != null ? tool.getParameterSchema() : Map.of("type", "object"));

			Map<String, Object> toolMap = new LinkedHashMap<>();
			toolMap.put("type", "function");
			toolMap.put("function", function);

			return Optional.of(toolMap);
		} catch (Exception e) {
			log.warn("Failed to adapt tool '{}' to OpenRouter tool definition: {}", tool.getName(), e.getMessage());
			return Optional.empty();
		}
	}

	@Override
	protected String extractCallName(OpenRouterToolCall toolCall) {
		return (toolCall != null && toolCall.function() != null) ? toolCall.function().name() : null;
	}

	@Override
	protected Object invokeTool(
			AiTool<?, ?> tool,
			OpenRouterToolCall toolCall,
			Long userId,
			List<AiFunctionCall> frontendRpcs) throws Exception {
		String argsJson = toolCall.function().arguments();
		return tool.executeFromJson(argsJson, userId, frontendRpcs);
	}

	@Override
	protected Map<String, Object> buildSuccessResponse(
			String callName,
			OpenRouterToolCall toolCall,
			Object domainOutput) throws Exception {
		String outputJson = objectMapper.writeValueAsString(Map.of("result", domainOutput != null ? domainOutput : "ok"));
		String toolCallId = (toolCall != null && toolCall.id() != null && !toolCall.id().isBlank()) ? toolCall.id() : "";

		Map<String, Object> toolMessage = new LinkedHashMap<>();
		toolMessage.put("role", "tool");
		toolMessage.put("tool_call_id", toolCallId);
		toolMessage.put("name", callName);
		toolMessage.put("content", outputJson);
		return toolMessage;
	}

	@Override
	protected Map<String, Object> buildErrorResponse(
			String callName,
			OpenRouterToolCall toolCall,
			Exception exception) {
		String errorJson;
		try {
			errorJson = objectMapper.writeValueAsString(Map.of("error", exception.getMessage() != null ? exception.getMessage() : "Execution failed"));
		} catch (Exception ex) {
			errorJson = "{\"error\":\"Execution failed\"}";
		}

		String toolCallId = (toolCall != null && toolCall.id() != null && !toolCall.id().isBlank()) ? toolCall.id() : "";

		Map<String, Object> toolMessage = new LinkedHashMap<>();
		toolMessage.put("role", "tool");
		toolMessage.put("tool_call_id", toolCallId);
		toolMessage.put("name", callName);
		toolMessage.put("content", errorJson);
		return toolMessage;
	}
}
