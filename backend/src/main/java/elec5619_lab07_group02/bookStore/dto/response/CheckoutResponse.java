package elec5619_lab07_group02.bookStore.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CheckoutResponse(Long orderId, BigDecimal totalAmount, String orderStatus,
        String paymentStatus, String checkoutUrl, String currency, long subtotalCents,
        long shippingCents, long taxCents, long totalCents, Instant expiresAt,
        List<PurchaseHistoryResponse> books) {}
