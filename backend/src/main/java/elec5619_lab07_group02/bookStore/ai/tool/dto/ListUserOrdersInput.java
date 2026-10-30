package elec5619_lab07_group02.bookStore.ai.tool.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Empty input parameter object for list_user_orders.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ListUserOrdersInput() {
}

