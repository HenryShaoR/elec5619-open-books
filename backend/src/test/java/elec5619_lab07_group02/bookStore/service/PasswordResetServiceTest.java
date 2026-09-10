package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.config.AppProperties;
import elec5619_lab07_group02.bookStore.dto.request.ResetPasswordRequest;
import elec5619_lab07_group02.bookStore.exception.PasswordResetException;
import elec5619_lab07_group02.bookStore.model.CodePurpose;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import elec5619_lab07_group02.bookStore.security.PasswordHasher;
import elec5619_lab07_group02.bookStore.security.SessionStore;
import elec5619_lab07_group02.bookStore.security.VerificationCodeStore;
import elec5619_lab07_group02.bookStore.util.FakeExpiringStore;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

	private static final String EMAIL = "alice@example.test";
	private static final String OLD_PASSWORD = "Old123!@#xyz";
	private static final String NEW_PASSWORD = "New456!@#abc";
	private static final String CODE = "123456";

	@Mock
	private UserRepository users;

	@Mock
	private VerificationCodeStore codes;

	@Mock
	private EmailService emailService;

	private PasswordResetService service;
	private SessionStore sessions;

	@BeforeEach
	void setUp() {
		// A real SessionStore over a fake Redis, so "the reset ends their
		// sessions" is something this test can actually watch happen.
		sessions = new SessionStore(
				new FakeExpiringStore(), new AppProperties(null, null, null,
						new AppProperties.Session(Duration.ofHours(1), false)));
		service = new PasswordResetService(
				users, codes, new PasswordHasher(), emailService, sessions);
	}

	private static User account() {
		PasswordHasher.Hashed hashed = new PasswordHasher().hash(OLD_PASSWORD);
		User user = new User(EMAIL, hashed.hash(), hashed.salt(), "Alice");
		// Assigned on insert in real life; the reset needs it to find the
		// account's sessions.
		ReflectionTestUtils.setField(user, "id", 7L);
		return user;
	}

	private static void setStatus(User user, User.Status status) {
		ReflectionTestUtils.setField(user, "status", status);
	}

	private static ResetPasswordRequest request() {
		return new ResetPasswordRequest(EMAIL, CODE, NEW_PASSWORD);
	}

	// ---------- step 1: asking for a code ----------

	@Test
	void emailsACodeToARegisteredAddress() {
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(account()));
		when(codes.issue(CodePurpose.PASSWORD_RESET, EMAIL)).thenReturn("482915");

		service.sendCode(EMAIL);

		verify(emailService).sendPasswordResetCode(EMAIL, "Alice", "482915");
	}

	@Test
	void staysSilentForAnAddressWithNoAccount() {
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.empty());

		service.sendCode(EMAIL);

		// No code, no email, no exception: the caller cannot tell this apart
		// from a successful request, which is what stops the endpoint being
		// used to find out who has an account here.
		verifyNoInteractions(codes, emailService);
	}

	@Test
	void refusesToLetASuspendedAccountResetItsWayBackIn() {
		User suspended = account();
		setStatus(suspended, User.Status.SUSPENDED);
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(suspended));

		service.sendCode(EMAIL);

		verifyNoInteractions(codes, emailService);
	}

	@Test
	void issuesTheCodeUnderTheResetPurposeNotRegistration() {
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(account()));
		when(codes.issue(CodePurpose.PASSWORD_RESET, EMAIL)).thenReturn("482915");

		service.sendCode(EMAIL);

		// A sign-up code must never be spendable on somebody's password.
		verify(codes).issue(CodePurpose.PASSWORD_RESET, EMAIL);
		verify(codes, never()).issue(CodePurpose.REGISTRATION, EMAIL);
	}

	// ---------- step 2: setting the new password ----------

	@Test
	void replacesThePasswordWhenTheCodeMatches() {
		User user = account();
		when(codes.verifyAndConsume(CodePurpose.PASSWORD_RESET, EMAIL, CODE)).thenReturn(true);
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(user));

		service.reset(request());

		PasswordHasher hasher = new PasswordHasher();
		assertThat(hasher.matches(NEW_PASSWORD, user.getPasswordHash(), user.getPasswordSalt()))
				.isTrue();
	}

	@Test
	void leavesTheOldPasswordUnusable() {
		User user = account();
		when(codes.verifyAndConsume(CodePurpose.PASSWORD_RESET, EMAIL, CODE)).thenReturn(true);
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(user));

		service.reset(request());

		assertThat(new PasswordHasher()
				.matches(OLD_PASSWORD, user.getPasswordHash(), user.getPasswordSalt())).isFalse();
	}

	@Test
	void movesTheSaltWithTheHash() {
		User user = account();
		String oldSalt = user.getPasswordSalt();
		when(codes.verifyAndConsume(CodePurpose.PASSWORD_RESET, EMAIL, CODE)).thenReturn(true);
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(user));

		service.reset(request());

		// A salt left over from the old password would make the new hash
		// unverifiable, and every reset would lock the account.
		assertThat(user.getPasswordSalt()).isNotEqualTo(oldSalt).hasSize(32);
		assertThat(user.getPasswordHash()).isNotEqualTo(NEW_PASSWORD).hasSize(64);
	}

	@Test
	void endsEveryLiveSessionTheAccountHad() {
		User user = account();
		String phone = sessions.create(7L);
		String laptop = sessions.create(7L);
		when(codes.verifyAndConsume(CodePurpose.PASSWORD_RESET, EMAIL, CODE)).thenReturn(true);
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(user));

		service.reset(request());

		assertThat(sessions.touch(phone)).isEmpty();
		assertThat(sessions.touch(laptop)).isEmpty();
	}

	@Test
	void leavesOtherPeoplesSessionsAlone() {
		User user = account();
		String mine = sessions.create(7L);
		String someoneElse = sessions.create(99L);
		when(codes.verifyAndConsume(CodePurpose.PASSWORD_RESET, EMAIL, CODE)).thenReturn(true);
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(user));

		service.reset(request());

		assertThat(sessions.touch(mine)).isEmpty();
		assertThat(sessions.touch(someoneElse)).contains(99L);
	}

	@Test
	void rejectsAWrongOrExpiredCodeWithoutTouchingTheAccount() {
		when(codes.verifyAndConsume(CodePurpose.PASSWORD_RESET, EMAIL, CODE)).thenReturn(false);

		assertThatThrownBy(() -> service.reset(request()))
				.isInstanceOf(PasswordResetException.class)
				.extracting(e -> ((PasswordResetException) e).getStatus())
				.isEqualTo(HttpStatus.BAD_REQUEST);

		verify(users, never()).findByEmailIgnoringCase(anyString());
	}

	@Test
	void refusesACodeSpentAgainstAnAccountThatIsGone() {
		when(codes.verifyAndConsume(CodePurpose.PASSWORD_RESET, EMAIL, CODE)).thenReturn(true);
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.reset(request()))
				.isInstanceOf(PasswordResetException.class)
				.hasMessage("That code is incorrect or has expired.");
	}

	@Test
	void refusesToResetASuspendedAccount() {
		User suspended = account();
		setStatus(suspended, User.Status.SUSPENDED);
		when(codes.verifyAndConsume(CodePurpose.PASSWORD_RESET, EMAIL, CODE)).thenReturn(true);
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(suspended));

		assertThatThrownBy(() -> service.reset(request()))
				.isInstanceOf(PasswordResetException.class);

		assertThat(new PasswordHasher()
				.matches(NEW_PASSWORD, suspended.getPasswordHash(), suspended.getPasswordSalt()))
				.isFalse();
	}

	@Test
	void willNotAcceptARegistrationCode() {
		// The two purposes live under different Redis keys, so a code emailed
		// to confirm a sign-up finds nothing here.
		when(codes.verifyAndConsume(CodePurpose.PASSWORD_RESET, EMAIL, CODE)).thenReturn(false);

		assertThatThrownBy(() -> service.reset(request()))
				.isInstanceOf(PasswordResetException.class);

		verify(codes).verifyAndConsume(CodePurpose.PASSWORD_RESET, EMAIL, CODE);
		verify(codes, never())
				.verifyAndConsume(eq(CodePurpose.REGISTRATION), anyString(), anyString());
	}
}
