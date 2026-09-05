package elec5619_lab07_group02.bookStore.security;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;

/**
 * The check every admin endpoint makes before doing anything.
 *
 * <p>Called from the controller rather than run as an interceptor so the
 * failure travels the same path as every other error in this application —
 * thrown, then turned into JSON by {@link elec5619_lab07_group02.bookStore.controller.AuthExceptionHandler}. An
 * interceptor would have to write that response itself, and would end up
 * owning a second copy of the error format.
 *
 * <p>The role is read from the database on every call, not from the session.
 * A session created before someone was made an admin would otherwise carry a
 * stale answer, and — the case that matters — so would one created before
 * their admin rights were taken away.
 */
@Component
public class AdminAccess {

	private final UserRepository users;

	public AdminAccess(UserRepository users) {
		this.users = users;
	}

	/**
	 * @return the signed-in administrator
	 * @throws LoginException 401 when nobody is signed in, 403 when the caller
	 *                        is signed in but is not an administrator
	 */
	@Transactional(readOnly = true)
	public User require(HttpServletRequest request) {
		Long userId = (Long) request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
		if (userId == null) {
			throw LoginException.notSignedIn();
		}

		User user = users.findById(userId).orElseThrow(LoginException::notSignedIn);

		// A suspended admin is no more welcome here than a suspended user is
		// at the sign-in page.
		if (user.getRole() != User.Role.ADMIN || user.getStatus() != User.Status.ACTIVE) {
			throw LoginException.adminOnly();
		}
		return user;
	}
}
