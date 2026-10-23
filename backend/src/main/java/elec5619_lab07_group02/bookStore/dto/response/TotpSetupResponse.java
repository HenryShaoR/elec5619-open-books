package elec5619_lab07_group02.bookStore.dto.response;

/**
 * Returned when a user initiates TOTP setup.
 *
 * @param secret      Base32-encoded TOTP secret
 * @param otpauthUrl  Standard otpauth:// URI for generating the QR code on the frontend
 * @param recoveryKey Key the user can save to recover/disable TOTP
 */
public record TotpSetupResponse(String secret, String otpauthUrl, String recoveryKey) {
}

