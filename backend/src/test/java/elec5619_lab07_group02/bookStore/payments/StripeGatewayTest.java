package elec5619_lab07_group02.bookStore.payments;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import com.stripe.StripeClient;
import com.stripe.net.HttpClient;
import com.stripe.net.HttpHeaders;
import com.stripe.net.StripeRequest;
import com.stripe.net.StripeResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.server.ResponseStatusException;

class StripeGatewayTest {
    private StripeGateway gateway() {
        return new StripeGateway(new StripeClient("sk_test_dummy"), "sk_test_dummy", "whsec_test", false);
    }
    private String signature(String payload, long timestamp) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("whsec_test".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "t=" + timestamp + ",v1=" + HexFormat.of().formatHex(mac.doFinal((timestamp + "." + payload).getBytes(StandardCharsets.UTF_8)));
    }
    private String event(boolean live, String extra) {
        return "{\"id\":\"evt_test\",\"object\":\"event\",\"type\":\"checkout.session.completed\",\"livemode\":" + live
                + ",\"data\":{\"object\":{\"id\":\"cs_test\",\"object\":\"checkout.session\"}}" + extra + "}";
    }
    @Test void validRawPayloadIsAcceptedAndTamperedOrStalePayloadIsRejected() throws Exception {
        String payload = event(false, ""); long now = Instant.now().getEpochSecond();
        assertThat(gateway().verify(payload, signature(payload, now)).id()).isEqualTo("evt_test");
        assertThatThrownBy(() -> gateway().verify(payload + " ", signature(payload, now))).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> gateway().verify(payload, signature(payload, now - 600))).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> gateway().verify(payload, null)).isInstanceOf(ResponseStatusException.class);
    }
    @Test void wrongEnvironmentAndConnectedAccountEventsAreRejectedEvenWithValidSignature() throws Exception {
        for (String payload : new String[]{event(true, ""), event(false, ",\"account\":\"acct_other\"")}) {
            assertThatThrownBy(() -> gateway().verify(payload, signature(payload, Instant.now().getEpochSecond())))
                    .isInstanceOf(ResponseStatusException.class);
        }
    }
    @Test void checkoutUsesFrozenAmountsMetadataAndIdempotencyKeyThroughActualSdk() throws Exception {
        HttpClient http = mock(HttpClient.class);
        when(http.requestWithRetries(any())).thenReturn(new StripeResponse(200, HttpHeaders.of(Map.of()),
                "{\"object\":\"checkout.session\",\"id\":\"cs_test\",\"status\":\"open\"}"));
        var client = StripeClient.builder().setApiKey("sk_test_dummy").setHttpClient(http).build();
        var gateway = new StripeGateway(client, "sk_test_dummy", "whsec_test", false);
        UUID id = UUID.randomUUID(); Instant expiry = Instant.now().plusSeconds(3600);
        var attempt = new PaymentStore.Attempt(id, 1L, 2L, "CREATING", 2659, "aud", false, "stable-key", null, null,
                null, "https://bookstore.test/success", "https://bookstore.test/cancel", expiry, Instant.now(), "PENDING", 2000, 499, 160);
        gateway.create(attempt);
        var request = ArgumentCaptor.forClass(StripeRequest.class);
        verify(http).requestWithRetries(request.capture());
        assertThat(request.getValue().options().getIdempotencyKey()).isEqualTo("stable-key");
        var params = request.getValue().params();
        assertThat(params.get("allowed_payment_method_types")).isEqualTo(java.util.List.of("card"));
        assertThat(params.get("expires_at")).isEqualTo(expiry.getEpochSecond());
        assertThat(params.get("metadata")).isEqualTo(Map.of("order_id", "1", "payment_attempt_id", id.toString()));
        @SuppressWarnings("unchecked")
        var lines = (java.util.List<Map<String, Object>>) params.get("line_items");
        assertThat(lines).hasSize(3);
        assertThat(lines.stream().map(line -> ((Number) ((Map<?, ?>) line.get("price_data")).get("unit_amount")).longValue()))
                .containsExactly(2000L, 499L, 160L);
    }
    @Test void liveModeMustMatchBackendKey() {
        var gateway = new StripeGateway(new StripeClient("sk_test_dummy"), "sk_test_dummy", "whsec_test", true);
        assertThatThrownBy(gateway::requireConfigured).isInstanceOf(ResponseStatusException.class);
    }
}
