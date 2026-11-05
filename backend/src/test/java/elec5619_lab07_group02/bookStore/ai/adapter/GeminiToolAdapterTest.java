package elec5619_lab07_group02.bookStore.ai.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.genai.types.FunctionCall;
import com.google.genai.types.Part;
import com.google.genai.types.Tool;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

class GeminiToolAdapterTest {

	private GeminiToolAdapter adapter;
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
		adapter = new GeminiToolAdapter();
		dummyTool = new DummyTool();
	}

	@Test
	void invalidToolArgumentsReturnStructuredErrorWithCallId() {
		var call = FunctionCall.builder().id("call_bad").name("dummy_tool").args(Map.of("unknownField", "invalid")).build();
		var result = adapter.executeToolCall(call, List.of(dummyTool)).orElseThrow();
		var response = result.vendorResponseItem().functionResponse().orElseThrow();
		assertThat(response.id()).contains("call_bad");
		assertThat(response.response().orElseThrow()).containsKey("error");
	}

	@Test
	void missingAndInvalidToolDeclarationsAreSkipped() {
		assertThat(adapter.toGeminiTool(List.of()).functionDeclarations()).isEmpty();
		var invalid = org.mockito.Mockito.mock(AiTool.class);
		org.mockito.Mockito.when(invalid.getParameterSchema()).thenThrow(new IllegalStateException("Invalid schema"));
		assertThat(adapter.toGeminiTool(List.of(invalid)).functionDeclarations().orElseThrow()).isEmpty();
	}

	@Test
	void adaptsToolDeclarationSuccessfully() {
		Tool geminiTool = adapter.toGeminiTool(List.of(dummyTool));

		assertThat(geminiTool).isNotNull();
		assertThat(geminiTool.functionDeclarations()).isPresent();
		assertThat(geminiTool.functionDeclarations().get()).hasSize(1);
		assertThat(geminiTool.functionDeclarations().get().get(0).name()).contains("dummy_tool");
		assertThat(geminiTool.functionDeclarations().get().get(0).description()).contains("A dummy test tool");
	}

	@Test
	void executesToolCallSuccessfully() {
		FunctionCall functionCall = FunctionCall.builder()
				.id("call_123")
				.name("dummy_tool")
				.args(Map.of("query", "hello gemini"))
				.build();

		Optional<ToolExecutionResult<Part>> resultOpt = adapter.executeToolCall(functionCall, List.of(dummyTool));

		assertThat(resultOpt).isPresent();
		ToolExecutionResult<Part> result = resultOpt.get();
		assertThat(result.toolName()).isEqualTo("dummy_tool");
		assertThat(result.domainOutput()).isEqualTo("Processed: hello gemini");
		assertThat(result.vendorResponseItem().functionResponse()).isPresent();
		assertThat(result.vendorResponseItem().functionResponse().get().name()).contains("dummy_tool");
		assertThat(result.vendorResponseItem().functionResponse().get().id()).contains("call_123");
	}

	@Test
	void returnsEmptyOnUnknownTool() {
		FunctionCall unknownCall = FunctionCall.builder()
				.name("non_existent_tool")
				.args(Map.of())
				.build();

		Optional<ToolExecutionResult<Part>> resultOpt = adapter.executeToolCall(unknownCall, List.of(dummyTool));
		assertThat(resultOpt).isEmpty();
	}

	@Test
	void passesUserIdToToolExecution() {
		UserScopedTool userTool = new UserScopedTool();
		FunctionCall functionCall = FunctionCall.builder()
				.id("call_user")
				.name("user_tool")
				.args(Map.of("query", "test"))
				.build();

		List<AiFunctionCall> frontendRpcs = new java.util.ArrayList<>();
		Optional<ToolExecutionResult<Part>> result = adapter.executeToolCall(
				functionCall, List.of(userTool), 42L, frontendRpcs);

		assertThat(result).isPresent();
		assertThat(result.get().domainOutput()).isEqualTo("User: 42, query: test");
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
		FunctionCall functionCall = FunctionCall.builder()
				.id("call_time")
				.name("instant_tool")
				.args(Map.of())
				.build();

		Optional<ToolExecutionResult<Part>> resultOpt = adapter.executeToolCall(functionCall, List.of(instantTool));

		assertThat(resultOpt).isPresent();
		assertThat(resultOpt.get().domainOutput()).isInstanceOf(InstantContainer.class);
		assertThat(resultOpt.get().vendorResponseItem().functionResponse()).isPresent();
		Map<String, Object> responseMap = resultOpt.get().vendorResponseItem().functionResponse().get().response().orElse(Map.of());
		assertThat(responseMap).containsKey("result");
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
