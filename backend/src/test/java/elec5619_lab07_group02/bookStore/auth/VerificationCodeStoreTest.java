package elec5619_lab07_group02.bookStore.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.redis.test.autoconfigure.DataRedisTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;

import elec5619_lab07_group02.bookStore.config.AppProperties;

/**
 * Runs against the Redis from docker-compose rather than a mock — the TTL and
 * the delete-on-use behaviour are the whole point of this class, and a mock
 * would assert nothing about either.
 *
 * <p>{@code @DataRedisTest} keeps the datasource out of the context, so this
 * needs no database.
 */
@DataRedisTest
@ActiveProfiles("test")
class VerificationCodeStoreTest {

	private static final Duration TTL = Duration.ofMinutes(5);

	@Autowired
	private StringRedisTemplate redis;

	private VerificationCodeStore store;
	private String email;

	@BeforeEach
	void setUp() {
		store = new VerificationCodeStore(
				redis, new AppProperties(null, null, new AppProperties.Registration(TTL, 6), null));
		email = "user-" + UUID.randomUUID() + "@example.test";
	}

	@AfterEach
	void tearDown() {
		store.discard(email);
	}

	@Test
	void issuesACodeOfTheConfiguredLength() {
		assertThat(store.issue(email)).hasSize(6).containsOnlyDigits();
	}

	@Test
	void acceptsTheIssuedCode() {
		String code = store.issue(email);

		assertThat(store.verifyAndConsume(email, code)).isTrue();
	}

	@Test
	void rejectsAWrongCode() {
		String code = store.issue(email);
		String wrong = code.equals("000000") ? "111111" : "000000";

		assertThat(store.verifyAndConsume(email, wrong)).isFalse();
	}

	@Test
	void rejectsAnyCodeWhenNoneWasIssued() {
		assertThat(store.verifyAndConsume(email, "123456")).isFalse();
	}

	@Test
	void acceptsACodeOnlyOnce() {
		String code = store.issue(email);

		assertThat(store.verifyAndConsume(email, code)).isTrue();
		// A code lifted from the inbox must not work a second time.
		assertThat(store.verifyAndConsume(email, code)).isFalse();
	}

	@Test
	void appliesTheConfiguredExpiry() {
		store.issue(email);

		Long ttlSeconds = redis.getExpire("register:code:" + email);

		assertThat(ttlSeconds).isNotNull().isPositive().isLessThanOrEqualTo(TTL.toSeconds());
	}

	@Test
	void reissuingInvalidatesThePreviousCode() {
		String first = store.issue(email);
		String second = store.issue(email);

		if (!first.equals(second)) {
			assertThat(store.verifyAndConsume(email, first)).isFalse();
		}
		assertThat(store.verifyAndConsume(email, second)).isTrue();
	}

	@Test
	void treatsAddressCaseInsensitively() {
		String code = store.issue("Alice@Example.Test");

		// Same account, so the code issued for one spelling must verify the other.
		assertThat(store.verifyAndConsume("alice@example.test", code)).isTrue();
	}

	@Test
	void discardRemovesAnOutstandingCode() {
		String code = store.issue(email);

		store.discard(email);

		assertThat(store.verifyAndConsume(email, code)).isFalse();
	}
}
