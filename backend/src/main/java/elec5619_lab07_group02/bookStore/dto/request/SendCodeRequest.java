package elec5619_lab07_group02.bookStore.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Step 1 of registration: ask for a code to be emailed. */
public record SendCodeRequest(
		@NotBlank @Email @Size(max = 320) String email) {
}
