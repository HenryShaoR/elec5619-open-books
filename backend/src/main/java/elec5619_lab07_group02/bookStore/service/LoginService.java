package elec5619_lab07_group02.bookStore.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.OptionalLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.request.LoginRequest;
import elec5619_lab07_group02.bookStore.dto.request.MfaLoginRequest;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.model.UserTotp;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import elec5619_lab07_group02.bookStore.repository.UserTotpRepository;
import elec5619_lab07_group02.bookStore.security.PasswordHasher;
import elec5619_lab07_group02.bookStore.util.ExpiringStore;

/**
 * Password and two-factor sign-in.
 *
 * <p>Every rejection leaves by the same door — {@link
 * LoginException#invalidCredentials()} — so the response body cannot be used
 * to tell an unregistered address apart from a mistyped password.
 */
@Service
public class LoginService {

	private static final Logger log = LoggerFactory.getLogger(LoginService.class);

	private static final SecureRandom RANDOM = new SecureRandom();
	private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
	private static final Duration MFA_TICKET_TTL = Duration.ofMinutes(5);

	/**
	 * Hashed against when no account matches, so an unknown address costs the
	 * same time to answer as a wrong password. Skipping the work would make
	 * the two cases measurably different even with identical responses.
	 */
	private static final String DECOY_SALT = "0".repeat(32);
	private static final String DECOY_HASH = "0".repeat(64);

	private final UserRepository users;
	private final PasswordHasher passwordHasher;
	private final UserTotpRepository userTotps;
	private final TotpService totpService;
	private final ExpiringStore expiringStore;

	public LoginService(UserRepository users, PasswordHasher passwordHasher) {
		this(users, passwordHasher, null, null, null);
	}

	public LoginService(
			UserRepository users,
			PasswordHasher passwordHasher,
			UserTotpRepository userTotps,
			TotpService totpService) {
		this(users, passwordHasher, userTotps, totpService, null);
	}

	@Autowired
	public LoginService(
			UserRepository users,
			PasswordHasher passwordHasher,
			UserTotpRepository userTotps,
			TotpService totpService,
			@Autowired(required = false) ExpiringStore expiringStore) {
		this.users = users;
		this.passwordHasher = passwordHasher;
		this.userTotps = userTotps;
		this.totpService = totpService;
		this.expiringStore = expiringStore;
	}

	/**
	 * Verifies credentials. If TOTP is enabled and no second factor was provided,
	 * creates a short-lived MFA ticket and throws {@link LoginException#totpRequired(String)}.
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
			case DELETED -> throw LoginException.invalidCredentials();
			case ACTIVE -> {
				// fall through to the successful path below
			}
		}

		if (userTotps != null && user.getId() != null) {
			UserTotp totp = userTotps.findByUserId(user.getId()).orElse(null);
			if (totp != null && totp.isEnabled()) {
				verifySecondFactor(user, totp, request.totpCode(), request.recoveryKey());
			}
		}

		user.markLoggedInAt(Instant.now());
		log.info("Signed in account {}", user.getId());
		return user;
	}

	/**
	 * Completes second-factor sign in using a temporary MFA ticket, without requiring
	 * the password to be held in browser memory or re-transmitted.
	 */
	@Transactional
	public User loginWithMfa(MfaLoginRequest request) {
		if (expiringStore == null) {
			throw LoginException.mfaSessionExpired();
		}

		String key = "mfa:ticket:" + request.mfaTicket();
		String userIdStr = expiringStore.get(key).orElseThrow(LoginException::mfaSessionExpired);
		expiringStore.delete(key);

		long userId = Long.parseLong(userIdStr);
		User user = users.findById(userId).orElseThrow(LoginException::invalidCredentials);

		if (user.getStatus() != User.Status.ACTIVE) {
			throw LoginException.accountSuspended();
		}

		UserTotp totp = userTotps != null ? userTotps.findByUserId(userId).orElse(null) : null;
		if (totp == null || !totp.isEnabled()) {
			throw LoginException.invalidCredentials();
		}

		verifySecondFactor(user, totp, request.totpCode(), request.recoveryKey());
		user.markLoggedInAt(Instant.now());
		log.info("Signed in account {} via MFA ticket", user.getId());
		return user;
	}

	private void verifySecondFactor(User user, UserTotp totp, String totpCode, String recoveryKey) {
		if (recoveryKey != null && !recoveryKey.isBlank()) {
			if (totpService == null || !totpService.matchesRecoveryKey(
					totp.getRecoveryKeyHash(), totp.getRecoveryKeySalt(), recoveryKey)) {
				log.info("Rejected sign-in for account {}: invalid TOTP recovery key", user.getId());
				throw LoginException.invalidRecoveryKey();
			}
			totp.disable();
			log.info("Disabled TOTP via recovery key during sign-in for account {}", user.getId());
			return;
		}

		if (totpCode == null || totpCode.isBlank()) {
			String ticket = createMfaTicket(user.getId());
			throw LoginException.totpRequired(ticket);
		}

		if (totpService == null) {
			log.info("Rejected sign-in for account {}: invalid TOTP code", user.getId());
			throw LoginException.invalidTotpCode();
		}

		OptionalLong step = totpService.verifyCode(totp.getSecret(), totpCode, totp.getLastVerifiedStep());
		if (step.isEmpty()) {
			log.info("Rejected sign-in for account {}: invalid TOTP code", user.getId());
			throw LoginException.invalidTotpCode();
		}

		totp.setLastVerifiedStep(step.getAsLong());
	}

	private String createMfaTicket(long userId) {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		String ticket = ENCODER.encodeToString(bytes);
		if (expiringStore != null) {
			expiringStore.put("mfa:ticket:" + ticket, Long.toString(userId), MFA_TICKET_TTL);
		}
		return ticket;
	}

	/**
	 * The account a live session points at.
	 */
	@Transactional(readOnly = true)
	public User requireAccount(long userId) {
		User user = users.findById(userId).orElseThrow(LoginException::notSignedIn);

		if (user.getStatus() != User.Status.ACTIVE) {
			throw LoginException.accountSuspended();
		}
		return user;
	}
}
