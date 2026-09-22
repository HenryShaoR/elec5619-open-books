package elec5619_lab07_group02.bookStore.dto.response;

import java.math.BigDecimal;

public record CopyGroupResponse(
		boolean isNew,
		BigDecimal buyPrice,
		BigDecimal rentPrice,
		boolean isPlatformUpload,
		long amount) {
}
