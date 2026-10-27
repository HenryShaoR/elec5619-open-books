package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Abstract tool class representing a model-agnostic tool/capability that an LLM can invoke.
 *
 * @param <I> Input argument type for the tool
 * @param <O> Output result type produced by the tool
 */
public abstract class AiTool<I, O> {

	private final ObjectMapper objectMapper;

	protected AiTool() {
		this(new ObjectMapper());
	}

	protected AiTool(ObjectMapper objectMapper) {
		this.objectMapper = (objectMapper != null) ? objectMapper : new ObjectMapper();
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
	 * Executes the tool with strongly-typed domain input.
	 *
	 * @param input tool parameters
	 * @return tool execution result
	 */
	public abstract O execute(I input);

	/**
	 * Deserializes raw JSON string arguments into {@link I} and executes the tool.
	 */
	public O executeFromJson(String jsonArgs) {
		try {
			I input;
			if (jsonArgs == null || jsonArgs.isBlank() || "{}".equals(jsonArgs.trim())) {
				input = objectMapper.readValue("{}", getInputType());
			} else {
				input = objectMapper.readValue(jsonArgs, getInputType());
			}
			return execute(input);
		} catch (Exception e) {
			throw new IllegalArgumentException("Failed to parse tool arguments for " + getName() + ": " + e.getMessage(), e);
		}
	}

	/**
	 * Deserializes argument map into {@link I} and executes the tool.
	 */
	public O executeFromMap(Map<String, Object> argsMap) {
		try {
			I input = (argsMap == null || argsMap.isEmpty())
					? objectMapper.readValue("{}", getInputType())
					: objectMapper.convertValue(argsMap, getInputType());
			return execute(input);
		} catch (Exception e) {
			throw new IllegalArgumentException("Failed to convert tool arguments for " + getName() + ": " + e.getMessage(), e);
		}
	}

	protected ObjectMapper getObjectMapper() {
		return objectMapper;
	}
}

