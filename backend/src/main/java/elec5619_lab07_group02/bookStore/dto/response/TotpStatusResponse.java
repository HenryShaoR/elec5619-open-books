package elec5619_lab07_group02.bookStore.dto.response;

import java.time.Instant;

/** Current TOTP status for the signed-in user. */
public record TotpStatusResponse(boolean enabled, Instant updatedAt) {
}

