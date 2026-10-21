package elec5619_lab07_group02.bookStore.sell;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** One second-hand physical copy offered by the signed-in seller. */
public record SellCreateRequest(
		@NotBlank String isbn,
		@NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal price,
		boolean isNew) {
}
