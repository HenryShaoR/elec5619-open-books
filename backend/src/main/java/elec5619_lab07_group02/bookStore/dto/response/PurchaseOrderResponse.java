package elec5619_lab07_group02.bookStore.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PurchaseOrderResponse(
        Long orderId,
        Instant orderDate,
        BigDecimal totalAmount,
        String orderStatus,
        boolean stripeCheckout,
        List<PurchaseHistoryResponse> books
) {
}
