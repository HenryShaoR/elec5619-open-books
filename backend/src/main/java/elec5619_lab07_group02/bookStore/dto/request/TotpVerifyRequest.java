package elec5619_lab07_group02.bookStore.dto.request;

import jakarta.validation.constraints.NotBlank;

/** Request payload to verify a 6-digit TOTP code and activate 2FA. */
public record TotpVerifyRequest(@NotBlank String code) {
}

