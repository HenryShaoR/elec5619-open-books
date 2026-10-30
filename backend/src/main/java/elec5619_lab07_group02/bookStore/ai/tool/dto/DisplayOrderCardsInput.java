package elec5619_lab07_group02.bookStore.ai.tool.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Input parameter object for display_order_cards.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DisplayOrderCardsInput(List<Long> orderIds) {
}

