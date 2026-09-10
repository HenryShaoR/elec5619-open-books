package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.dto.request.LoginRequest;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import elec5619_lab07_group02.bookStore.security.PasswordHasher;

@ExtendWith(MockitoExtension.class)
class LoginServiceTest {

	private static final String EMAIL = "alice@example.test";
	private static final String PASSWORD = "Abc123!@#xyz";

	@Mock
	private UserRepository users;

	private LoginService service;

	@BeforeEach
	void setUp() {
		service = new LoginService(users, new PasswordHasher());
	}

	/** An account whose stored hash really does match {@link #PASSWORD}. */
	private static User account() {
		PasswordHasher.Hashed hashed = new PasswordHasher().hash(PASSWORD);
		return new User(EMAIL, hashed.hash(), hashed.salt(), "Alice");
	}

	private static void setStatus(User user, User.Status status) {
		// Status is only ever changed by admin tooling, so the entity exposes
		// no setter; the tests reach past that to cover the branches.
		ReflectionTestUtils.setField(user, "status", status);
	}

	private static LoginRequest request(String password) {
		return new LoginRequest(EMAIL, password);
	}

	@Test
	void signsInWhenThePasswordMatches() {
		User user = account();
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(user));

		assertThat(service.login(request(PASSWORD))).isSameAs(user);
	}

	@Test
	void stampsLastLoginAt() {
		User user = account();
		Instant before = Instant.now();
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(user));

		service.login(request(PASSWORD));

		assertThat(user.getLastLoginAt()).isNotNull().isAfterOrEqualTo(before);
	}

	@Test
	void acceptsAnAddressTypedInADifferentCase() {
		// The repository query lowercases both sides; the service must not
		// undo that by comparing the raw strings anywhere.
		User user = account();
		when(users.findByEmailIgnoringCase("Alice@Example.Test")).thenReturn(Optional.of(user));

		assertThat(service.login(new LoginRequest("Alice@Example.Test", PASSWORD))).isSameAs(user);
	}

	@Test
	void rejectsAWrongPassword() {
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(account()));

		assertThatThrownBy(() -> service.login(request("Wrong123!@#")))
				.isInstanceOf(LoginException.class)
				.extracting(e -> ((LoginException) e).getStatus())
				.isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void doesNotStampLastLoginAfterAWrongPassword() {
		User user = account();
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(user));

		assertThatThrownBy(() -> service.login(request("Wrong123!@#")))
				.isInstanceOf(LoginException.class);

		assertThat(user.getLastLoginAt()).isNull();
	}

	@Test
	void rejectsAnUnknownAddressWithTheSameAnswerAsAWrongPassword() {
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.login(request(PASSWORD)))
				.isInstanceOf(LoginException.class)
				.hasMessage("That email or password is incorrect.");
	}

	@Test
	void rejectsAnAccountThatHasNoLocalPassword() {
		// Created through Google sign-in: password_hash and password_salt are
		// null, so there is nothing here for a password to match.
		User oauthOnly = new User(EMAIL, null, null, "Alice");
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(oauthOnly));

		assertThatThrownBy(() -> service.login(request(PASSWORD)))
				.isInstanceOf(LoginException.class)
				.hasMessage("That email or password is incorrect.");
	}

	@Test
	void refusesASuspendedAccountEvenWithTheRightPassword() {
		User user = account();
		setStatus(user, User.Status.SUSPENDED);
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(user));

		assertThatThrownBy(() -> service.login(request(PASSWORD)))
				.isInstanceOf(LoginException.class)
				.extracting(e -> ((LoginException) e).getStatus())
				.isEqualTo(HttpStatus.FORBIDDEN);

		assertThat(user.getLastLoginAt()).isNull();
	}

	@Test
	void cutsOffASessionOnceItsAccountIsSuspended() {
		User user = account();
		setStatus(user, User.Status.SUSPENDED);
		when(users.findById(7L)).thenReturn(Optional.of(user));

		// Suspending somebody who is already signed in has to bite now, not
		// whenever their cookie happens to idle out.
		assertThatThrownBy(() -> service.requireAccount(7L))
				.isInstanceOf(LoginException.class)
				.extracting(e -> ((LoginException) e).getStatus())
				.isEqualTo(HttpStatus.FORBIDDEN);
	}

	@Test
	void resolvesALiveSessionToItsAccount() {
		User user = account();
		when(users.findById(7L)).thenReturn(Optional.of(user));

		assertThat(service.requireAccount(7L)).isSameAs(user);
	}

	@Test
	void makesADeletedAccountLookLikeOneThatNeverExisted() {
		User user = account();
		setStatus(user, User.Status.DELETED);
		when(users.findByEmailIgnoringCase(EMAIL)).thenReturn(Optional.of(user));

		assertThatThrownBy(() -> service.login(request(PASSWORD)))
				.isInstanceOf(LoginException.class)
				.hasMessage("That email or password is incorrect.")
				.extracting(e -> ((LoginException) e).getStatus())
				.isEqualTo(HttpStatus.UNAUTHORIZED);
	}
}
