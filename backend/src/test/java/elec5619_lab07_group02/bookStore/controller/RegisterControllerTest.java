package elec5619_lab07_group02.bookStore.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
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

import elec5619_lab07_group02.bookStore.dto.request.RegisterRequest;
import elec5619_lab07_group02.bookStore.exception.RegistrationException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.security.SessionStore;
import elec5619_lab07_group02.bookStore.service.RegisterService;

@WebMvcTest(RegisterController.class)
@ActiveProfiles("test")
class RegisterControllerTest {

	private static final String CODE_URL = "/api/auth/register/code";
	private static final String REGISTER_URL = "/api/auth/register";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private RegisterService registerService;

	// Not used here, but SessionInterceptor is part of every MVC slice and
	// will not start without it.
	@MockitoBean
	private SessionStore sessions;

	private static String json(String email, String password, String code, String username) {
		return """
				{"email":"%s","password":"%s","code":"%s","username":"%s"}
				""".formatted(email, password, code, username);
	}

	// ---------- POST /api/auth/register/code ----------

	@Test
	void acceptsACodeRequest() throws Exception {
		mockMvc.perform(post(CODE_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"alice@example.test\"}"))
				.andExpect(status().isAccepted());

		verify(registerService).sendCode("alice@example.test");
	}

	@Test
	void rejectsAMalformedAddressWithoutCallingTheService() throws Exception {
		mockMvc.perform(post(CODE_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"not-an-email\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.email").exists());

		verify(registerService, never()).sendCode(anyString());
	}

	@Test
	void reportsConflictWhenAddressIsTaken() throws Exception {
		doThrow(RegistrationException.emailAlreadyRegistered())
				.when(registerService).sendCode(anyString());

		mockMvc.perform(post(CODE_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"alice@example.test\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.message").value("That email is already registered."));
	}

	// ---------- POST /api/auth/register ----------

	@Test
	void createsTheAccountAndReturnsIt() throws Exception {
		User user = new User("alice@example.test", "hash", "salt", "Alice");
		when(registerService.register(any(RegisterRequest.class))).thenReturn(user);

		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "Abc123!@#xyz", "123456", "Alice")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value("alice@example.test"))
				.andExpect(jsonPath("$.username").value("Alice"))
				.andExpect(jsonPath("$.role").value("USER"))
				.andExpect(jsonPath("$.status").value("ACTIVE"));
	}

	@Test
	void neverLeaksPasswordFieldsInTheResponse() throws Exception {
		User user = new User("alice@example.test", "the-hash", "the-salt", "Alice");
		when(registerService.register(any(RegisterRequest.class))).thenReturn(user);

		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "Abc123!@#xyz", "123456", "Alice")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.passwordHash").doesNotExist())
				.andExpect(jsonPath("$.passwordSalt").doesNotExist());
	}

	@Test
	void reportsBadRequestForAnExpiredCode() throws Exception {
		when(registerService.register(any(RegisterRequest.class)))
				.thenThrow(RegistrationException.invalidCode());

		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "Abc123!@#xyz", "999999", "Alice")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("That code is incorrect or has expired."));
	}

	@Test
	void rejectsPasswordMissingAnUppercaseLetter() throws Exception {
		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "abc123!@#xyz", "123456", "Alice")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.password").exists());
	}

	@Test
	void rejectsPasswordMissingALowercaseLetter() throws Exception {
		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "ABC123!@#XYZ", "123456", "Alice")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.password").exists());
	}

	@Test
	void rejectsPasswordMissingADigit() throws Exception {
		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "AbcDef!@#xyz", "123456", "Alice")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.password").exists());
	}

	@Test
	void rejectsPasswordMissingASymbol() throws Exception {
		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "Abc123xyz789", "123456", "Alice")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.password").exists());
	}

	@Test
	void rejectsAShortPassword() throws Exception {
		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "short", "123456", "Alice")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.password").exists());

		verify(registerService, never()).register(any());
	}

	@Test
	void rejectsAMissingCode() throws Exception {
		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"alice@example.test\",\"password\":\"Abc123!@#xyz\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.code").exists());
	}

	@Test
	void rejectsRegistrationWithoutAUsername() throws Exception {
		// username is NOT NULL in the schema and required on the form.
		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"alice@example.test\",\"password\":\"Abc123!@#xyz\",\"code\":\"123456\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.username").exists());

		verify(registerService, never()).register(any());
	}

	@Test
	void rejectsBlankUsername() throws Exception {
		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "Abc123!@#xyz", "123456", "   ")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.username").exists());
	}

	@Test
	void rejectsPasswordContainingASpace() throws Exception {
		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "has a space", "123456", "Alice")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.password").exists());

		verify(registerService, never()).register(any());
	}

	@Test
	void rejectsPasswordContainingNonAsciiCharacters() throws Exception {
		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "\u5bc6\u7801\u5bc6\u7801\u5bc6\u7801\u5bc6\u7801", "123456", "Alice")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.password").exists());
	}

	@Test
	void acceptsPasswordMadeOfLettersDigitsAndSymbols() throws Exception {
		User user = new User("alice@example.test", "hash", "salt", "Alice");
		when(registerService.register(any(RegisterRequest.class))).thenReturn(user);

		mockMvc.perform(post(REGISTER_URL)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json("alice@example.test", "Abc123!@#$%^&*", "123456", "Alice")))
				.andExpect(status().isCreated());
	}
}
