package elec5619_lab07_group02.bookStore.ai.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.adapter.OpenRouterToolAdapter.OpenRouterFunctionCall;
import elec5619_lab07_group02.bookStore.ai.adapter.OpenRouterToolAdapter.OpenRouterToolCall;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;

class OpenRouterToolAdapterTest {

	private OpenRouterToolAdapter adapter;

	@BeforeEach
	void setUp() {
		adapter = new OpenRouterToolAdapter();
	}

	@Test
	void adaptsToolToOpenRouterToolSchema() {
		AiTool<?, ?> mockTool = mock(AiTool.class);
		when(mockTool.getName()).thenReturn("list_user_orders");
		when(mockTool.getDescription()).thenReturn("List recent user orders");
		when(mockTool.getParameterSchema()).thenReturn(Map.of("type", "object", "properties", Map.of()));

		Optional<Map<String, Object>> result = adapter.toOpenRouterTool(mockTool);

		assertThat(result).isPresent();
		Map<String, Object> toolMap = result.get();
		assertThat(toolMap.get("type")).isEqualTo("function");

		@SuppressWarnings("unchecked")
		Map<String, Object> function = (Map<String, Object>) toolMap.get("function");
		assertThat(function.get("name")).isEqualTo("list_user_orders");
		assertThat(function.get("description")).isEqualTo("List recent user orders");
		assertThat(function.get("parameters")).isNotNull();
	}

	@Test
	void executesToolCallSuccessfullyAndNormalizesName() {
		AiTool<?, ?> mockTool = mock(AiTool.class);
		when(mockTool.getName()).thenReturn("get_order_books");
		when(mockTool.executeFromJson(any(), any(), any())).thenReturn(List.of("Book A"));

		OpenRouterToolCall call = new OpenRouterToolCall(
				"call_abc123",
				"function",
				new OpenRouterFunctionCall("default:get_order_books", "{\"orderId\":5}"));

		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		Optional<ToolExecutionResult<Map<String, Object>>> result =
				adapter.executeToolCall(call, List.of(mockTool), 42L, frontendRpcs);

		assertThat(result).isPresent();
		ToolExecutionResult<Map<String, Object>> execResult = result.get();
		assertThat(execResult.toolName()).isEqualTo("default:get_order_books");
		assertThat(execResult.domainOutput()).isEqualTo(List.of("Book A"));

		Map<String, Object> toolMessage = execResult.vendorResponseItem();
		assertThat(toolMessage.get("role")).isEqualTo("tool");
		assertThat(toolMessage.get("tool_call_id")).isEqualTo("call_abc123");
		assertThat(toolMessage.get("name")).isEqualTo("default:get_order_books");
		assertThat(toolMessage.get("content").toString()).contains("Book A");
	}

	@Test
	void handlesExecutionExceptionGracefully() {
		AiTool<?, ?> mockTool = mock(AiTool.class);
		when(mockTool.getName()).thenReturn("test_tool");
		when(mockTool.executeFromJson(any(), any(), any())).thenThrow(new IllegalArgumentException("Invalid argument"));

		OpenRouterToolCall call = new OpenRouterToolCall(
				"call_err",
				"function",
				new OpenRouterFunctionCall("test_tool", "{}"));

		Optional<ToolExecutionResult<Map<String, Object>>> result =
				adapter.executeToolCall(call, List.of(mockTool));

		assertThat(result).isPresent();
		Map<String, Object> toolMessage = result.get().vendorResponseItem();
		assertThat(toolMessage.get("role")).isEqualTo("tool");
		assertThat(toolMessage.get("tool_call_id")).isEqualTo("call_err");
		assertThat(toolMessage.get("content").toString()).contains("Invalid argument");
	}
}

