package elec5619_lab07_group02.bookStore.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.request.RegisterRequest;
import elec5619_lab07_group02.bookStore.exception.RegistrationException;
import elec5619_lab07_group02.bookStore.model.CodePurpose;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import elec5619_lab07_group02.bookStore.security.PasswordHasher;
import elec5619_lab07_group02.bookStore.security.VerificationCodeStore;

/**
 * Two-step sign-up: email a code, then create the account once it comes back.
 *
 * <p>Nothing is written to PostgreSQL until the code is verified, so an
 * abandoned sign-up leaves no half-made account behind — which is also why
 * the users table has no email_verified column.
 */
@Service
public class RegisterService {

	private static final Logger log = LoggerFactory.getLogger(RegisterService.class);

	private final UserRepository users;
	private final VerificationCodeStore codes;
	private final PasswordHasher passwordHasher;
	private final EmailService emailService;

	public RegisterService(
			UserRepository users,
			VerificationCodeStore codes,
			PasswordHasher passwordHasher,
			EmailService emailService) {
		this.users = users;
		this.codes = codes;
		this.passwordHasher = passwordHasher;
		this.emailService = emailService;
	}

	/**
	 * Step 1 — issues a code and emails it.
	 *
	 * <p>Rejecting an address that is already registered tells an attacker
	 * which emails have accounts. That is accepted here because the sign-in
	 * page has to give the same answer anyway, and silently pretending to
	 * send a code strands a real user who simply forgot they had signed up.
	 */
	public void sendCode(String email) {
		if (users.existsByEmailIgnoringCase(email)) {
			throw RegistrationException.emailAlreadyRegistered();
		}

		String code = codes.issue(CodePurpose.REGISTRATION, email);
		emailService.sendVerificationCode(email, null, code);
		log.info("Issued registration code for {}", email);
	}

	/**
	 * Step 2 — verifies the code and creates the account.
	 *
	 * @return the newly created user
	 */
	@Transactional
	public User register(RegisterRequest request) {
		if (!codes.verifyAndConsume(CodePurpose.REGISTRATION, request.email(), request.code())) {
			throw RegistrationException.invalidCode();
		}

		// Re-check inside the transaction: the address may have been claimed
		// between the code being issued and this call arriving.
		if (users.existsByEmailIgnoringCase(request.email())) {
			throw RegistrationException.emailAlreadyRegistered();
		}

		PasswordHasher.Hashed hashed = passwordHasher.hash(request.password());

		User user = new User(
				request.email(), hashed.hash(), hashed.salt(), request.username().trim());

		try {
			User saved = users.saveAndFlush(user);
			log.info("Registered account {} for {}", saved.getId(), saved.getEmail());
			return saved;
		} catch (DataIntegrityViolationException e) {
			// Two concurrent registrations for one address: the unique index
			// is the real arbiter, and the loser lands here.
			throw RegistrationException.emailAlreadyRegistered();
		}
	}
}
