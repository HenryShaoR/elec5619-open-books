package elec5619_lab07_group02.bookStore.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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

import elec5619_lab07_group02.bookStore.dto.request.ResetPasswordRequest;
import elec5619_lab07_group02.bookStore.exception.PasswordResetException;
import elec5619_lab07_group02.bookStore.security.SessionStore;
import elec5619_lab07_group02.bookStore.service.PasswordResetService;

@WebMvcTest(PasswordResetController.class)
@ActiveProfiles("test")
class PasswordResetControllerTest {

	private static final String CODE_URL = "/api/auth/password/code";
	private static final String RESET_URL = "/api/auth/password/reset";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private PasswordResetService passwordResetService;

	// Not used here, but SessionInterceptor is part of every MVC slice and
	// will not start without it.
	@MockitoBean
	private SessionStore sessions;

	private static String json(String email, String code, String password) {
		return """
				{"email":"%s","code":"%s","password":"%s"}
				""".formatted(email, code, password);
	}

	// ---------- POST /api/auth/password/code ----------

	@Test
	void acceptsACodeRequest() throws Exception {
		mockMvc.perform(post(CODE_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"alice@example.test\"}"))
				.andExpect(status().isAccepted());

		verify(passwordResetService).sendCode("alice@example.test");
	}

	@Test
	void answersTheSameForAnAddressWithNoAccount() throws Exception {
		// The service stays silent rather than throwing, so the endpoint has
		// no way to leak who is registered — and neither does this test.
		mockMvc.perform(post(CODE_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"nobody@example.test\"}"))
				.andExpect(status().isAccepted());
	}

	@Test
	void rejectsAMalformedAddressWithoutCallingTheService() throws Exception {
		mockMvc.perform(post(CODE_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"not-an-email\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.email").exists());

		verify(passwordResetService, never()).sendCode(anyString());
	}

	// ---------- POST /api/auth/password/reset ----------

	@Test
	void setsTheNewPassword() throws Exception {
		mockMvc.perform(post(RESET_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "123456", "New456!@#abc")))
				.andExpect(status().isNoContent());

		verify(passwordResetService).reset(any(ResetPasswordRequest.class));
	}

	@Test
	void reportsBadRequestForAnExpiredCode() throws Exception {
		doThrow(PasswordResetException.invalidCode())
				.when(passwordResetService).reset(any(ResetPasswordRequest.class));

		mockMvc.perform(post(RESET_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "999999", "New456!@#abc")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("That code is incorrect or has expired."));
	}

	@Test
	void rejectsAMissingCode() throws Exception {
		mockMvc.perform(post(RESET_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"alice@example.test\",\"password\":\"New456!@#abc\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.code").exists());

		verify(passwordResetService, never()).reset(any());
	}

	@Test
	void appliesTheSignUpPasswordRulesToTheNewPassword() throws Exception {
		// A reset is a place a new password is chosen, so it has to meet
		// today's standard — unlike sign-in, which must not re-apply it.
		mockMvc.perform(post(RESET_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "123456", "alllowercase")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.password").exists());

		verify(passwordResetService, never()).reset(any());
	}

	@Test
	void rejectsAShortNewPassword() throws Exception {
		mockMvc.perform(post(RESET_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "123456", "Ab1!")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.password").exists());
	}
}
