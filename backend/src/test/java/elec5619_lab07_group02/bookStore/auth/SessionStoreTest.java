package elec5619_lab07_group02.bookStore.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.redis.test.autoconfigure.DataRedisTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseCookie;
import org.springframework.test.context.ActiveProfiles;

import elec5619_lab07_group02.bookStore.config.AppProperties;

/**
 * Runs against the Redis from docker-compose rather than a mock: the sliding
 * TTL is the whole point of this class, and a mock would assert nothing about
 * it.
 */
@DataRedisTest
@ActiveProfiles("test")
class SessionStoreTest {

	private static final Duration TTL = Duration.ofHours(1);
	private static final long USER_ID = 42L;

	@Autowired
	private StringRedisTemplate redis;

	private SessionStore store;
	private String token;

	@BeforeEach
	void setUp() {
		store = new SessionStore(
				redis, new AppProperties(null, null, null, new AppProperties.Session(TTL, false)));
		token = null;
	}

	@AfterEach
	void tearDown() {
		if (token != null) {
			store.destroy(token);
		}
	}

	private Long expiry() {
		return redis.getExpire("session:" + token);
	}

	@Test
	void resolvesANewSessionToItsUser() {
		token = store.create(USER_ID);

		assertThat(store.touch(token)).contains(USER_ID);
	}

	@Test
	void issuesADifferentTokenEachTime() {
		token = store.create(USER_ID);
		String other = store.create(USER_ID);

		assertThat(other).isNotEqualTo(token);
		store.destroy(other);
	}

	@Test
	void appliesTheConfiguredExpiry() {
		token = store.create(USER_ID);

		assertThat(expiry()).isNotNull().isPositive().isLessThanOrEqualTo(TTL.toSeconds());
	}

	@Test
	void pushesTheExpiryBackOutOnEveryTouch() {
		token = store.create(USER_ID);
		// Stand in for an hour nearly running out, without waiting for one.
		redis.expire("session:" + token, Duration.ofSeconds(5));
		assertThat(expiry()).isLessThanOrEqualTo(5);

		store.touch(token);

		assertThat(expiry()).isGreaterThan(TTL.toSeconds() - 60);
	}

	@Test
	void refusesAnUnknownToken() {
		assertThat(store.touch("not-a-real-token")).isEmpty();
	}

	@Test
	void refusesAMissingToken() {
		assertThat(store.touch(null)).isEmpty();
		assertThat(store.touch("  ")).isEmpty();
	}

	@Test
	void endsTheSessionOnDestroy() {
		String created = store.create(USER_ID);

		store.destroy(created);

		// Sign-out has to hold server-side, not merely ask the browser to forget.
		assertThat(store.touch(created)).isEqualTo(Optional.empty());
	}

	@Test
	void buildsACookieTheBrowserCannotReadOrLeakCrossSite() {
		ResponseCookie cookie = store.issueCookie("a-token");

		assertThat(cookie.getName()).isEqualTo(SessionStore.COOKIE_NAME);
		assertThat(cookie.getValue()).isEqualTo("a-token");
		assertThat(cookie.isHttpOnly()).isTrue();
		assertThat(cookie.getSameSite()).isEqualTo("Lax");
		assertThat(cookie.getPath()).isEqualTo("/");
		// Max-Age tracks the Redis TTL, so the two cannot drift apart.
		assertThat(cookie.getMaxAge()).isEqualTo(TTL);
	}

	@Test
	void buildsAnExpiredCookieToClearASession() {
		assertThat(store.clearCookie().getMaxAge()).isZero();
	}
}
