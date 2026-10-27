package elec5619_lab07_group02.bookStore.ai.adapter;

/**
 * Result of executing a vendor-specific tool call via an adapter.
 *
 * @param <V> Vendor-specific response item type (e.g. Gemini Part or OpenAI ResponseInputItem)
 * @param toolName Name of the executed tool
 * @param vendorResponseItem Vendor SDK representation to feed back to the LLM
 * @param domainOutput Strongly-typed domain output produced by the tool
 */
public record ToolExecutionResult<V>(
		String toolName,
		V vendorResponseItem,
		Object domainOutput) {
}

