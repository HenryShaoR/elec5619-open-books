package elec5619_lab07_group02.bookStore.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class RedisExpiringStoreTest {

	private StringRedisTemplate redis;
	private ValueOperations<String, String> valOps;
	private SetOperations<String, String> setOps;
	private RedisExpiringStore store;

	@BeforeEach
	@SuppressWarnings("unchecked")
	void setUp() {
		redis = mock(StringRedisTemplate.class);
		valOps = mock(ValueOperations.class);
		setOps = mock(SetOperations.class);
		when(redis.opsForValue()).thenReturn(valOps);
		when(redis.opsForSet()).thenReturn(setOps);
		store = new RedisExpiringStore(redis);
	}

	@Test
	void putSetsValueWithTtl() {
		Duration ttl = Duration.ofMinutes(5);
		store.put("key1", "val1", ttl);
		verify(valOps).set("key1", "val1", ttl);
	}

	@Test
	void getReturnsOptionalOfValue() {
		when(valOps.get("key1")).thenReturn("val1");
		assertThat(store.get("key1")).contains("val1");

		when(valOps.get("key2")).thenReturn(null);
		assertThat(store.get("key2")).isEmpty();
	}

	@Test
	void getAndRefreshReturnsOptionalAndRenews() {
		Duration ttl = Duration.ofMinutes(10);
		when(valOps.getAndExpire("key1", ttl)).thenReturn("val1");
		assertThat(store.getAndRefresh("key1", ttl)).contains("val1");

		when(valOps.getAndExpire("key2", ttl)).thenReturn(null);
		assertThat(store.getAndRefresh("key2", ttl)).isEmpty();
	}

	@Test
	void deleteDelegatesToRedis() {
		store.delete("key1");
		verify(redis).delete("key1");
	}

	@Test
	void addToSetAddsMemberAndSetsTtl() {
		Duration ttl = Duration.ofMinutes(15);
		store.addToSet("setKey", "member1", ttl);
		verify(setOps).add("setKey", "member1");
		verify(redis).expire("setKey", ttl);
	}

	@Test
	void removeFromSetDelegatesToRedis() {
		store.removeFromSet("setKey", "member1");
		verify(setOps).remove("setKey", "member1");
	}

	@Test
	void membersReturnsSetOrEmptyWhenNull() {
		when(setOps.members("setKey")).thenReturn(Set.of("m1", "m2"));
		assertThat(store.members("setKey")).containsExactlyInAnyOrder("m1", "m2");

		when(setOps.members("emptySet")).thenReturn(null);
		assertThat(store.members("emptySet")).isEmpty();
	}
}
