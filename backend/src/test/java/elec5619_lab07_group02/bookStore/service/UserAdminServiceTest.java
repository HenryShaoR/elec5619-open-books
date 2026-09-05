package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import elec5619_lab07_group02.bookStore.exception.UserAdminException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import elec5619_lab07_group02.bookStore.security.SessionStore;
import elec5619_lab07_group02.bookStore.util.FakeExpiringStore;

@ExtendWith(MockitoExtension.class)
class UserAdminServiceTest {

	@Mock
	private UserRepository users;

	private UserAdminService service;
	private SessionStore sessions;
	private User admin;

	@BeforeEach
	void setUp() {
		sessions = new SessionStore(
				new FakeExpiringStore(), new AppProperties(null, null, null,
						new AppProperties.Session(Duration.ofHours(1), false)));
		service = new UserAdminService(users, sessions);
		admin = account(1L, "admin@example.test", User.Role.ADMIN);
	}

	private static User account(long id, String email, User.Role role) {
		User user = new User(email, "hash", "salt", "Someone");
		ReflectionTestUtils.setField(user, "id", id);
		ReflectionTestUtils.setField(user, "role", role);
		return user;
	}

	@Test
	void suspendsAnOrdinaryAccount() {
		User member = account(2L, "member@example.test", User.Role.USER);
		when(users.findById(2L)).thenReturn(Optional.of(member));

		service.suspend(2L, admin);

		assertThat(member.getStatus()).isEqualTo(User.Status.SUSPENDED);
	}

	@Test
	void throwsTheSuspendedUserOutOfEverySessionTheyHad() {
		User member = account(2L, "member@example.test", User.Role.USER);
		String phone = sessions.create(2L);
		String laptop = sessions.create(2L);
		when(users.findById(2L)).thenReturn(Optional.of(member));

		service.suspend(2L, admin);

		// Barred from signing in is not enough on its own — whoever is already
		// signed in as them would otherwise carry on until the cookie idled out.
		assertThat(sessions.touch(phone)).isEmpty();
		assertThat(sessions.touch(laptop)).isEmpty();
	}

	@Test
	void leavesEverybodyElseSignedIn() {
		User member = account(2L, "member@example.test", User.Role.USER);
		String theirs = sessions.create(2L);
		String mine = sessions.create(1L);
		when(users.findById(2L)).thenReturn(Optional.of(member));

		service.suspend(2L, admin);

		assertThat(sessions.touch(theirs)).isEmpty();
		assertThat(sessions.touch(mine)).contains(1L);
	}

	@Test
	void putsASuspendedAccountBack() {
		User member = account(2L, "member@example.test", User.Role.USER);
		member.suspend();
		when(users.findById(2L)).thenReturn(Optional.of(member));

		service.activate(2L, admin);

		assertThat(member.getStatus()).isEqualTo(User.Status.ACTIVE);
	}

	@Test
	void refusesToSuspendTheAdminDoingTheSuspending() {
		when(users.findById(1L)).thenReturn(Optional.of(admin));

		// Locking yourself out of the console you are standing in.
		assertThatThrownBy(() -> service.suspend(1L, admin))
				.isInstanceOf(UserAdminException.class)
				.hasMessageContaining("your own account");

		assertThat(admin.getStatus()).isEqualTo(User.Status.ACTIVE);
	}

	@Test
	void refusesToSuspendAnotherAdmin() {
		User other = account(3L, "other@example.test", User.Role.ADMIN);
		when(users.findById(3L)).thenReturn(Optional.of(other));

		assertThatThrownBy(() -> service.suspend(3L, admin))
				.isInstanceOf(UserAdminException.class)
				.extracting(e -> ((UserAdminException) e).getStatus())
				.isEqualTo(HttpStatus.CONFLICT);

		assertThat(other.getStatus()).isEqualTo(User.Status.ACTIVE);
	}

	@Test
	void reportsNotFoundForAnUnknownAccount() {
		when(users.findById(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.suspend(99L, admin))
				.isInstanceOf(UserAdminException.class)
				.extracting(e -> ((UserAdminException) e).getStatus())
				.isEqualTo(HttpStatus.NOT_FOUND);
	}

	@Test
	void suspendingDoesNotDeleteAnything() {
		User member = account(2L, "member@example.test", User.Role.USER);
		when(users.findById(2L)).thenReturn(Optional.of(member));

		service.suspend(2L, admin);

		// The row stays whole: id, email and username are untouched, so the
		// reviews and listings that point at it survive too.
		assertThat(member.getId()).isEqualTo(2L);
		assertThat(member.getEmail()).isEqualTo("member@example.test");
		assertThat(member.getUsername()).isEqualTo("Someone");
	}
}
