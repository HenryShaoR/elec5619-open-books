package elec5619_lab07_group02.bookStore.dto.request;

import java.math.BigDecimal;
import java.util.List;

/** expectedRefundAmount is required when confirming, but not for a preview. */
public record BookReturnRequest(List<Long> bookCopyIds, BigDecimal expectedRefundAmount) {}
