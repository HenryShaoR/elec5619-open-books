package elec5619_lab07_group02.bookStore.ai.tool;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import elec5619_lab07_group02.bookStore.ai.tool.dto.OrderSummaryDto;
import elec5619_lab07_group02.bookStore.service.PurchaseService;
import elec5619_lab07_group02.bookStore.util.ExpiringStore;

/**
 * Short-lived (1-minute TTL) cache for order summaries in Redis via {@link ExpiringStore}
 * with transparent fallback to {@link PurchaseService}.
 */
@Component
public class OrderToolCache extends AiEntityToolCache<OrderSummaryDto> {

	private static final Logger log = LoggerFactory.getLogger(OrderToolCache.class);
	public static final String KEY_PREFIX = "ai:order-tool:";

	private final PurchaseService purchaseService;

	@Autowired
	public OrderToolCache(ExpiringStore store, PurchaseService purchaseService, ObjectMapper objectMapper) {
		super(store, objectMapper, OrderSummaryDto.class, KEY_PREFIX, OrderSummaryDto::orderId);
		this.purchaseService = purchaseService;
	}

	public OrderToolCache(ExpiringStore store, PurchaseService purchaseService) {
		this(store, purchaseService, AiTool.createDefaultObjectMapper());
	}

	@Override
	protected Optional<OrderSummaryDto> loadFallback(Long userId, Long orderId) {
		if (purchaseService == null || userId == null || orderId == null) {
			return Optional.empty();
		}
		try {
			var orderOpt = purchaseService.findOrderById(orderId);
			if (orderOpt.isPresent()) {
				var order = orderOpt.get();
				// Verify buyer ownership through purchase history check
				var userOrders = purchaseService.getPurchaseOrders(userId);
				boolean ownsOrder = userOrders.stream().anyMatch(o -> o.orderId().equals(orderId));
				if (ownsOrder) {
					return Optional.of(new OrderSummaryDto(
							order.orderId(),
							order.orderDate(),
							order.orderStatus(),
							order.totalAmount(),
							order.books() != null ? order.books().size() : 0));
				}
			}
		} catch (Exception e) {
			log.debug("PurchaseService lookup failed for user {} order {}: {}", userId, orderId, e.getMessage());
		}
		return Optional.empty();
	}
}
