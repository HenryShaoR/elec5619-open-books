package elec5619_lab07_group02.bookStore.security;

import java.util.Optional;

import org.springframework.graphql.server.WebGraphQlInterceptor;
import org.springframework.graphql.server.WebGraphQlRequest;
import org.springframework.graphql.server.WebGraphQlResponse;
import org.springframework.http.HttpCookie;
import org.springframework.stereotype.Component;

import reactor.core.publisher.Mono;

/**
 * Propagates the active user's ID into the GraphQLContext for authenticated queries.
 */
@Component
public class SessionGraphQlInterceptor implements WebGraphQlInterceptor {

    private final SessionStore sessions;

    public SessionGraphQlInterceptor(SessionStore sessions) {
        this.sessions = sessions;
    }

    @Override
    public Mono<WebGraphQlResponse> intercept(WebGraphQlRequest request, Chain chain) {
        HttpCookie cookie = request.getCookies().getFirst(SessionStore.COOKIE_NAME);
        String token = (cookie != null) ? cookie.getValue() : null;

        if (token != null && !token.isBlank()) {
            Optional<Long> userId = sessions.touch(token);
            if (userId.isPresent()) {
                request.configureExecutionInput((executionInput, builder) ->
                        builder.graphQLContext(context -> {
                            context.put(SessionInterceptor.USER_ID_ATTRIBUTE, userId.get());
                            context.put("userId", userId.get());
                        }).build()
                );
            }
        }

        return chain.next(request);
    }
}
