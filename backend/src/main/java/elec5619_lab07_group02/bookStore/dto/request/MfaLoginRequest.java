package elec5619_lab07_group02.bookStore.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload to complete sign-in using an MFA ticket and either a 6-digit TOTP code
 * or a recovery key, without retaining or re-transmitting the user's password.
 */
public record MfaLoginRequest(
		@NotBlank String mfaTicket,

		String totpCode,

		String recoveryKey) {
}
