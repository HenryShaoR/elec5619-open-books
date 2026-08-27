package elec5619_lab07_group02.bookStore.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Step 2 of registration: the code plus the details of the new account. */
public record RegisterRequest(
		@NotBlank @Email @Size(max = 320) String email,

		@NotBlank
		@Size(min = 8, max = 128)
		// Four lookaheads require one of each character class, then the body
		// restricts the alphabet to printable ASCII (so no spaces and nothing
		// outside it). RegisterPage checks the same five rules client-side.
		@Pattern(
				regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[!-/:-@\\[-`{-~])[!-~]+$",
				message = "Needs an uppercase letter, a lowercase letter, a number and a symbol")
		String password,

		@NotBlank String code,

		@NotBlank
		@Size(min = 2, max = 100)
		String username) {
}
