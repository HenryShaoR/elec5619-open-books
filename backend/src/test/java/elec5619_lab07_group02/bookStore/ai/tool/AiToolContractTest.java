package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.adapter.ChatGptToolAdapter;
import elec5619_lab07_group02.bookStore.ai.tool.dto.*;
import elec5619_lab07_group02.bookStore.service.PurchaseService;

class AiToolContractTest {
    static Stream<Arguments> tools() {
        return Stream.of(
                Arguments.of(new DisplayOrderCardsTool(null), "display_order_cards", "orderIds", DisplayOrderCardsInput.class),
                Arguments.of(new GetOrderBooksTool(null), "get_order_books", "orderId", GetOrderBooksInput.class),
                Arguments.of(new ListUserOrdersTool(null, null), "list_user_orders", null, ListUserOrdersInput.class),
                Arguments.of(new ListUnreturnedBooksTool(null), "list_unreturned_books", null, ListUnreturnedBooksInput.class));
    }

    @ParameterizedTest
    @MethodSource("tools")
    void registeredToolsExposeUsableSchemasAndRejectAnonymousExecution(AiTool<?, ?> tool, String name, String required, Class<?> inputType) {
        assertThat(tool.getName()).isEqualTo(name);
        assertThat(tool.getDescription()).isNotBlank();
        assertThat(tool.getInputType()).isEqualTo(inputType);
        assertThat(tool.getParameterSchema()).containsEntry("type", "object");
        if (required != null) assertThat(tool.getParameterSchema().get("required")).isEqualTo(List.of(required));
        assertThat(new ChatGptToolAdapter().toOpenAiTool(tool)).isPresent();
        Object result = tool.executeFromJson("{}", new ArrayList<>());
        if (result instanceof List<?> list) assertThat(list).isEmpty();
        else assertThat(result).isNull();
    }

    @Test
    void purchaseToolsHandleServiceFailureWithoutLeakingPartialResults() {
        PurchaseService purchases = mock(PurchaseService.class);
        when(purchases.getUnreturnedBooks(7L)).thenThrow(new IllegalStateException("Unavailable"));
        when(purchases.getOrderBooksForUser(7L, 41L)).thenThrow(new IllegalStateException("Unavailable"));
        when(purchases.getPurchaseOrders(7L)).thenThrow(new IllegalStateException("Unavailable"));
        assertThat(new ListUnreturnedBooksTool(purchases).execute(new ListUnreturnedBooksInput(), 7L, new ArrayList<>())).isEmpty();
        assertThat(new GetOrderBooksTool(purchases).execute(new GetOrderBooksInput(41L), 7L, new ArrayList<>())).isEmpty();
        assertThat(new ListUserOrdersTool(purchases, null).execute(new ListUserOrdersInput(), 7L, new ArrayList<>())).isEmpty();
    }

    @Test
    void emptyPurchaseHistoryReturnsNoOrders() {
        PurchaseService purchases = mock(PurchaseService.class);
        when(purchases.getPurchaseOrders(7L)).thenReturn(List.of());
        assertThat(new ListUserOrdersTool(purchases, null).execute(new ListUserOrdersInput(), 7L, new ArrayList<>())).isEmpty();
    }

    public record Input(Integer quantity) {}
    static class EchoTool extends AiTool<Input, Integer> {
        @Override public String getName() { return "echo"; }
        @Override public String getDescription() { return "Echo quantity"; }
        @Override public Map<String, Object> getParameterSchema() { return Map.of("type", "object"); }
        @Override public Class<Input> getInputType() { return Input.class; }
        @Override public Integer execute(Input input, Long userId, List<AiFunctionCall> calls) { return input.quantity(); }
    }

    @Test
    void convenienceOverloadsDeserializeArgumentsAndSupportMissingOptionalValues() {
        EchoTool tool = new EchoTool();
        assertThat(tool.execute(new Input(2))).isEqualTo(2);
        assertThat(tool.executeFromJson("{\"quantity\":3}")).isEqualTo(3);
        assertThat(tool.executeFromMap(Map.of("quantity", 4))).isEqualTo(4);
        assertThat(tool.executeFromMap(Map.of("quantity", 5), new ArrayList<>())).isEqualTo(5);
        assertThat(tool.executeFromJson(null)).isNull();
        assertThat(tool.getObjectMapper()).isNotNull();
    }

    @Test
    void invalidArgumentsProduceNamedErrorsWithOriginalCause() {
        EchoTool tool = new EchoTool();
        assertThatIllegalArgumentException().isThrownBy(() -> tool.executeFromJson("not json"))
                .withMessageContaining("Failed to parse tool arguments for echo").withCauseInstanceOf(Exception.class);
        assertThatIllegalArgumentException().isThrownBy(() -> tool.executeFromMap(Map.of("quantity", "not an integer")))
                .withMessageContaining("Failed to convert tool arguments for echo").withCauseInstanceOf(Exception.class);
    }
}
