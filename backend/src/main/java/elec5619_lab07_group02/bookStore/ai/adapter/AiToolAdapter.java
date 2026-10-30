package elec5619_lab07_group02.bookStore.ai.adapter;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

/**
 * Generic base adapter for translating model function call requests to domain {@link AiTool}
 * executions and formatting vendor-specific response items.
 *
 * <p>Implements the Template Method pattern: centralizes tool lookup by normalized name,
 * user authentication passing, frontend RPC propagation, and unified exception handling.
 *
 * @param <TCall> the vendor-specific tool call representation
 * @param <TResp> the vendor-specific response/message item
 */
public abstract class AiToolAdapter<TCall, TResp> {

	private static final Logger log = LoggerFactory.getLogger(AiToolAdapter.class);

	protected final ObjectMapper objectMapper;

	protected AiToolAdapter(ObjectMapper objectMapper) {
		this.objectMapper = (objectMapper != null) ? objectMapper : AiTool.createDefaultObjectMapper();
	}

	/**
	 * Extracts the raw function/tool name from vendor-specific call.
	 */
	protected abstract String extractCallName(TCall toolCall);

	/**
	 * Invokes the matched tool with raw parameters from the call.
	 */
	protected abstract Object invokeTool(
			AiTool<?, ?> tool,
			TCall toolCall,
			Long userId,
			List<AiFunctionCall> frontendRpcs) throws Exception;

	/**
	 * Constructs a vendor-specific tool result item upon successful domain tool execution.
	 */
	protected abstract TResp buildSuccessResponse(
			String callName,
			TCall toolCall,
			Object domainOutput) throws Exception;

	/**
	 * Constructs a vendor-specific tool result item containing an error representation.
	 */
	protected abstract TResp buildErrorResponse(
			String callName,
			TCall toolCall,
			Exception exception);

	public Optional<ToolExecutionResult<TResp>> executeToolCall(
			TCall toolCall,
			List<AiTool<?, ?>> tools) {
		return executeToolCall(toolCall, tools, null, new ArrayList<>());
	}

	public Optional<ToolExecutionResult<TResp>> executeToolCall(
			TCall toolCall,
			List<AiTool<?, ?>> tools,
			List<AiFunctionCall> frontendRpcs) {
		return executeToolCall(toolCall, tools, null, frontendRpcs);
	}

	public Optional<ToolExecutionResult<TResp>> executeToolCall(
			TCall toolCall,
			List<AiTool<?, ?>> tools,
			Long userId,
			List<AiFunctionCall> frontendRpcs) {
		if (toolCall == null || tools == null || tools.isEmpty()) {
			return Optional.empty();
		}

		String callName = extractCallName(toolCall);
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
			log.warn("Model requested execution of unknown tool: '{}'", callName);
			return Optional.empty();
		}

		try {
			Object domainOutput = invokeTool(matchedTool, toolCall, userId, frontendRpcs);
			TResp responseItem = buildSuccessResponse(callName, toolCall, domainOutput);
			return Optional.of(new ToolExecutionResult<>(callName, responseItem, domainOutput));
		} catch (Exception e) {
			log.error("Error executing tool '{}': {}", callName, e.getMessage(), e);
			TResp errorItem = buildErrorResponse(callName, toolCall, e);
			return Optional.of(new ToolExecutionResult<>(callName, errorItem, null));
		}
	}
}

