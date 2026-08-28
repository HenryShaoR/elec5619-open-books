package elec5619_lab07_group02.bookStore.auth;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.auth.dto.LoginRequest;
import elec5619_lab07_group02.bookStore.auth.dto.UserResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth/login")
public class LoginController {

	private final LoginService loginService;

	public LoginController(LoginService loginService) {
		this.loginService = loginService;
	}

	/** Exchanges email and password for the account behind them. */
	@PostMapping
	public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest request) {
		User user = loginService.login(request);
		return ResponseEntity.ok(UserResponse.from(user));
	}
}
