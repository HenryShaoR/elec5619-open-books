package elec5619_lab07_group02.bookStore.ai.tool.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Input parameter object for get_order_books.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GetOrderBooksInput(Long orderId) {
}

