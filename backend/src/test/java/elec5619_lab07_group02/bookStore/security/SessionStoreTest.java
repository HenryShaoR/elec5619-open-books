package elec5619_lab07_group02.bookStore.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

import elec5619_lab07_group02.bookStore.config.AppProperties;
import elec5619_lab07_group02.bookStore.util.FakeExpiringStore;

/**
 * Runs against {@link FakeExpiringStore} rather than a Redis on localhost.
 *
 * <p>The sliding expiry is the whole point of this class, and the fake's
 * clock is what lets a test say "fifty-nine minutes of use, then an hour
 * idle" without either sleeping or shrinking the TTL until the test is no
 * longer about the configured one.
 */
class SessionStoreTest {

	private static final Duration TTL = Duration.ofHours(1);
	private static final long USER_ID = 42L;

	private FakeExpiringStore redis;
	private SessionStore store;

	@BeforeEach
	void setUp() {
		redis = new FakeExpiringStore();
		store = new SessionStore(
				redis, new AppProperties(null, null, null, new AppProperties.Session(TTL, false)));
	}

	@Test
	void resolvesANewSessionToItsUser() {
		String token = store.create(USER_ID);

		assertThat(store.touch(token)).contains(USER_ID);
	}

	@Test
	void issuesADifferentTokenEachTime() {
		assertThat(store.create(USER_ID)).isNotEqualTo(store.create(USER_ID));
	}

	@Test
	void appliesTheConfiguredExpiry() {
		String token = store.create(USER_ID);

		assertThat(redis.timeToLive("session:" + token)).hasValue(TTL);
	}

	@Test
	void endsASessionLeftIdleForLongerThanTheTtl() {
		String token = store.create(USER_ID);

		redis.advance(TTL.plusSeconds(1));

		assertThat(store.touch(token)).isEmpty();
	}

	@Test
	void keepsASessionAliveIndefinitelyWhileItIsBeingUsed() {
		String token = store.create(USER_ID);

		// Four hours of activity, touched just before each hour runs out. An
		// absolute expiry would have ended this session three hours ago.
		for (int hour = 0; hour < 4; hour++) {
			redis.advance(TTL.minusMinutes(1));
			assertThat(store.touch(token)).contains(USER_ID);
		}

		assertThat(store.touch(token)).contains(USER_ID);
	}

	@Test
	void pushesTheExpiryBackOutOnEveryTouch() {
		String token = store.create(USER_ID);
		redis.advance(TTL.minusMinutes(5));
		assertThat(redis.timeToLive("session:" + token)).hasValue(Duration.ofMinutes(5));

		store.touch(token);

		assertThat(redis.timeToLive("session:" + token)).hasValue(TTL);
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
		String token = store.create(USER_ID);

		store.destroy(token);

		// Sign-out has to hold server-side, not merely ask the browser to forget.
		assertThat(store.touch(token)).isEmpty();
		assertThat(redis.liveKeys()).isEmpty();
	}

	@Test
	void leavesOtherSessionsAloneOnDestroy() {
		String mine = store.create(USER_ID);
		String theirs = store.create(7L);

		store.destroy(mine);

		assertThat(store.touch(theirs)).contains(7L);
	}

	@Test
	void buildsACookieTheBrowserCannotReadOrLeakCrossSite() {
		ResponseCookie cookie = store.issueCookie("a-token");

		assertThat(cookie.getName()).isEqualTo(SessionStore.COOKIE_NAME);
		assertThat(cookie.getValue()).isEqualTo("a-token");
		assertThat(cookie.isHttpOnly()).isTrue();
		assertThat(cookie.getSameSite()).isEqualTo("Lax");
		assertThat(cookie.getPath()).isEqualTo("/");
		// Max-Age tracks the TTL, so cookie and key cannot drift apart.
		assertThat(cookie.getMaxAge()).isEqualTo(TTL);
	}

	@Test
	void buildsAnExpiredCookieToClearASession() {
		assertThat(store.clearCookie().getMaxAge()).isZero();
	}

	@Test
	void destroysEverySessionForAUser() {
		String session1 = store.create(10L);
		String session2 = store.create(10L);
		String otherUserSession = store.create(20L);

		int destroyed = store.destroyAllFor(10L);

		assertThat(destroyed).isEqualTo(2);
		assertThat(store.touch(session1)).isEmpty();
		assertThat(store.touch(session2)).isEmpty();
		assertThat(store.touch(otherUserSession)).contains(20L);
	}

	@Test
	void destroyDoesNothingOnNullOrBlankToken() {
		store.destroy(null);
		store.destroy("");
		store.destroy("   ");
		// No exceptions, no store calls
		assertThat(redis.liveKeys()).isEmpty();
	}

	@Test
	void readCookieExtractsSessionCookie() {
		jakarta.servlet.http.HttpServletRequest request = org.mockito.Mockito.mock(jakarta.servlet.http.HttpServletRequest.class);

		// Null cookies
		when(request.getCookies()).thenReturn(null);
		assertThat(SessionStore.readCookie(request)).isEmpty();

		// Other cookies
		jakarta.servlet.http.Cookie other = new jakarta.servlet.http.Cookie("other_cookie", "123");
		when(request.getCookies()).thenReturn(new jakarta.servlet.http.Cookie[] { other });
		assertThat(SessionStore.readCookie(request)).isEmpty();

		// Matching cookie
		jakarta.servlet.http.Cookie sessionCookie = new jakarta.servlet.http.Cookie(SessionStore.COOKIE_NAME, "valid-token");
		when(request.getCookies()).thenReturn(new jakarta.servlet.http.Cookie[] { other, sessionCookie });
		assertThat(SessionStore.readCookie(request)).contains("valid-token");

		// Matching cookie with null value
		jakarta.servlet.http.Cookie nullValCookie = new jakarta.servlet.http.Cookie(SessionStore.COOKIE_NAME, null);
		when(request.getCookies()).thenReturn(new jakarta.servlet.http.Cookie[] { nullValCookie });
		assertThat(SessionStore.readCookie(request)).isEmpty();
	}
}
