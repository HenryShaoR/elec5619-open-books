package elec5619_lab07_group02.bookStore.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.request.ResetPasswordRequest;
import elec5619_lab07_group02.bookStore.exception.PasswordResetException;
import elec5619_lab07_group02.bookStore.model.CodePurpose;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import elec5619_lab07_group02.bookStore.security.PasswordHasher;
import elec5619_lab07_group02.bookStore.security.SessionStore;
import elec5619_lab07_group02.bookStore.security.VerificationCodeStore;

/**
 * Two-step password reset, built on the same emailed code as sign-up.
 *
 * <p>Nothing is written to PostgreSQL until the code comes back, and the code
 * itself only ever lives in Redis — so there is no reset-token table, nothing
 * to sweep, and an abandoned reset leaves no trace.
 *
 * <p>Unlike sign-up, this flow never says whether an address has an account.
 * Sign-up has to reject a taken address, so it cannot avoid the disclosure;
 * here nobody is waiting on that answer, so an unknown address gets the same
 * 202 and no email. That keeps "does this person have an account" out of a
 * form anyone on the internet can submit.
 */
@Service
public class PasswordResetService {

	private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

	private final UserRepository users;
	private final VerificationCodeStore codes;
	private final PasswordHasher passwordHasher;
	private final EmailService emailService;
	private final SessionStore sessions;

	public PasswordResetService(
			UserRepository users,
			VerificationCodeStore codes,
			PasswordHasher passwordHasher,
			EmailService emailService,
			SessionStore sessions) {
		this.users = users;
		this.codes = codes;
		this.passwordHasher = passwordHasher;
		this.emailService = emailService;
		this.sessions = sessions;
	}

	/**
	 * Step 1 — emails a code, if there is anyone to email.
	 *
	 * <p>Returns quietly either way. The caller cannot tell the cases apart
	 * and neither can the person filling in the form.
	 */
	@Transactional(readOnly = true)
	public void sendCode(String email) {
		User user = users.findByEmailIgnoringCase(email).orElse(null);

		if (user == null) {
			log.info("Password reset asked for an address with no account");
			return;
		}

		// A suspended or deleted account must not be handed a way back in.
		if (user.getStatus() != User.Status.ACTIVE) {
			log.info("Password reset refused for account {}: status {}", user.getId(), user.getStatus());
			return;
		}

		String code = codes.issue(CodePurpose.PASSWORD_RESET, email);
		emailService.sendPasswordResetCode(email, user.getUsername(), code);
		log.info("Issued password reset code for account {}", user.getId());
	}

	/**
	 * Step 2 — checks the code and replaces the password.
	 *
	 * @throws PasswordResetException if the code is wrong, expired, or belongs
	 *                                to no account
	 */
	@Transactional
	public void reset(ResetPasswordRequest request) {
		if (!codes.verifyAndConsume(CodePurpose.PASSWORD_RESET, request.email(), request.code())) {
			throw PasswordResetException.invalidCode();
		}

		// The code is spent by now either way, so a missing or suspended
		// account here costs the caller a fresh code rather than a retry.
		User user = users.findByEmailIgnoringCase(request.email())
				.filter(found -> found.getStatus() == User.Status.ACTIVE)
				.orElseThrow(PasswordResetException::invalidCode);

		PasswordHasher.Hashed hashed = passwordHasher.hash(request.password());
		user.changePassword(hashed.hash(), hashed.salt());

		// If the reset happened because somebody else had got in, leaving their
		// session alive would defeat the point of changing the password.
		int ended = sessions.destroyAllFor(user.getId());

		log.info("Reset the password on account {} and ended {} session(s)", user.getId(), ended);
	}
}
