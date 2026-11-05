package elec5619_lab07_group02.bookStore.ai.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.openai.models.responses.FunctionTool;
import com.openai.models.responses.ResponseFunctionToolCall;
import com.openai.models.responses.ResponseInputItem;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

class ChatGptToolAdapterTest {

	private ChatGptToolAdapter adapter;
	private DummyTool dummyTool;

	static class DummyInput {
		private String query;
		public DummyInput() {}
		public DummyInput(String query) { this.query = query; }
		public String getQuery() { return query; }
		public void setQuery(String query) { this.query = query; }
	}

	static class DummyTool extends AiTool<DummyInput, String> {
		@Override
		public String getName() {
			return "dummy_tool";
		}

		@Override
		public String getDescription() {
			return "A dummy test tool";
		}

		@Override
		public Map<String, Object> getParameterSchema() {
			return Map.of(
					"type", "object",
					"properties", Map.of("query", Map.of("type", "string")),
					"required", List.of("query")
			);
		}

		@Override
		public Class<DummyInput> getInputType() {
			return DummyInput.class;
		}

		@Override
		public String execute(DummyInput input, List<AiFunctionCall> frontendRpcs) {
			return "Processed: " + (input != null ? input.getQuery() : null);
		}
	}

	@BeforeEach
	void setUp() {
		adapter = new ChatGptToolAdapter();
		dummyTool = new DummyTool();
	}

	@Test
	void malformedToolArgumentsReturnStructuredErrorWithOriginalCallId() {
		var call = ResponseFunctionToolCall.builder().callId("call_bad").name("dummy_tool").arguments("invalid json").build();
		var result = adapter.executeToolCall(call, List.of(dummyTool)).orElseThrow();
		var response = result.vendorResponseItem().functionCallOutput().orElseThrow();
		assertThat(response.callId()).contains("call_bad");
		assertThat(response.output().asString()).contains("error", "Failed to parse tool arguments");
	}

	@Test
	void missingOrInvalidToolDeclarationIsSkipped() {
		assertThat(adapter.toOpenAiTool(null)).isEmpty();
		var invalid = org.mockito.Mockito.mock(AiTool.class);
		org.mockito.Mockito.when(invalid.getName()).thenReturn("broken");
		org.mockito.Mockito.when(invalid.getParameterSchema()).thenThrow(new IllegalStateException("Invalid schema"));
		assertThat(adapter.toOpenAiTool(invalid)).isEmpty();
	}

	@Test
	void adaptsToolDeclarationSuccessfully() {
		Optional<FunctionTool> toolOpt = adapter.toOpenAiTool(dummyTool);

		assertThat(toolOpt).isPresent();
		FunctionTool functionTool = toolOpt.get();
		assertThat(functionTool.name()).isEqualTo("dummy_tool");
		assertThat(functionTool.description()).contains("A dummy test tool");
	}

	@Test
	void executesToolCallSuccessfully() {
		ResponseFunctionToolCall toolCall = ResponseFunctionToolCall.builder()
				.callId("call_abc_456")
				.name("dummy_tool")
				.arguments("{\"query\":\"hello openai\"}")
				.build();

		Optional<ToolExecutionResult<ResponseInputItem>> resultOpt = adapter.executeToolCall(toolCall, List.of(dummyTool));

		assertThat(resultOpt).isPresent();
		ToolExecutionResult<ResponseInputItem> result = resultOpt.get();
		assertThat(result.toolName()).isEqualTo("dummy_tool");
		assertThat(result.domainOutput()).isEqualTo("Processed: hello openai");
		assertThat(result.vendorResponseItem().functionCallOutput()).isPresent();
		assertThat(result.vendorResponseItem().functionCallOutput().get().callId()).contains("call_abc_456");
	}

	@Test
	void returnsEmptyOnUnknownTool() {
		ResponseFunctionToolCall unknownCall = ResponseFunctionToolCall.builder()
				.callId("call_unknown")
				.name("non_existent_tool")
				.arguments("{}")
				.build();

		Optional<ToolExecutionResult<ResponseInputItem>> resultOpt = adapter.executeToolCall(unknownCall, List.of(dummyTool));
		assertThat(resultOpt).isEmpty();
	}

	@Test
	void passesUserIdToToolExecution() {
		UserScopedTool userTool = new UserScopedTool();
		ResponseFunctionToolCall toolCall = ResponseFunctionToolCall.builder()
				.callId("call_user_openai")
				.name("user_tool")
				.arguments("{\"query\":\"test openai\"}")
				.build();

		List<AiFunctionCall> frontendRpcs = new java.util.ArrayList<>();
		Optional<ToolExecutionResult<ResponseInputItem>> result = adapter.executeToolCall(
				toolCall, List.of(userTool), 42L, frontendRpcs);

		assertThat(result).isPresent();
		assertThat(result.get().domainOutput()).isEqualTo("User: 42, query: test openai");
	}

	record InstantContainer(Instant timestamp, String message) {}

	static class InstantTool extends AiTool<DummyInput, InstantContainer> {
		@Override
		public String getName() { return "instant_tool"; }
		@Override
		public String getDescription() { return "Tool returning Instant"; }
		@Override
		public Map<String, Object> getParameterSchema() { return Map.of(); }
		@Override
		public Class<DummyInput> getInputType() { return DummyInput.class; }
		@Override
		public InstantContainer execute(DummyInput input, Long userId, List<AiFunctionCall> frontendRpcs) {
			return new InstantContainer(Instant.parse("2026-10-27T17:00:00Z"), "success");
		}
	}

	@Test
	void executesToolCallWithJavaTimeTypesSuccessfully() {
		InstantTool instantTool = new InstantTool();
		ResponseFunctionToolCall toolCall = ResponseFunctionToolCall.builder()
				.callId("call_time_openai")
				.name("instant_tool")
				.arguments("{}")
				.build();

		Optional<ToolExecutionResult<ResponseInputItem>> resultOpt = adapter.executeToolCall(toolCall, List.of(instantTool));

		assertThat(resultOpt).isPresent();
		assertThat(resultOpt.get().domainOutput()).isInstanceOf(InstantContainer.class);
	}

	static class UserScopedTool extends AiTool<DummyInput, String> {
		@Override
		public String getName() { return "user_tool"; }
		@Override
		public String getDescription() { return "User tool"; }
		@Override
		public Map<String, Object> getParameterSchema() { return Map.of(); }
		@Override
		public Class<DummyInput> getInputType() { return DummyInput.class; }
		@Override
		public String execute(DummyInput input, Long userId, List<AiFunctionCall> frontendRpcs) {
			return "User: " + userId + ", query: " + (input != null ? input.getQuery() : null);
		}
	}
}
