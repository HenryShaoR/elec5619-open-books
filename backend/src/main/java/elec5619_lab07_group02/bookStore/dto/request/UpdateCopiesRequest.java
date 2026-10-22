package elec5619_lab07_group02.bookStore.dto.request;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;

public record UpdateCopiesRequest(
		@NotEmpty(message = "At least one copy ID must be provided")
		List<Long> copyIds,
		Boolean isNew,
		@DecimalMin(value = "0.0", message = "Price cannot be negative")
		@Digits(integer = 8, fraction = 2)
		BigDecimal buyPrice,
		@DecimalMin(value = "0.0", message = "Rent price cannot be negative")
		@Digits(integer = 8, fraction = 2)
		BigDecimal rentPrice,
		Boolean canBorrow,
		String status
) {
	public UpdateCopiesRequest(List<Long> copyIds, Boolean isNew, BigDecimal buyPrice, BigDecimal rentPrice, Boolean canBorrow) {
		this(copyIds, isNew, buyPrice, rentPrice, canBorrow, null);
	}
}

