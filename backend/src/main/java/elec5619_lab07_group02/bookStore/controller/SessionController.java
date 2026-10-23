package elec5619_lab07_group02.bookStore.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.dto.request.LoginRequest;
import elec5619_lab07_group02.bookStore.dto.response.UserResponse;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import elec5619_lab07_group02.bookStore.security.SessionStore;
import elec5619_lab07_group02.bookStore.service.LoginService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/** The three ends of a session: opening one, reading it back, closing it. */
@RestController
@RequestMapping("/api/auth")
public class SessionController {

	private final LoginService loginService;
	private final SessionStore sessions;

	public SessionController(LoginService loginService, SessionStore sessions) {
		this.loginService = loginService;
		this.sessions = sessions;
	}

	/** Exchanges email and password for a session cookie. */
	@PostMapping("/login")
	public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest request) {
		User user = loginService.login(request);
		String token = sessions.create(user.getId());

		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, sessions.issueCookie(token).toString())
				.body(UserResponse.from(user));
	}

	/** Exchanges an MFA ticket and TOTP code (or recovery key) for a session cookie. */
	@PostMapping("/login/mfa")
	public ResponseEntity<UserResponse> loginMfa(
			@Valid @RequestBody elec5619_lab07_group02.bookStore.dto.request.MfaLoginRequest request) {
		User user = loginService.loginWithMfa(request);
		String token = sessions.create(user.getId());

		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, sessions.issueCookie(token).toString())
				.body(UserResponse.from(user));
	}

	/**
	 * The account behind the caller's session.
	 *
	 * <p>The cookie is HttpOnly, so the browser cannot read who it belongs to.
	 * This is how the app finds out after a reload — and how it learns that a
	 * session has since expired.
	 */
	@GetMapping("/me")
	public ResponseEntity<UserResponse> me(HttpServletRequest request) {
		Long userId = (Long) request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
		if (userId == null) {
			throw LoginException.notSignedIn();
		}

		return ResponseEntity.ok(UserResponse.from(loginService.requireAccount(userId)));
	}

	/** Ends the session in Redis, then tells the browser to drop the cookie. */
	@PostMapping("/logout")
	public ResponseEntity<Void> logout(HttpServletRequest request) {
		SessionStore.readCookie(request).ifPresent(sessions::destroy);

		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, sessions.clearCookie().toString())
				.build();
	}
}
