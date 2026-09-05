package elec5619_lab07_group02.bookStore.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.exception.UserAdminException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import elec5619_lab07_group02.bookStore.security.SessionStore;

/**
 * The moderation half of the admin console: who may sign in.
 *
 * <p>Suspending is deliberately not deleting. The account keeps its id, its
 * listings and its reviews; it simply stops being able to sign in, and
 * {@link #activate} puts it back. Deleting a user would take their reviews
 * with it (the foreign key cascades) and leave their book copies orphaned.
 */
@Service
public class UserAdminService {

	private static final Logger log = LoggerFactory.getLogger(UserAdminService.class);

	private final UserRepository users;
	private final SessionStore sessions;

	public UserAdminService(UserRepository users, SessionStore sessions) {
		this.users = users;
		this.sessions = sessions;
	}

	/**
	 * Every account, newest first.
	 *
	 * <p>Unpaged: this console is for a handful of staff looking at a lab
	 * project's user table. It is the first thing to revisit if that stops
	 * being true.
	 */
	@Transactional(readOnly = true)
	public List<User> list() {
		return users.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
	}

	@Transactional
	public User suspend(long userId, User actingAdmin) {
		User user = users.findById(userId).orElseThrow(UserAdminException::notFound);

		if (user.getId().equals(actingAdmin.getId())) {
			throw UserAdminException.cannotSuspendSelf();
		}
		// Admins policing each other from this screen is a fight the console
		// should not host; it also stops the last admin locking everyone out.
		if (user.getRole() == User.Role.ADMIN) {
			throw UserAdminException.cannotSuspendAdmin();
		}

		user.suspend();
		// Barred from signing in is not enough on its own: whoever is already
		// signed in as them would keep going until their cookie idled out.
		int ended = sessions.destroyAllFor(userId);

		log.info("Admin {} suspended account {} and ended {} session(s)",
				actingAdmin.getId(), userId, ended);
		return user;
	}

	@Transactional
	public User activate(long userId, User actingAdmin) {
		User user = users.findById(userId).orElseThrow(UserAdminException::notFound);

		user.activate();
		log.info("Admin {} reactivated account {}", actingAdmin.getId(), userId);
		return user;
	}
}
