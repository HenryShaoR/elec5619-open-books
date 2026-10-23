package elec5619_lab07_group02.bookStore.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Sign-in credentials.
 *
 * <p>The password deliberately carries no {@code @Pattern} or minimum
 * {@code @Size}: those rules on RegisterRequest describe what a <em>new</em>
 * password must look like. Repeating them here would lock out accounts made
 * under an older policy, and would answer a wrong password with "malformed"
 * instead of the one uniform failure LoginService returns.
 */
public record LoginRequest(
		@NotBlank @Email @Size(max = 320) String email,

		@NotBlank String password,

		String totpCode,

		String recoveryKey) {

	public LoginRequest(String email, String password) {
		this(email, password, null, null);
	}
}
