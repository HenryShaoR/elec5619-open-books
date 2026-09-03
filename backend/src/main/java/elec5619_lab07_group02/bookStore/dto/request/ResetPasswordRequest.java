package elec5619_lab07_group02.bookStore.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Step 2 of a reset: the emailed code plus the password to replace the old one.
 *
 * <p>The password rules are RegisterRequest's, word for word. A reset is a
 * place a new password is chosen, so the same standard applies — the one spot
 * that must <em>not</em> repeat them is LoginRequest, where an old password
 * made under an older policy still has to get in.
 */
public record ResetPasswordRequest(
		@NotBlank @Email @Size(max = 320) String email,

		@NotBlank String code,

		@NotBlank
		@Size(min = PasswordRules.MIN_LENGTH, max = PasswordRules.MAX_LENGTH)
		@Pattern(regexp = PasswordRules.PATTERN, message = PasswordRules.MESSAGE)
		String password) {
}
