package elec5619_lab07_group02.bookStore.security;

import java.security.SecureRandom;
import java.util.Locale;

import org.springframework.stereotype.Component;

import elec5619_lab07_group02.bookStore.config.AppProperties;
import elec5619_lab07_group02.bookStore.model.CodePurpose;
import elec5619_lab07_group02.bookStore.util.ExpiringStore;

/**
 * Short-lived codes emailed to prove someone reads a given inbox.
 *
 * <p>Shared by sign-up and password reset, which need the same thing: a code
 * that expires on its own and works once. They stay apart in the key space
 * (see {@link CodePurpose}), so a code issued for one can never be spent on
 * the other.
 *
 * <p>Redis rather than PostgreSQL because these entries are worthless once
 * they expire: its TTL removes them without a cleanup job, and an abandoned
 * sign-up leaves no row behind.
 */
@Component
public class VerificationCodeStore {

	private static final SecureRandom RANDOM = new SecureRandom();

	private final ExpiringStore store;
	private final AppProperties properties;

	public VerificationCodeStore(ExpiringStore store, AppProperties properties) {
		this.store = store;
		this.properties = properties;
	}

	/**
	 * Generates a code for {@code email} and stores it under the configured TTL.
	 *
	 * <p>Re-issuing overwrites the previous code, so asking for a second one
	 * invalidates the first rather than leaving two valid codes in play.
	 */
	public String issue(CodePurpose purpose, String email) {
		String code = randomDigits(properties.verification().codeLength());
		store.put(key(purpose, email), code, properties.verification().codeTtl());
		return code;
	}

	/**
	 * Verifies a submitted code and consumes it on success.
	 *
	 * <p>Deleting on success makes the code single-use: replaying a code
	 * captured from the user's inbox does not work a second time.
	 */
	public boolean verifyAndConsume(CodePurpose purpose, String email, String code) {
		String stored = store.get(key(purpose, email)).orElse(null);
		if (stored == null || !stored.equals(code)) {
			return false;
		}
		store.delete(key(purpose, email));
		return true;
	}

	/** Discards any outstanding code, e.g. once the account exists. */
	public void discard(CodePurpose purpose, String email) {
		store.delete(key(purpose, email));
	}

	/** Normalised so Alice@x.com and alice@x.com share one code. */
	private static String key(CodePurpose purpose, String email) {
		return purpose.keyPrefix() + email.toLowerCase(Locale.ROOT);
	}

	private static String randomDigits(int length) {
		StringBuilder digits = new StringBuilder(length);
		for (int i = 0; i < length; i++) {
			digits.append(RANDOM.nextInt(10));
		}
		return digits.toString();
	}
}
