package elec5619_lab07_group02.bookStore.email;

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
	 * Emails a link that lets the recipient choose a new password.
	 *
	 * @param to          recipient address
	 * @param username name to greet the recipient by
	 * @param token    raw (unhashed) token — only its hash is stored
	 */
	void sendPasswordResetEmail(String to, String username, String token);
}
