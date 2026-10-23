package elec5619_lab07_group02.bookStore.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.dto.request.TotpDisableRequest;
import elec5619_lab07_group02.bookStore.dto.request.TotpVerifyRequest;
import elec5619_lab07_group02.bookStore.dto.response.TotpSetupResponse;
import elec5619_lab07_group02.bookStore.dto.response.TotpStatusResponse;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import elec5619_lab07_group02.bookStore.service.LoginService;
import elec5619_lab07_group02.bookStore.service.TotpService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * Endpoints for viewing, setting up, verifying, and disabling TOTP
 * two-factor authentication for the currently signed-in user.
 */
@RestController
@RequestMapping("/api/auth/totp")
public class TotpController {

	private final TotpService totpService;
	private final LoginService loginService;

	public TotpController(TotpService totpService, LoginService loginService) {
		this.totpService = totpService;
		this.loginService = loginService;
	}

	@GetMapping("/status")
	public ResponseEntity<TotpStatusResponse> status(HttpServletRequest request) {
		long userId = requireSignedInUser(request);
		return ResponseEntity.ok(totpService.getStatus(userId));
	}

	@PostMapping("/setup")
	public ResponseEntity<TotpSetupResponse> setup(HttpServletRequest request) {
		long userId = requireSignedInUser(request);
		return ResponseEntity.ok(totpService.setup(userId));
	}

	@PostMapping("/verify")
	public ResponseEntity<TotpStatusResponse> verify(
			HttpServletRequest request, @Valid @RequestBody TotpVerifyRequest body) {
		long userId = requireSignedInUser(request);
		return ResponseEntity.ok(totpService.verifyAndEnable(userId, body.code()));
	}

	@PostMapping("/disable")
	public ResponseEntity<TotpStatusResponse> disable(
			HttpServletRequest request, @RequestBody(required = false) TotpDisableRequest body) {
		long userId = requireSignedInUser(request);
		return ResponseEntity.ok(totpService.disable(userId, body));
	}

	private long requireSignedInUser(HttpServletRequest request) {
		Long userId = (Long) request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
		if (userId == null) {
			throw LoginException.notSignedIn();
		}
		loginService.requireAccount(userId);
		return userId;
	}
}

