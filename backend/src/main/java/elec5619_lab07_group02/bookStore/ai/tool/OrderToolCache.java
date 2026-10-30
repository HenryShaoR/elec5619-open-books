package elec5619_lab07_group02.bookStore.ai.tool;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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
 *
 * <p>Shared between {@link ListUserOrdersTool} (which populates the cache) and
 * {@link DisplayOrderCardsTool} (which retrieves order details by ID to trigger frontend card rendering).
 */
@Component
public class OrderToolCache {

	private static final Logger log = LoggerFactory.getLogger(OrderToolCache.class);
	public static final String KEY_PREFIX = "ai:order-tool:";
	public static final Duration TTL = Duration.ofMinutes(1);

	private final ExpiringStore store;
	private final PurchaseService purchaseService;
	private final ObjectMapper objectMapper;

	@Autowired
	public OrderToolCache(ExpiringStore store, PurchaseService purchaseService, ObjectMapper objectMapper) {
		this.store = store;
		this.purchaseService = purchaseService;
		this.objectMapper = (objectMapper != null) ? objectMapper : AiTool.createDefaultObjectMapper();
	}

	public OrderToolCache(ExpiringStore store, PurchaseService purchaseService) {
		this(store, purchaseService, AiTool.createDefaultObjectMapper());
	}

	public void cacheAll(Long userId, Collection<OrderSummaryDto> orders) {
		if (userId == null || orders == null || orders.isEmpty() || store == null) {
			return;
		}
		for (OrderSummaryDto order : orders) {
			if (order != null && order.orderId() != null) {
				try {
					String json = objectMapper.writeValueAsString(order);
					store.put(buildKey(userId, order.orderId()), json, TTL);
				} catch (Exception e) {
					log.warn("Failed to cache OrderSummaryDto for user {} order ID {}: {}", userId, order.orderId(), e.getMessage());
				}
			}
		}
	}

	public Optional<OrderSummaryDto> resolveById(Long userId, Long orderId) {
		if (userId == null || orderId == null) {
			return Optional.empty();
		}

		if (store != null) {
			try {
				Optional<String> cachedJson = store.get(buildKey(userId, orderId));
				if (cachedJson.isPresent() && !cachedJson.get().isBlank()) {
					OrderSummaryDto cached = objectMapper.readValue(cachedJson.get(), OrderSummaryDto.class);
					return Optional.ofNullable(cached);
				}
			} catch (Exception e) {
				log.debug("Cache read failed for order ID {}, falling back to PurchaseService: {}", orderId, e.getMessage());
			}
		}

		if (purchaseService != null) {
			try {
				var orderOpt = purchaseService.findOrderById(orderId);
				if (orderOpt.isPresent()) {
					var order = orderOpt.get();
					// Verify buyer ownership through purchase history check
					var userOrders = purchaseService.getPurchaseOrders(userId);
					boolean ownsOrder = userOrders.stream().anyMatch(o -> o.orderId().equals(orderId));
					if (ownsOrder) {
						OrderSummaryDto dto = new OrderSummaryDto(
								order.orderId(),
								order.orderDate(),
								order.orderStatus(),
								order.totalAmount(),
								order.books() != null ? order.books().size() : 0);
						cacheAll(userId, List.of(dto));
						return Optional.of(dto);
					}
				}
			} catch (Exception e) {
				log.debug("PurchaseService lookup failed for user {} order {}: {}", userId, orderId, e.getMessage());
			}
		}

		return Optional.empty();
	}

	public List<OrderSummaryDto> resolveByIds(Long userId, List<Long> orderIds) {
		if (userId == null || orderIds == null || orderIds.isEmpty()) {
			return List.of();
		}

		Set<Long> uniqueIds = new LinkedHashSet<>(orderIds);
		List<OrderSummaryDto> results = new ArrayList<>();
		for (Long id : uniqueIds) {
			resolveById(userId, id).ifPresent(results::add);
		}
		return results;
	}

	private String buildKey(Long userId, Long orderId) {
		return KEY_PREFIX + userId + ":" + orderId;
	}
}

