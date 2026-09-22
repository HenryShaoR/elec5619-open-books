package elec5619_lab07_group02.bookStore.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;

public record CopyRequest(
		boolean isNew,
		
		@DecimalMin(value = "0.0", message = "Price cannot be negative")
		@Digits(integer = 8, fraction = 2)
		BigDecimal buyPrice,

		@DecimalMin(value = "0.0", message = "Rent price cannot be negative")
		@Digits(integer = 8, fraction = 2)
		BigDecimal rentPrice,
		
		@Positive(message = "Amount must be positive")
		int amount
) {}
