package elec5619_lab07_group02.bookStore.service;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.request.LoginRequest;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import elec5619_lab07_group02.bookStore.security.PasswordHasher;

/**
 * Password sign-in.
 *
 * <p>Every rejection leaves by the same door — {@link
 * LoginException#invalidCredentials()} — so the response body cannot be used
 * to tell an unregistered address apart from a mistyped password. The one
 * exception is a suspended account, where the user has to be told why their
 * correct password is not enough.
 */
@Service
public class LoginService {

	private static final Logger log = LoggerFactory.getLogger(LoginService.class);

	/**
	 * Hashed against when no account matches, so an unknown address costs the
	 * same time to answer as a wrong password. Skipping the work would make
	 * the two cases measurably different even with identical responses.
	 */
	private static final String DECOY_SALT = "0".repeat(32);
	private static final String DECOY_HASH = "0".repeat(64);

	private final UserRepository users;
	private final PasswordHasher passwordHasher;

	public LoginService(UserRepository users, PasswordHasher passwordHasher) {
		this.users = users;
		this.passwordHasher = passwordHasher;
	}

	/**
	 * Verifies the credentials and stamps {@code last_login_at}.
	 *
	 * @return the signed-in account
	 * @throws LoginException if the credentials do not match an account that
	 *                        is allowed to sign in
	 */
	@Transactional
	public User login(LoginRequest request) {
		User user = users.findByEmailIgnoringCase(request.email()).orElse(null);

		// A null hash means the account was created through Google sign-in and
		// has no local password to check — same answer as no account at all.
		if (user == null || user.getPasswordHash() == null) {
			passwordHasher.matches(request.password(), DECOY_HASH, DECOY_SALT);
			log.info("Rejected sign-in for unknown or password-less address");
			throw LoginException.invalidCredentials();
		}

		if (!passwordHasher.matches(request.password(), user.getPasswordHash(), user.getPasswordSalt())) {
			log.info("Rejected sign-in for account {}: wrong password", user.getId());
			throw LoginException.invalidCredentials();
		}

		switch (user.getStatus()) {
			case SUSPENDED -> throw LoginException.accountSuspended();
			// A deleted account has to look exactly like one that never existed.
			case DELETED -> throw LoginException.invalidCredentials();
			case ACTIVE -> {
				// fall through to the successful path below
			}
		}

		user.markLoggedInAt(Instant.now());
		log.info("Signed in account {}", user.getId());
		return user;
	}

	/**
	 * The account a live session points at.
	 *
	 * <p>A session outliving the row it names means the account was deleted
	 * mid-session, which reads as signed out rather than as a server error.
	 */
	@Transactional(readOnly = true)
	public User requireAccount(long userId) {
		User user = users.findById(userId).orElseThrow(LoginException::notSignedIn);

		// Re-checked here, not just at sign-in: suspending somebody who is
		// already signed in has to take effect now, and their cookie would
		// otherwise keep working until it idled out an hour later.
		if (user.getStatus() != User.Status.ACTIVE) {
			throw LoginException.accountSuspended();
		}
		return user;
	}
}
