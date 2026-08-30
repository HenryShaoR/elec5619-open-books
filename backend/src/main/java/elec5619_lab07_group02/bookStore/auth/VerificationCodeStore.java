package elec5619_lab07_group02.bookStore.auth;

import java.security.SecureRandom;
import java.util.Locale;

import org.springframework.stereotype.Component;

import elec5619_lab07_group02.bookStore.config.AppProperties;
import elec5619_lab07_group02.bookStore.util.ExpiringStore;

/**
 * Registration codes, held in Redis for their short lifetime.
 *
 * <p>Redis rather than PostgreSQL because these entries are worthless once
 * they expire: its TTL removes them without a cleanup job, and an abandoned
 * sign-up leaves no row behind.
 */
@Component
public class VerificationCodeStore {

	private static final SecureRandom RANDOM = new SecureRandom();
	private static final String KEY_PREFIX = "register:code:";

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
	public String issue(String email) {
		String code = randomDigits(properties.registration().codeLength());
		store.put(key(email), code, properties.registration().codeTtl());
		return code;
	}

	/**
	 * Verifies a submitted code and consumes it on success.
	 *
	 * <p>Deleting on success makes the code single-use: replaying a code
	 * captured from the user's inbox does not work a second time.
	 */
	public boolean verifyAndConsume(String email, String code) {
		String stored = store.get(key(email)).orElse(null);
		if (stored == null || !stored.equals(code)) {
			return false;
		}
		store.delete(key(email));
		return true;
	}

	/** Discards any outstanding code, e.g. once the account exists. */
	public void discard(String email) {
		store.delete(key(email));
	}

	/** Normalised so Alice@x.com and alice@x.com share one code. */
	private static String key(String email) {
		return KEY_PREFIX + email.toLowerCase(Locale.ROOT);
	}

	private static String randomDigits(int length) {
		StringBuilder digits = new StringBuilder(length);
		for (int i = 0; i < length; i++) {
			digits.append(RANDOM.nextInt(10));
		}
		return digits.toString();
	}
}
