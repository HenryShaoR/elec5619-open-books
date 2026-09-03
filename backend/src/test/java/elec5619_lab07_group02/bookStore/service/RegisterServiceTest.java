package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import elec5619_lab07_group02.bookStore.dto.request.RegisterRequest;
import elec5619_lab07_group02.bookStore.exception.RegistrationException;
import elec5619_lab07_group02.bookStore.model.CodePurpose;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import elec5619_lab07_group02.bookStore.security.PasswordHasher;
import elec5619_lab07_group02.bookStore.security.VerificationCodeStore;

@ExtendWith(MockitoExtension.class)
class RegisterServiceTest {

	private static final String EMAIL = "alice@example.test";
	private static final String PASSWORD = "s3cret-passphrase";

	@Mock
	private UserRepository users;

	@Mock
	private VerificationCodeStore codes;

	@Mock
	private EmailService emailService;

	private RegisterService service;

	@BeforeEach
	void setUp() {
		service = new RegisterService(users, codes, new PasswordHasher(), emailService);
	}

	private static RegisterRequest request(String username) {
		return new RegisterRequest(EMAIL, PASSWORD, "123456", username);
	}

	// ---------- step 1: sending the code ----------

	@Test
	void emailsTheIssuedCode() {
		when(users.existsByEmailIgnoringCase(EMAIL)).thenReturn(false);
		when(codes.issue(CodePurpose.REGISTRATION, EMAIL)).thenReturn("482915");

		service.sendCode(EMAIL);

		verify(emailService).sendVerificationCode(EMAIL, null, "482915");
	}

	@Test
	void refusesToSendCodeToAnAlreadyRegisteredAddress() {
		when(users.existsByEmailIgnoringCase(EMAIL)).thenReturn(true);

		assertThatThrownBy(() -> service.sendCode(EMAIL))
				.isInstanceOf(RegistrationException.class)
				.hasMessageContaining("already registered");

		verifyNoInteractions(codes, emailService);
	}

	// ---------- step 2: creating the account ----------

	@Test
	void createsAccountWhenCodeMatches() {
		when(codes.verifyAndConsume(CodePurpose.REGISTRATION, EMAIL, "123456")).thenReturn(true);
		when(users.existsByEmailIgnoringCase(EMAIL)).thenReturn(false);
		when(users.saveAndFlush(any(User.class))).thenAnswer(call -> call.getArgument(0));

		service.register(request("Alice"));

		ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
		verify(users).saveAndFlush(saved.capture());

		assertThat(saved.getValue().getEmail()).isEqualTo(EMAIL);
		assertThat(saved.getValue().getUsername()).isEqualTo("Alice");
	}

	@Test
	void neverStoresThePasswordInClear() {
		when(codes.verifyAndConsume(CodePurpose.REGISTRATION, EMAIL, "123456")).thenReturn(true);
		when(users.existsByEmailIgnoringCase(EMAIL)).thenReturn(false);
		when(users.saveAndFlush(any(User.class))).thenAnswer(call -> call.getArgument(0));

		service.register(request("Alice"));

		ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
		verify(users).saveAndFlush(saved.capture());
		User user = saved.getValue();

		assertThat(user.getPasswordHash()).isNotEqualTo(PASSWORD).hasSize(64);
		assertThat(user.getPasswordSalt()).hasSize(32);
		assertThat(new PasswordHasher()
				.matches(PASSWORD, user.getPasswordHash(), user.getPasswordSalt())).isTrue();
	}

	@Test
	void trimsSurroundingWhitespaceFromUsername() {
		when(codes.verifyAndConsume(CodePurpose.REGISTRATION, EMAIL, "123456")).thenReturn(true);
		when(users.existsByEmailIgnoringCase(EMAIL)).thenReturn(false);
		when(users.saveAndFlush(any(User.class))).thenAnswer(call -> call.getArgument(0));

		service.register(request("  Alice  "));

		ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
		verify(users).saveAndFlush(saved.capture());
		// The column is NOT NULL, so a blank name is rejected by @NotBlank at
		// the controller; the service only has to normalise the padding.
		assertThat(saved.getValue().getUsername()).isEqualTo("Alice");
	}

	@Test
	void rejectsWrongOrExpiredCodeWithoutTouchingTheDatabase() {
		when(codes.verifyAndConsume(CodePurpose.REGISTRATION, EMAIL, "123456")).thenReturn(false);

		assertThatThrownBy(() -> service.register(request("Alice")))
				.isInstanceOf(RegistrationException.class)
				.extracting(e -> ((RegistrationException) e).getStatus())
				.isEqualTo(HttpStatus.BAD_REQUEST);

		verify(users, never()).saveAndFlush(any());
	}

	@Test
	void rejectsAddressClaimedBetweenCodeIssueAndSubmit() {
		when(codes.verifyAndConsume(CodePurpose.REGISTRATION, EMAIL, "123456")).thenReturn(true);
		when(users.existsByEmailIgnoringCase(EMAIL)).thenReturn(true);

		assertThatThrownBy(() -> service.register(request("Alice")))
				.isInstanceOf(RegistrationException.class)
				.extracting(e -> ((RegistrationException) e).getStatus())
				.isEqualTo(HttpStatus.CONFLICT);

		verify(users, never()).saveAndFlush(any());
	}

	@Test
	void translatesUniqueIndexViolationFromAConcurrentRegistration() {
		// Both requests pass the exists check, then the database decides.
		when(codes.verifyAndConsume(CodePurpose.REGISTRATION, EMAIL, "123456")).thenReturn(true);
		when(users.existsByEmailIgnoringCase(EMAIL)).thenReturn(false);
		when(users.saveAndFlush(any(User.class)))
				.thenThrow(new DataIntegrityViolationException("ux_users_email_lower"));

		assertThatThrownBy(() -> service.register(request("Alice")))
				.isInstanceOf(RegistrationException.class)
				.extracting(e -> ((RegistrationException) e).getStatus())
				.isEqualTo(HttpStatus.CONFLICT);
	}

	@Test
	void consumesTheCodeBeforeAnyAccountIsCreated() {
		when(codes.verifyAndConsume(eq(CodePurpose.REGISTRATION), eq(EMAIL), anyString())).thenReturn(false);

		assertThatThrownBy(() -> service.register(request("Alice")))
				.isInstanceOf(RegistrationException.class);

		verifyNoInteractions(emailService);
	}
}
