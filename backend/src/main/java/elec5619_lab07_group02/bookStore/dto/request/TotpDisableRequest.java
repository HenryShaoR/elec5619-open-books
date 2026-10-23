package elec5619_lab07_group02.bookStore.dto.request;

/**
 * Request payload to disable TOTP using either the recovery key or a current
 * 6-digit TOTP code.
 */
public record TotpDisableRequest(String recoveryKey, String code) {
}

