package elec5619_lab07_group02.bookStore.auth;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import elec5619_lab07_group02.bookStore.config.AppProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Signed-in sessions, held in Redis for as long as the user keeps using them.
 *
 * <p>Redis rather than a database table: a session is worth nothing once it
 * expires, and its TTL is exactly the behaviour wanted here — no expiry column
 * to compare against, no cleanup job for the rows nobody revisits. It also
 * makes sign-out real, since deleting the key ends the session server-side
 * rather than merely asking the browser to forget it.
 *
 * <p>The expiry <em>slides</em>: {@link #touch} renews the full TTL on every
 * request, so an hour of inactivity ends a session but an hour of use does
 * not. The cookie is built here too, so its Max-Age can never drift away from
 * the TTL of the key it points at.
 */
@Component
public class SessionStore {

	static final String COOKIE_NAME = "openbook_session";
	private static final String KEY_PREFIX = "session:";

	/** 256 bits from SecureRandom: the token is the only thing guarding an account. */
	private static final int TOKEN_BYTES = 32;

	private static final SecureRandom RANDOM = new SecureRandom();
	private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

	private final StringRedisTemplate redis;
	private final AppProperties properties;

	public SessionStore(StringRedisTemplate redis, AppProperties properties) {
		this.redis = redis;
		this.properties = properties;
	}

	/** Opens a session for {@code userId} and returns its token. */
	public String create(long userId) {
		byte[] bytes = new byte[TOKEN_BYTES];
		RANDOM.nextBytes(bytes);
		String token = ENCODER.encodeToString(bytes);

		redis.opsForValue().set(key(token), Long.toString(userId), ttl());
		return token;
	}

	/**
	 * Reads the session behind a token and pushes its expiry back out to the
	 * full TTL.
	 *
	 * <p>One GETEX round trip rather than a read followed by a write, so a
	 * session cannot expire in the gap between the two.
	 *
	 * @return the signed-in user's id, or empty if the token is unknown or
	 *         has expired
	 */
	public Optional<Long> touch(String token) {
		if (token == null || token.isBlank()) {
			return Optional.empty();
		}

		String userId = redis.opsForValue().getAndExpire(key(token), ttl());
		return userId == null ? Optional.empty() : Optional.of(Long.valueOf(userId));
	}

	/** Ends the session now — sign-out has to hold even if the cookie survives. */
	public void destroy(String token) {
		if (token != null && !token.isBlank()) {
			redis.delete(key(token));
		}
	}

	/** The session cookie, with a Max-Age renewed in step with the Redis key. */
	public ResponseCookie issueCookie(String token) {
		return baseCookie(token).maxAge(ttl()).build();
	}

	/** An already-expired cookie, to drop a session the server no longer holds. */
	public ResponseCookie clearCookie() {
		return baseCookie("").maxAge(0).build();
	}

	public static Optional<String> readCookie(HttpServletRequest request) {
		Cookie[] cookies = request.getCookies();
		if (cookies == null) {
			return Optional.empty();
		}

		for (Cookie cookie : cookies) {
			if (COOKIE_NAME.equals(cookie.getName())) {
				return Optional.ofNullable(cookie.getValue());
			}
		}
		return Optional.empty();
	}

	private ResponseCookie.ResponseCookieBuilder baseCookie(String value) {
		return ResponseCookie.from(COOKIE_NAME, value)
				// HttpOnly: no script can read the token, so an XSS bug cannot
				// walk off with a live session.
				.httpOnly(true)
				.secure(properties.session().cookieSecure())
				.path("/")
				// Lax still sends the cookie on ordinary navigation, but not on
				// a cross-site POST, which is the CSRF case that matters here.
				.sameSite("Lax");
	}

	private Duration ttl() {
		return properties.session().ttl();
	}

	private static String key(String token) {
		return KEY_PREFIX + token;
	}
}
