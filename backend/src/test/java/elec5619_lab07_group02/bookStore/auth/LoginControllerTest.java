package elec5619_lab07_group02.bookStore.auth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import elec5619_lab07_group02.bookStore.auth.dto.LoginRequest;

@WebMvcTest(LoginController.class)
@ActiveProfiles("test")
class LoginControllerTest {

	private static final String LOGIN_URL = "/api/auth/login";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private LoginService loginService;

	private static String json(String email, String password) {
		return """
				{"email":"%s","password":"%s"}
				""".formatted(email, password);
	}

	@Test
	void returnsTheAccountOnASuccessfulSignIn() throws Exception {
		when(loginService.login(any(LoginRequest.class)))
				.thenReturn(new User("alice@example.test", "hash", "salt", "Alice"));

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
	void neverLeaksPasswordFieldsInTheResponse() throws Exception {
		when(loginService.login(any(LoginRequest.class)))
				.thenReturn(new User("alice@example.test", "the-hash", "the-salt", "Alice"));

		mockMvc.perform(post(LOGIN_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "Abc123!@#xyz")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.passwordHash").doesNotExist())
				.andExpect(jsonPath("$.passwordSalt").doesNotExist());
	}

	@Test
	void reportsUnauthorizedForBadCredentials() throws Exception {
		when(loginService.login(any(LoginRequest.class)))
				.thenThrow(LoginException.invalidCredentials());

		mockMvc.perform(post(LOGIN_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "Wrong123!@#")))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("That email or password is incorrect."));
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
		when(loginService.login(any(LoginRequest.class)))
				.thenReturn(new User("alice@example.test", "hash", "salt", "Alice"));

		mockMvc.perform(post(LOGIN_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "plainpassword")))
				.andExpect(status().isOk());
	}
}
