package elec5619_lab07_group02.bookStore.model;

/**
 * What a verification code is good for.
 *
 * <p>The prefix keeps each purpose in its own corner of Redis, and that
 * separation is the point: without it, a code emailed to confirm a new
 * sign-up would also open the "choose a new password" door on an existing
 * account. A code should only ever do the one thing it was sent to do.
 */
public enum CodePurpose {

	REGISTRATION("register:code:"),

	PASSWORD_RESET("password-reset:code:");

	private final String keyPrefix;

	CodePurpose(String keyPrefix) {
		this.keyPrefix = keyPrefix;
	}

	public String keyPrefix() {
		return keyPrefix;
	}
}
