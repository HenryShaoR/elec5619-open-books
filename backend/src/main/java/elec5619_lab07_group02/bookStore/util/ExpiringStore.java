package elec5619_lab07_group02.bookStore.util;

import java.time.Duration;
import java.util.Optional;

/**
 * The slice of Redis this application actually uses: string values that go
 * away on their own.
 *
 * <p>It exists so the callers can be tested without a Redis to talk to.
 * Spring's ValueOperations has 43 methods and this application calls three of
 * them; a fake of the narrow thing is a few lines, while a fake of the wide
 * one would be forty stubs saying "we never call this".
 *
 * <p>Expiry is the whole point. Anything stored here is worthless once its
 * time is up — a verification code, a session — so it is the store's job to
 * forget it, not a cleanup job's.
 */
public interface ExpiringStore {

	/** Stores {@code value} under {@code key} for {@code ttl}, replacing whatever was there. */
	void put(String key, String value, Duration ttl);

	/** The live value, or empty if the key is unknown or its time is up. */
	Optional<String> get(String key);

	/**
	 * Reads a value and pushes its expiry back out to a full {@code ttl}.
	 *
	 * <p>One operation rather than a read followed by a write, so a key
	 * cannot expire in the gap between the two.
	 */
	Optional<String> getAndRefresh(String key, Duration ttl);

	/** Forgets the key now, ahead of its expiry. */
	void delete(String key);
}
