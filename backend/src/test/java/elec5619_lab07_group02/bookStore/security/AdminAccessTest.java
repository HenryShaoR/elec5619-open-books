package elec5619_lab07_group02.bookStore.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;

class AdminAccessTest {

	private UserRepository users;
	private AdminAccess adminAccess;
	private HttpServletRequest request;

	@BeforeEach
	void setUp() {
		users = mock(UserRepository.class);
		adminAccess = new AdminAccess(users);
		request = mock(HttpServletRequest.class);
	}

	@Test
	void requireThrowsNotSignedInWhenUserIdAttributeIsMissing() {
		when(request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE)).thenReturn(null);

		assertThatThrownBy(() -> adminAccess.require(request))
				.isInstanceOf(LoginException.class)
				.extracting(e -> ((LoginException) e).getStatus())
				.isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void requireThrowsNotSignedInWhenUserNotFoundInDatabase() {
		when(request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE)).thenReturn(10L);
		when(users.findById(10L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> adminAccess.require(request))
				.isInstanceOf(LoginException.class)
				.extracting(e -> ((LoginException) e).getStatus())
				.isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void requireThrowsAdminOnlyWhenUserIsNotAnAdmin() {
		User user = new User("user@test.com", "hash", "salt", "user");
		ReflectionTestUtils.setField(user, "id", 10L);
		ReflectionTestUtils.setField(user, "role", User.Role.USER);
		ReflectionTestUtils.setField(user, "status", User.Status.ACTIVE);

		when(request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE)).thenReturn(10L);
		when(users.findById(10L)).thenReturn(Optional.of(user));

		assertThatThrownBy(() -> adminAccess.require(request))
				.isInstanceOf(LoginException.class)
				.extracting(e -> ((LoginException) e).getStatus())
				.isEqualTo(HttpStatus.FORBIDDEN);
	}

	@Test
	void requireThrowsAdminOnlyWhenAdminIsSuspended() {
		User admin = new User("admin@test.com", "hash", "salt", "admin");
		ReflectionTestUtils.setField(admin, "id", 10L);
		ReflectionTestUtils.setField(admin, "role", User.Role.ADMIN);
		ReflectionTestUtils.setField(admin, "status", User.Status.SUSPENDED);

		when(request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE)).thenReturn(10L);
		when(users.findById(10L)).thenReturn(Optional.of(admin));

		assertThatThrownBy(() -> adminAccess.require(request))
				.isInstanceOf(LoginException.class)
				.extracting(e -> ((LoginException) e).getStatus())
				.isEqualTo(HttpStatus.FORBIDDEN);
	}

	@Test
	void requireReturnsUserWhenAdminIsActive() {
		User admin = new User("admin@test.com", "hash", "salt", "admin");
		ReflectionTestUtils.setField(admin, "id", 10L);
		ReflectionTestUtils.setField(admin, "role", User.Role.ADMIN);
		ReflectionTestUtils.setField(admin, "status", User.Status.ACTIVE);

		when(request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE)).thenReturn(10L);
		when(users.findById(10L)).thenReturn(Optional.of(admin));

		User result = adminAccess.require(request);

		assertThat(result).isSameAs(admin);
	}
}
