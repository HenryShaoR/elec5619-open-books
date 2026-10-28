package elec5619_lab07_group02.bookStore.repository;

import java.math.BigDecimal;

/**
 * Aggregated availability of physical copies for one edition. One row per
 * (condition, buy price, rent price, platform/seller) combination.
 */
public interface CopyGroupCount {

	Long getEditionId();

	Boolean getIsNew();

	BigDecimal getBuyPrice();

	BigDecimal getRentPrice();

	Boolean getPlatformUpload();

	Long getAmount();
}
