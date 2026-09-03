package elec5619_lab07_group02.bookStore.service;

/**
 * Outgoing transactional email for the authentication flows.
 *
 * <p>Implementations send asynchronously: callers must not assume the message
 * has left the building when the method returns. Registration therefore
 * succeeds even if SMTP is down, and the user can ask for a fresh link.
 */
public interface EmailService {

	/**
	 * Emails the short code that confirms the address given at registration.
	 *
	 * @param to       recipient address
	 * @param username name to greet the recipient by; may be null or blank
	 * @param code     the code, held in Redis only until it expires
	 */
	void sendVerificationCode(String to, String username, String code);

	/**
	 * Emails the short code that authorises choosing a new password.
	 *
	 * <p>A code rather than a link, so reset has the same shape as sign-up:
	 * nothing is kept but a Redis entry that expires on its own, and there is
	 * no token table to store or sweep.
	 *
	 * @param to       recipient address
	 * @param username name to greet the recipient by; may be null or blank
	 * @param code     the code, held in Redis only until it expires
	 */
	void sendPasswordResetCode(String to, String username, String code);
}
