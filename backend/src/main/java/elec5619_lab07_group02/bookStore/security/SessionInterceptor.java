package elec5619_lab07_group02.bookStore.security;

import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Keeps a session alive for as long as its owner is active.
 *
 * <p>Runs ahead of every {@code /api/**} handler and renews the TTL, which is
 * what makes the expiry idle-based rather than absolute. It never rejects a
 * request — guarding an endpoint is the endpoint's business; this only
 * publishes who is calling, under {@link #USER_ID_ATTRIBUTE}.
 */
@Component
public class SessionInterceptor implements HandlerInterceptor {

	/** Request attribute holding the signed-in user's id, absent when nobody is. */
	public static final String USER_ID_ATTRIBUTE = "openbook.session.userId";

	private final SessionStore sessions;

	public SessionInterceptor(SessionStore sessions) {
		this.sessions = sessions;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		String token = SessionStore.readCookie(request).orElse(null);
		if (token == null) {
			return true;
		}

		Optional<Long> userId = sessions.touch(token);
		if (userId.isEmpty()) {
			// Expired, or signed out from somewhere else: take the dead cookie
			// off the browser rather than sending it back on every request.
			response.addHeader(HttpHeaders.SET_COOKIE, sessions.clearCookie().toString());
			return true;
		}

		request.setAttribute(USER_ID_ATTRIBUTE, userId.get());
		// touch() moved the key's expiry; move the browser's copy with it, or
		// the cookie would die an hour after sign-in however active the user is.
		response.addHeader(HttpHeaders.SET_COOKIE, sessions.issueCookie(token).toString());
		return true;
	}
}
