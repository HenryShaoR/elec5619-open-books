package elec5619_lab07_group02.bookStore.security;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import elec5619_lab07_group02.bookStore.config.AppProperties;
import elec5619_lab07_group02.bookStore.util.ExpiringStore;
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

	public static final String COOKIE_NAME = "openbook_session";
	private static final String KEY_PREFIX = "session:";

	/**
	 * Secondary index (user_id -> set of active tokens).
	 *
	 * <p>Lets us revoke every session belonging to an account in one go — when
	 * an account is suspended or a password is reset, allowing existing cookies
	 * to keep working until they idle out would defeat the purpose.
	 */
	private static final String INDEX_PREFIX = "auth:session:user:";

	/** 256 bits from SecureRandom: the token is the only thing guarding an account. */
	private static final int TOKEN_BYTES = 32;

	private static final SecureRandom RANDOM = new SecureRandom();
	private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

	private final ExpiringStore store;
	private final AppProperties properties;

	public SessionStore(ExpiringStore store, AppProperties properties) {
		this.store = store;
		this.properties = properties;
	}

	/** Opens a session for {@code userId} and returns its token. */
	public String create(long userId) {
		byte[] bytes = new byte[TOKEN_BYTES];
		RANDOM.nextBytes(bytes);
		String token = ENCODER.encodeToString(bytes);

		store.put(key(token), Long.toString(userId), ttl());
		store.addToSet(indexKey(userId), token, ttl());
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

		Optional<Long> userId = store.getAndRefresh(key(token), ttl()).map(Long::valueOf);
		// The index has to outlive the sessions it lists, so its expiry moves
		// with theirs rather than counting down from sign-in.
		userId.ifPresent(id -> store.addToSet(indexKey(id), token, ttl()));
		return userId;
	}

	/** Ends the session now — sign-out has to hold even if the cookie survives. */
	public void destroy(String token) {
		if (token == null || token.isBlank()) {
			return;
		}

		// Read the owner first so the token can be taken out of their index;
		// left behind, dead tokens would pile up there for the whole TTL.
		store.get(key(token))
				.ifPresent(userId -> store.removeFromSet(indexKey(Long.valueOf(userId)), token));
		store.delete(key(token));
	}

	/**
	 * Ends every session this account has, everywhere.
	 *
	 * <p>What makes suspending an account and resetting a password bite now
	 * rather than whenever each cookie happens to idle out. Both are things
	 * you do because access needs to stop, and a session that outlives them by
	 * an hour is the session you were worried about.
	 *
	 * @return how many sessions were ended
	 */
	public int destroyAllFor(long userId) {
		Set<String> tokens = store.members(indexKey(userId));
		tokens.forEach(token -> store.delete(key(token)));
		store.delete(indexKey(userId));
		return tokens.size();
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

	private static String indexKey(long userId) {
		return INDEX_PREFIX + userId;
	}
}
