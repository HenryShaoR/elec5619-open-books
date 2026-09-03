package elec5619_lab07_group02.bookStore.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Step 2 of registration: the code plus the details of the new account. */
public record RegisterRequest(
		@NotBlank @Email @Size(max = 320) String email,

		@NotBlank
		@Size(min = PasswordRules.MIN_LENGTH, max = PasswordRules.MAX_LENGTH)
		@Pattern(regexp = PasswordRules.PATTERN, message = PasswordRules.MESSAGE)
		String password,

		@NotBlank String code,

		@NotBlank
		@Size(min = 2, max = 100)
		String username) {
}
