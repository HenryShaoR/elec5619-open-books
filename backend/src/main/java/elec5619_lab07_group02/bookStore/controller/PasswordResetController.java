package elec5619_lab07_group02.bookStore.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.dto.request.ResetPasswordRequest;
import elec5619_lab07_group02.bookStore.dto.request.SendCodeRequest;
import elec5619_lab07_group02.bookStore.service.PasswordResetService;
import jakarta.validation.Valid;

/** The "Forgot?" flow: ask for a code, then use it to set a new password. */
@RestController
@RequestMapping("/api/auth/password")
public class PasswordResetController {

	private final PasswordResetService passwordResetService;

	public PasswordResetController(PasswordResetService passwordResetService) {
		this.passwordResetService = passwordResetService;
	}

	/**
	 * Step 1 — emails a reset code.
	 *
	 * <p>202 whether or not the address has an account: the response must not
	 * become a way to find out who is registered here.
	 */
	@PostMapping("/code")
	public ResponseEntity<Void> sendCode(@Valid @RequestBody SendCodeRequest request) {
		passwordResetService.sendCode(request.email());
		return ResponseEntity.accepted().build();
	}

	/** Step 2 — sets the new password, then the user signs in with it. */
	@PostMapping("/reset")
	public ResponseEntity<Void> reset(@Valid @RequestBody ResetPasswordRequest request) {
		passwordResetService.reset(request);
		return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
	}
}
