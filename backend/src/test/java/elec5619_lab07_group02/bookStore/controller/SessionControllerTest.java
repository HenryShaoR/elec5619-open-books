package elec5619_lab07_group02.bookStore.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import elec5619_lab07_group02.bookStore.dto.request.LoginRequest;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.security.SessionStore;
import elec5619_lab07_group02.bookStore.service.LoginService;
import jakarta.servlet.http.Cookie;

@WebMvcTest(SessionController.class)
@ActiveProfiles("test")
class SessionControllerTest {

	private static final String LOGIN_URL = "/api/auth/login";
	private static final String LOGOUT_URL = "/api/auth/logout";
	private static final String ME_URL = "/api/auth/me";
	private static final String TOKEN = "a-session-token";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private LoginService loginService;

	@MockitoBean
	private SessionStore sessions;

	private static String json(String email, String password) {
		return """
				{"email":"%s","password":"%s"}
				""".formatted(email, password);
	}

	/** The id is normally assigned on insert; sessions are keyed by it. */
	private static User account() {
		User user = new User("alice@example.test", "hash", "salt", "Alice");
		ReflectionTestUtils.setField(user, "id", 7L);
		return user;
	}

	private void givenSessionsAreIssued() {
		when(sessions.create(anyLong())).thenReturn(TOKEN);
		when(sessions.issueCookie(anyString()))
				.thenReturn(ResponseCookie.from(SessionStore.COOKIE_NAME, TOKEN).path("/").build());
	}

	private void givenTheCookieNamesALiveSession() {
		when(sessions.touch(TOKEN)).thenReturn(Optional.of(7L));
		when(sessions.issueCookie(anyString()))
				.thenReturn(ResponseCookie.from(SessionStore.COOKIE_NAME, TOKEN).path("/").build());
	}

	// ---------- POST /api/auth/login ----------

	@Test
	void returnsTheAccountOnASuccessfulSignIn() throws Exception {
		when(loginService.login(any(LoginRequest.class))).thenReturn(account());
		givenSessionsAreIssued();

		mockMvc.perform(post(LOGIN_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "Abc123!@#xyz")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value("alice@example.test"))
				.andExpect(jsonPath("$.username").value("Alice"))
				.andExpect(jsonPath("$.role").value("USER"))
				.andExpect(jsonPath("$.status").value("ACTIVE"));
	}

	@Test
	void opensASessionForTheAccountAndSendsItAsACookie() throws Exception {
		when(loginService.login(any(LoginRequest.class))).thenReturn(account());
		givenSessionsAreIssued();

		mockMvc.perform(post(LOGIN_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "Abc123!@#xyz")))
				.andExpect(status().isOk())
				.andExpect(cookie().value(SessionStore.COOKIE_NAME, TOKEN));

		verify(sessions).create(7L);
	}

	@Test
	void neverLeaksPasswordFieldsInTheResponse() throws Exception {
		when(loginService.login(any(LoginRequest.class))).thenReturn(account());
		givenSessionsAreIssued();

		mockMvc.perform(post(LOGIN_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "Abc123!@#xyz")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.passwordHash").doesNotExist())
				.andExpect(jsonPath("$.passwordSalt").doesNotExist());
	}

	@Test
	void opensNoSessionWhenTheCredentialsAreWrong() throws Exception {
		when(loginService.login(any(LoginRequest.class)))
				.thenThrow(LoginException.invalidCredentials());

		mockMvc.perform(post(LOGIN_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "Wrong123!@#")))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("That email or password is incorrect."));

		verify(sessions, never()).create(anyLong());
	}

	@Test
	void reportsForbiddenForASuspendedAccount() throws Exception {
		when(loginService.login(any(LoginRequest.class)))
				.thenThrow(LoginException.accountSuspended());

		mockMvc.perform(post(LOGIN_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "Abc123!@#xyz")))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.message").value(
						"This account has been suspended. Please contact support."));

		verify(sessions, never()).create(anyLong());
	}

	@Test
	void rejectsAMalformedAddressWithoutCallingTheService() throws Exception {
		mockMvc.perform(post(LOGIN_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("not-an-email", "Abc123!@#xyz")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.email").exists());

		verify(loginService, never()).login(any());
	}

	@Test
	void rejectsAMissingPasswordWithoutCallingTheService() throws Exception {
		mockMvc.perform(post(LOGIN_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"alice@example.test\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.password").exists());

		verify(loginService, never()).login(any());
	}

	@Test
	void acceptsAPasswordThatWouldFailTodaysSignUpRules() throws Exception {
		// Sign-in must not re-apply RegisterRequest's @Pattern: an account made
		// under an older policy still has to be able to get in.
		when(loginService.login(any(LoginRequest.class))).thenReturn(account());
		givenSessionsAreIssued();

		mockMvc.perform(post(LOGIN_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "plainpassword")))
				.andExpect(status().isOk());
	}

	// ---------- GET /api/auth/me ----------

	@Test
	void returnsTheAccountBehindALiveSession() throws Exception {
		givenTheCookieNamesALiveSession();
		when(loginService.requireAccount(7L)).thenReturn(account());

		mockMvc.perform(get(ME_URL).cookie(new Cookie(SessionStore.COOKIE_NAME, TOKEN)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("Alice"));
	}

	@Test
	void renewsTheSessionOnAnOrdinaryRequest() throws Exception {
		givenTheCookieNamesALiveSession();
		when(loginService.requireAccount(7L)).thenReturn(account());

		mockMvc.perform(get(ME_URL).cookie(new Cookie(SessionStore.COOKIE_NAME, TOKEN)))
				.andExpect(status().isOk());

		// The expiry measures idle time, so merely arriving has to reset it.
		verify(sessions).touch(TOKEN);
	}

	@Test
	void reportsUnauthorizedWithoutACookie() throws Exception {
		mockMvc.perform(get(ME_URL))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("You are not signed in."));
	}

	@Test
	void reportsUnauthorizedForAnExpiredSession() throws Exception {
		when(sessions.touch(TOKEN)).thenReturn(Optional.empty());
		when(sessions.clearCookie())
				.thenReturn(ResponseCookie.from(SessionStore.COOKIE_NAME, "").maxAge(0).path("/").build());

		mockMvc.perform(get(ME_URL).cookie(new Cookie(SessionStore.COOKIE_NAME, TOKEN)))
				.andExpect(status().isUnauthorized())
				// The dead cookie goes back cleared rather than riding along.
				.andExpect(cookie().maxAge(SessionStore.COOKIE_NAME, 0));
	}

	// ---------- POST /api/auth/logout ----------

	@Test
	void endsTheSessionAndClearsTheCookie() throws Exception {
		when(sessions.clearCookie())
				.thenReturn(ResponseCookie.from(SessionStore.COOKIE_NAME, "").maxAge(0).path("/").build());

		mockMvc.perform(post(LOGOUT_URL).cookie(new Cookie(SessionStore.COOKIE_NAME, TOKEN)))
				.andExpect(status().isNoContent())
				.andExpect(cookie().maxAge(SessionStore.COOKIE_NAME, 0));

		verify(sessions).destroy(TOKEN);
		// Ending a session must not first push its expiry back out.
		verify(sessions, never()).touch(anyString());
	}

	@Test
	void toleratesLoggingOutWithoutASession() throws Exception {
		when(sessions.clearCookie())
				.thenReturn(ResponseCookie.from(SessionStore.COOKIE_NAME, "").maxAge(0).path("/").build());

		mockMvc.perform(post(LOGOUT_URL)).andExpect(status().isNoContent());

		verify(sessions, never()).destroy(anyString());
	}

	@Test
	void loginMfaIssuesSessionCookieWhenValid() throws Exception {
		User user = account();
		when(loginService.loginWithMfa(any())).thenReturn(user);
		when(sessions.create(7L)).thenReturn(TOKEN);
		when(sessions.issueCookie(TOKEN))
				.thenReturn(ResponseCookie.from(SessionStore.COOKIE_NAME, TOKEN).path("/").build());

		mockMvc.perform(post("/api/auth/login/mfa")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"mfaTicket\":\"test-ticket\",\"totpCode\":\"123456\"}"))
				.andExpect(status().isOk())
				.andExpect(cookie().value(SessionStore.COOKIE_NAME, TOKEN))
				.andExpect(jsonPath("$.email").value("alice@example.test"));
	}
}
