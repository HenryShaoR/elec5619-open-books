package elec5619_lab07_group02.bookStore.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.dto.request.RegisterRequest;
import elec5619_lab07_group02.bookStore.dto.request.SendCodeRequest;
import elec5619_lab07_group02.bookStore.dto.response.UserResponse;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.service.RegisterService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth/register")
public class RegisterController {

	private final RegisterService registerService;

	public RegisterController(RegisterService registerService) {
		this.registerService = registerService;
	}

	/** Step 1 — email a verification code to the given address. */
	@PostMapping("/code")
	public ResponseEntity<Void> sendCode(@Valid @RequestBody SendCodeRequest request) {
		registerService.sendCode(request.email());
		return ResponseEntity.accepted().build();
	}

	/** Step 2 — verify the code and create the account. */
	@PostMapping
	public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
		User user = registerService.register(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(user));
	}
}
