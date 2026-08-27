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
	 * Emails a link that confirms the address given at registration.
	 *
	 * @param to          recipient address
	 * @param displayName name to greet the recipient by
	 * @param token       raw (unhashed) token — only the hash is stored in the
	 *                    database, so this is the one chance to send it
	 */
	void sendVerificationEmail(String to, String displayName, String token);

	/**
	 * Emails a link that lets the recipient choose a new password.
	 *
	 * @param to          recipient address
	 * @param displayName name to greet the recipient by
	 * @param token       raw (unhashed) token, as above
	 */
	void sendPasswordResetEmail(String to, String displayName, String token);
}
