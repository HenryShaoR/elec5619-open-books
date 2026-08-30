package elec5619_lab07_group02.bookStore.util;

import java.time.Duration;
import java.util.Optional;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** The real thing: {@link ExpiringStore} over Redis, where a TTL is native. */
@Component
public class RedisExpiringStore implements ExpiringStore {

	private final StringRedisTemplate redis;

	public RedisExpiringStore(StringRedisTemplate redis) {
		this.redis = redis;
	}

	@Override
	public void put(String key, String value, Duration ttl) {
		redis.opsForValue().set(key, value, ttl);
	}

	@Override
	public Optional<String> get(String key) {
		return Optional.ofNullable(redis.opsForValue().get(key));
	}

	@Override
	public Optional<String> getAndRefresh(String key, Duration ttl) {
		// GETEX — a single round trip, so the read and the renewal cannot be
		// separated by the key expiring between them.
		return Optional.ofNullable(redis.opsForValue().getAndExpire(key, ttl));
	}

	@Override
	public void delete(String key) {
		redis.delete(key);
	}
}
