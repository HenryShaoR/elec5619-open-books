package elec5619_lab07_group02.bookStore.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import java.net.URI;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.graphql.server.WebGraphQlInterceptor;
import org.springframework.graphql.server.WebGraphQlRequest;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpHeaders;
import org.springframework.util.LinkedMultiValueMap;
import reactor.core.publisher.Mono;

class SessionGraphQlInterceptorTest {
    private final SessionStore sessions = mock(SessionStore.class);
    private final SessionGraphQlInterceptor interceptor = new SessionGraphQlInterceptor(sessions);

    private WebGraphQlRequest request(String token) {
        var cookies = new LinkedMultiValueMap<String, HttpCookie>();
        if (token != null) cookies.add(SessionStore.COOKIE_NAME, new HttpCookie(SessionStore.COOKIE_NAME, token));
        return new WebGraphQlRequest(URI.create("https://books.example/graphql"), new HttpHeaders(), cookies, null,
                Map.of(), Map.of("query", "{ books { id } }"), "request-1", null);
    }

    @Test
    void validSessionRenewsTtlAndAddsBothUserContextKeysBeforeExecution() {
        when(sessions.touch("valid-token")).thenReturn(Optional.of(7L));
        WebGraphQlRequest request = request("valid-token");
        WebGraphQlInterceptor.Chain chain = incoming -> {
            var context = incoming.toExecutionInput().getGraphQLContext();
            assertThat((Long)context.get(SessionInterceptor.USER_ID_ATTRIBUTE)).isEqualTo(7L);
            assertThat((Long)context.get("userId")).isEqualTo(7L);
            return Mono.empty();
        };
        interceptor.intercept(request, chain).block();
        verify(sessions).touch("valid-token");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void missingOrBlankCookieContinuesWithoutUserContext(String token) {
        WebGraphQlRequest request = request(token);
        interceptor.intercept(request, incoming -> {
            assertThat(incoming.toExecutionInput().getGraphQLContext().hasKey("userId")).isFalse();
            return Mono.empty();
        }).block();
        verifyNoInteractions(sessions);
    }

    @Test
    void expiredSessionContinuesAsAnonymous() {
        when(sessions.touch("expired-token")).thenReturn(Optional.empty());
        interceptor.intercept(request("expired-token"), incoming -> {
            assertThat(incoming.toExecutionInput().getGraphQLContext().hasKey("userId")).isFalse();
            return Mono.empty();
        }).block();
        verify(sessions).touch("expired-token");
    }
}
