package elec5619_lab07_group02.bookStore.util;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * An {@link ExpiringStore} in a HashMap, with a clock the test drives.
 *
 * <p>Time does not pass here on its own — {@link #advance} moves it. That is
 * the point: expiry is the behaviour worth testing, and against a real Redis
 * the only ways to test it are to sleep for the TTL or to shorten the TTL
 * until the test is no longer about the configured one. Here a test can say
 * "an hour goes by" in a microsecond, and say it exactly.
 *
 * <p>Expiry is lazy, the way Redis does it: a key past its time is not
 * removed by a timer, it is found dead on the next read.
 */
public final class FakeExpiringStore implements ExpiringStore {

	private record Entry(String value, Instant expiresAt) {
	}

	private record SetEntry(java.util.Set<String> members, Instant expiresAt) {
	}

	private final Map<String, Entry> entries = new HashMap<>();
	private final Map<String, SetEntry> sets = new HashMap<>();

	/** Fixed so failures read the same on every run and every machine. */
	private Instant now = Instant.parse("2026-01-01T00:00:00Z");

	@Override
	public void put(String key, String value, Duration ttl) {
		entries.put(key, new Entry(value, now.plus(ttl)));
	}

	@Override
	public Optional<String> get(String key) {
		return live(key).map(Entry::value);
	}

	@Override
	public Optional<String> getAndRefresh(String key, Duration ttl) {
		Optional<Entry> entry = live(key);
		entry.ifPresent(found -> entries.put(key, new Entry(found.value(), now.plus(ttl))));
		return entry.map(Entry::value);
	}

	@Override
	public void delete(String key) {
		entries.remove(key);
		sets.remove(key);
	}

	@Override
	public void addToSet(String key, String member, Duration ttl) {
		SetEntry current = liveSet(key).orElseGet(() -> new SetEntry(new LinkedHashSet<>(), null));
		current.members().add(member);
		sets.put(key, new SetEntry(current.members(), now.plus(ttl)));
	}

	@Override
	public void removeFromSet(String key, String member) {
		liveSet(key).ifPresent(entry -> {
			entry.members().remove(member);
			// Redis drops a set the moment its last member goes; a fake that
			// kept an empty one would hide leaks this is meant to catch.
			if (entry.members().isEmpty()) {
				sets.remove(key);
			}
		});
	}

	@Override
	public Set<String> members(String key) {
		return liveSet(key).map(entry -> Set.copyOf(entry.members())).orElseGet(Set::of);
	}

	// ---------- test-only, deliberately not on the interface ----------

	/** Moves the clock forward, so a test can outlive a TTL without waiting. */
	public void advance(Duration elapsed) {
		now = now.plus(elapsed);
	}

	/** What is left of a key's life, or empty if it has none left. */
	public Optional<Duration> timeToLive(String key) {
		return live(key).map(entry -> Duration.between(now, entry.expiresAt()));
	}

	/** Keys still alive — lets a test assert that nothing was left behind. */
	public Set<String> liveKeys() {
		Set<String> keys = new LinkedHashSet<>(entries.keySet());
		keys.removeIf(key -> live(key).isEmpty());
		sets.keySet().stream().filter(key -> liveSet(key).isPresent()).forEach(keys::add);
		return keys;
	}

	private Optional<SetEntry> liveSet(String key) {
		SetEntry entry = sets.get(key);
		if (entry == null) {
			return Optional.empty();
		}
		if (!entry.expiresAt().isAfter(now)) {
			sets.remove(key);
			return Optional.empty();
		}
		return Optional.of(entry);
	}

	private Optional<Entry> live(String key) {
		Entry entry = entries.get(key);
		if (entry == null) {
			return Optional.empty();
		}
		if (!entry.expiresAt().isAfter(now)) {
			entries.remove(key);
			return Optional.empty();
		}
		return Optional.of(entry);
	}
}
