package elec5619_lab07_group02.bookStore.dto.request;

/**
 * What a <em>new</em> password has to look like, in one place.
 *
 * <p>Sign-up and password reset both choose a new password, so both enforce
 * these. {@code LoginRequest} deliberately does not: those rules describe what
 * a new password must be, and applying them at sign-in would lock out an
 * account made under an older policy.
 *
 * <p>Plain constants rather than a custom annotation because {@code @Pattern}
 * needs its {@code regexp} at compile time, and a {@code static final String}
 * is the simplest thing that satisfies that.
 */
public final class PasswordRules {

	/**
	 * Four lookaheads require one of each character class, then the body
	 * restricts the alphabet to printable ASCII — so no spaces and nothing
	 * outside it.
	 *
	 * <p>The browser cannot import this, so {@code src/api/validation.ts}
	 * carries the same expression. Change one and change the other, or a form
	 * starts accepting what the API will reject.
	 */
	public static final String PATTERN =
			"^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[!-/:-@\\[-`{-~])[!-~]+$";

	public static final String MESSAGE =
			"Needs an uppercase letter, a lowercase letter, a number and a symbol";

	public static final int MIN_LENGTH = 8;

	public static final int MAX_LENGTH = 128;

	private PasswordRules() {
	}
}
