package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;

/**
 * Abstract tool class representing a model-agnostic tool/capability that an LLM can invoke.
 *
 * @param <I> Input argument type for the tool
 * @param <O> Output result type produced by the tool
 */
public abstract class AiTool<I, O> {

	private final ObjectMapper objectMapper;

	public static ObjectMapper createDefaultObjectMapper() {
		ObjectMapper mapper = new ObjectMapper();
		mapper.registerModule(new JavaTimeModule());
		mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
		return mapper;
	}

	protected AiTool() {
		this(createDefaultObjectMapper());
	}

	protected AiTool(ObjectMapper objectMapper) {
		this.objectMapper = (objectMapper != null) ? objectMapper : createDefaultObjectMapper();
	}

	/**
	 * Unique name/identifier for the tool (e.g. "find_books_by_tags").
	 */
	public abstract String getName();

	/**
	 * Natural language description of what the tool does and when the model should invoke it.
	 */
	public abstract String getDescription();

	/**
	 * JSON schema definition describing the parameters expected by this tool.
	 */
	public abstract Map<String, Object> getParameterSchema();

	/**
	 * The domain input type class for deserializing parameters.
	 */
	public abstract Class<I> getInputType();

	/**
	 * Executes the tool with strongly-typed domain input and a request-scoped list of frontend RPCs.
	 *
	 * @param input        tool parameters
	 * @param frontendRpcs collecting list for tools that emit frontend function calls (e.g. UI card rendering)
	 * @return tool execution result returned to the model (or {@code null} for {@link Void} tools)
	 */
	public O execute(I input, List<AiFunctionCall> frontendRpcs) {
		return execute(input, null, frontendRpcs);
	}

	/**
	 * Executes the tool with strongly-typed domain input, authenticated user ID, and a request-scoped list of frontend RPCs.
	 *
	 * @param input        tool parameters
	 * @param userId       authenticated user ID (or {@code null} if unauthenticated/public)
	 * @param frontendRpcs collecting list for tools that emit frontend function calls (e.g. UI card rendering)
	 * @return tool execution result returned to the model (or {@code null} for {@link Void} tools)
	 */
	public O execute(I input, Long userId, List<AiFunctionCall> frontendRpcs) {
		return execute(input, frontendRpcs);
	}

	/**
	 * Convenience overload for standalone execution or unit tests without a shared frontend RPC list.
	 */
	public final O execute(I input) {
		return execute(input, new ArrayList<>());
	}

	/**
	 * Deserializes raw JSON string arguments into {@link I} and executes the tool.
	 */
	public O executeFromJson(String jsonArgs, List<AiFunctionCall> frontendRpcs) {
		return executeFromJson(jsonArgs, null, frontendRpcs);
	}

	public O executeFromJson(String jsonArgs, Long userId, List<AiFunctionCall> frontendRpcs) {
		try {
			I input;
			if (jsonArgs == null || jsonArgs.isBlank() || "{}".equals(jsonArgs.trim())) {
				input = objectMapper.readValue("{}", getInputType());
			} else {
				input = objectMapper.readValue(jsonArgs, getInputType());
			}
			return execute(input, userId, frontendRpcs != null ? frontendRpcs : new ArrayList<>());
		} catch (Exception e) {
			throw new IllegalArgumentException("Failed to parse tool arguments for " + getName() + ": " + e.getMessage(), e);
		}
	}

	public O executeFromJson(String jsonArgs) {
		return executeFromJson(jsonArgs, new ArrayList<>());
	}

	/**
	 * Deserializes argument map into {@link I} and executes the tool.
	 */
	public O executeFromMap(Map<String, Object> argsMap, List<AiFunctionCall> frontendRpcs) {
		return executeFromMap(argsMap, null, frontendRpcs);
	}

	public O executeFromMap(Map<String, Object> argsMap, Long userId, List<AiFunctionCall> frontendRpcs) {
		try {
			I input = (argsMap == null || argsMap.isEmpty())
					? objectMapper.readValue("{}", getInputType())
					: objectMapper.convertValue(argsMap, getInputType());
			return execute(input, userId, frontendRpcs != null ? frontendRpcs : new ArrayList<>());
		} catch (Exception e) {
			throw new IllegalArgumentException("Failed to convert tool arguments for " + getName() + ": " + e.getMessage(), e);
		}
	}

	public O executeFromMap(Map<String, Object> argsMap) {
		return executeFromMap(argsMap, new ArrayList<>());
	}

	protected ObjectMapper getObjectMapper() {
		return objectMapper;
	}
}
