package elec5619_lab07_group02.bookStore.dto.response;

import java.math.BigDecimal;

public record CheckoutResponse(
        Long orderId,
        BigDecimal totalAmount,
        String orderStatus
) {
}
