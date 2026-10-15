package elec5619_lab07_group02.bookStore.dto.request;

import java.math.BigDecimal;
import java.util.List;

public record CheckoutRequest(
        List<CheckoutItem> items
) {
    public record CheckoutItem(
            Long editionId,
            boolean isNew,
            int quantity,
            String mode,
            BigDecimal unitPrice
    ) {
    }
}
