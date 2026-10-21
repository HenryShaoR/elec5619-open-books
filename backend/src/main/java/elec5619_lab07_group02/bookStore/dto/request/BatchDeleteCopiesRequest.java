package elec5619_lab07_group02.bookStore.dto.request;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;

public record BatchDeleteCopiesRequest(
		@NotEmpty(message = "At least one copy ID must be provided")
		List<Long> copyIds
) {}

