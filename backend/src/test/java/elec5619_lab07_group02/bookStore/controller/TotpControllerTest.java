package elec5619_lab07_group02.bookStore.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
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

import elec5619_lab07_group02.bookStore.dto.request.TotpDisableRequest;
import elec5619_lab07_group02.bookStore.dto.response.TotpSetupResponse;
import elec5619_lab07_group02.bookStore.dto.response.TotpStatusResponse;
import elec5619_lab07_group02.bookStore.exception.TotpException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.security.SessionStore;
import elec5619_lab07_group02.bookStore.service.LoginService;
import elec5619_lab07_group02.bookStore.service.TotpService;
import jakarta.servlet.http.Cookie;

@WebMvcTest(TotpController.class)
@ActiveProfiles("test")
class TotpControllerTest {

	private static final String TOKEN = "a-session-token";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private TotpService totpService;

	@MockitoBean
	private LoginService loginService;

	@MockitoBean
	private SessionStore sessions;

	private void givenSignedIn() {
		User user = new User("alice@example.test", "hash", "salt", "Alice");
		ReflectionTestUtils.setField(user, "id", 7L);
		when(sessions.touch(TOKEN)).thenReturn(Optional.of(7L));
		when(sessions.issueCookie(TOKEN))
				.thenReturn(ResponseCookie.from(SessionStore.COOKIE_NAME, TOKEN).path("/").build());
		when(loginService.requireAccount(7L)).thenReturn(user);
	}

	@Test
	void statusReturnsCurrentTotpState() throws Exception {
		givenSignedIn();
		when(totpService.getStatus(7L)).thenReturn(new TotpStatusResponse(true, Instant.now()));

		mockMvc.perform(get("/api/auth/totp/status").cookie(new Cookie(SessionStore.COOKIE_NAME, TOKEN)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.enabled").value(true));
	}

	@Test
	void setupReturnsQrCodeUrlAndRecoveryKey() throws Exception {
		givenSignedIn();
		when(totpService.setup(7L))
				.thenReturn(new TotpSetupResponse(
						"JBSWY3DPEHPK3PXP",
						"otpauth://totp/OpenBooks:alice%40example.test?secret=JBSWY3DPEHPK3PXP&issuer=OpenBooks",
						"ABCD-EFGH-JKLM-NPQR"));

		mockMvc.perform(post("/api/auth/totp/setup").cookie(new Cookie(SessionStore.COOKIE_NAME, TOKEN)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.secret").value("JBSWY3DPEHPK3PXP"))
				.andExpect(jsonPath("$.otpauthUrl").exists())
				.andExpect(jsonPath("$.recoveryKey").value("ABCD-EFGH-JKLM-NPQR"));
	}

	@Test
	void verifyEnablesTotpWhenCodeIsValid() throws Exception {
		givenSignedIn();
		when(totpService.verifyAndEnable(7L, "123456"))
				.thenReturn(new TotpStatusResponse(true, Instant.now()));

		mockMvc.perform(post("/api/auth/totp/verify")
				.cookie(new Cookie(SessionStore.COOKIE_NAME, TOKEN))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"code\":\"123456\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.enabled").value(true));
	}

	@Test
	void verifyReturnsBadRequestWhenCodeIsInvalid() throws Exception {
		givenSignedIn();
		when(totpService.verifyAndEnable(7L, "000000")).thenThrow(TotpException.invalidCode());

		mockMvc.perform(post("/api/auth/totp/verify")
				.cookie(new Cookie(SessionStore.COOKIE_NAME, TOKEN))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"code\":\"000000\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void disableDeactivatesTotp() throws Exception {
		givenSignedIn();
		when(totpService.disable(eq(7L), any(TotpDisableRequest.class)))
				.thenReturn(new TotpStatusResponse(false, Instant.now()));

		mockMvc.perform(post("/api/auth/totp/disable")
				.cookie(new Cookie(SessionStore.COOKIE_NAME, TOKEN))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"recoveryKey\":\"ABCD-EFGH-JKLM-NPQR\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.enabled").value(false));
	}

	@Test
	void rejectsUnauthenticatedRequests() throws Exception {
		mockMvc.perform(get("/api/auth/totp/status"))
				.andExpect(status().isUnauthorized());
	}
}

