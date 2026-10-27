package elec5619_lab07_group02.bookStore.payments;

import elec5619_lab07_group02.bookStore.repository.PaymentRepository;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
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
        var attempt = new PaymentRepository.Attempt(id, 1L, 2L, "CREATING", 2659, "aud", false, "stable-key", null, null,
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
    private StripeResponse response(String body) {
        return new StripeResponse(200, HttpHeaders.of(Map.of()), body);
    }
    private String charge(String currency) {
        return "{\"id\":\"ch_test\",\"object\":\"charge\",\"payment_intent\":\"pi_test\","
                + "\"amount\":2659,\"currency\":\"" + currency + "\",\"paid\":true,\"captured\":true,"
                + "\"livemode\":false,\"status\":\"succeeded\",\"created\":1792220400}";
    }
    private String paidSession(String paymentIntent) {
        return "{\"object\":\"checkout.session\",\"id\":\"cs_test\",\"status\":\"complete\","
                + "\"payment_status\":\"paid\",\"amount_total\":2659,\"currency\":\"aud\",\"livemode\":false,"
                + "\"payment_intent\":" + paymentIntent + "}";
    }
    @Test void retrievesActualChargeIdAndPaymentTimeFromExpandedPaymentIntent() throws Exception {
        HttpClient http = mock(HttpClient.class);
        when(http.requestWithRetries(any())).thenReturn(response(paidSession(
                "{\"id\":\"pi_test\",\"object\":\"payment_intent\",\"latest_charge\":" + charge("aud") + "}")));
        var client = StripeClient.builder().setApiKey("sk_test_dummy").setHttpClient(http).build();
        var result = new StripeGateway(client, "sk_test_dummy", "whsec_test", false).retrieve("cs_test");
        assertThat(result.intentId()).isEqualTo("pi_test");
        assertThat(result.chargeId()).isEqualTo("ch_test");
        assertThat(result.paidAt()).isEqualTo(Instant.ofEpochSecond(1792220400L));
        var request = ArgumentCaptor.forClass(StripeRequest.class);
        verify(http).requestWithRetries(request.capture());
        assertThat(request.getValue().params().get("expand")).isEqualTo(java.util.List.of("payment_intent.latest_charge"));
    }
    @Test void retrievesChargeWhenACompletedSessionOnlyContainsThePaymentIntentId() throws Exception {
        HttpClient http = mock(HttpClient.class);
        when(http.requestWithRetries(any())).thenReturn(response(paidSession("\"pi_test\"")), response(
                "{\"id\":\"pi_test\",\"object\":\"payment_intent\",\"latest_charge\":" + charge("aud") + "}"));
        var client = StripeClient.builder().setApiKey("sk_test_dummy").setHttpClient(http).build();
        assertThat(new StripeGateway(client, "sk_test_dummy", "whsec_test", false).retrieve("cs_test").chargeId())
                .isEqualTo("ch_test");
        verify(http, times(2)).requestWithRetries(any());
    }
    @Test void rejectsAChargeWhoseCurrencyDoesNotMatchCheckout() throws Exception {
        HttpClient http = mock(HttpClient.class);
        when(http.requestWithRetries(any())).thenReturn(response(paidSession(
                "{\"id\":\"pi_test\",\"object\":\"payment_intent\",\"latest_charge\":" + charge("usd") + "}")));
        var client = StripeClient.builder().setApiKey("sk_test_dummy").setHttpClient(http).build();
        assertThatThrownBy(() -> new StripeGateway(client, "sk_test_dummy", "whsec_test", false).retrieve("cs_test"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("matching successful captured Charge");
    }
    @Test void liveModeMustMatchBackendKey() {
        var gateway = new StripeGateway(new StripeClient("sk_test_dummy"), "sk_test_dummy", "whsec_test", true);
        assertThatThrownBy(gateway::requireConfigured).isInstanceOf(ResponseStatusException.class);
    }

    @Test void bookReturnUsesExactChargePartialAmountAndStableIdempotencyKey() throws Exception {
        var id = UUID.randomUUID();
        HttpClient http = mock(HttpClient.class);
        when(http.requestWithRetries(any())).thenReturn(response("""
            {"id":"re_return","object":"refund","charge":"ch_paid","amount":1500,
             "currency":"aud","livemode":false,"status":"pending","metadata":{"book_return_id":"%s"}}
            """.formatted(id)));
        var client = StripeClient.builder().setApiKey("sk_test_dummy").setHttpClient(http).build();
        var gateway = new StripeGateway(client, "sk_test_dummy", "whsec_test", false);
        var refund = new BookReturnRepository.ReturnRefund(id, 50, 10, Instant.now(), Instant.now(),
                new BigDecimal("20.00"), new BigDecimal("5.00"), 1, 1500, "aud", "ch_paid", null,
                "PROCESSING", 1, Instant.now(), Instant.now());

        assertThat(gateway.refundBookReturn(refund).status()).isEqualTo("pending");
        var request = ArgumentCaptor.forClass(StripeRequest.class);
        verify(http).requestWithRetries(request.capture());
        assertThat(request.getValue().options().getIdempotencyKey()).isEqualTo("book-return-" + id);
        assertThat(request.getValue().params()).containsEntry("charge", "ch_paid").containsEntry("amount", 1500L);
    }

    @Test void pendingBookReturnRefundIsRetrievedInsteadOfCreatedAgain() throws Exception {
        var id = UUID.randomUUID();
        HttpClient http = mock(HttpClient.class);
        when(http.requestWithRetries(any())).thenReturn(response("""
            {"id":"re_return","object":"refund","charge":"ch_paid","amount":1500,
             "currency":"aud","livemode":false,"status":"succeeded","metadata":{"book_return_id":"%s"}}
            """.formatted(id)));
        var gateway = new StripeGateway(StripeClient.builder().setApiKey("sk_test_dummy").setHttpClient(http).build(),
                "sk_test_dummy", "whsec_test", false);
        var refund = new BookReturnRepository.ReturnRefund(id, 50, 10, Instant.now(), Instant.now(),
                new BigDecimal("20.00"), new BigDecimal("5.00"), 1, 1500, "aud", "ch_paid", "re_return",
                "PROCESSING", 2, Instant.now(), Instant.now());

        assertThat(gateway.refundBookReturn(refund).status()).isEqualTo("succeeded");
        var request = ArgumentCaptor.forClass(StripeRequest.class);
        verify(http).requestWithRetries(request.capture());
        assertThat(request.getValue().method().name()).isEqualTo("GET");
        assertThat(request.getValue().url().toString()).endsWith("/v1/refunds/re_return");
    }
    @Test void ticketRefundUsesExactChargeAmountAndStableKey() throws Exception {
        var id = UUID.randomUUID();
        HttpClient http = mock(HttpClient.class);
        when(http.requestWithRetries(any())).thenReturn(response("""
            {"id":"re_ticket","object":"refund","charge":"ch_paid","amount":1234,
             "currency":"aud","status":"pending","metadata":{"ticket_refund_id":"%s"}}
            """.formatted(id)));
        var gateway = new StripeGateway(StripeClient.builder().setApiKey("sk_test_dummy").setHttpClient(http).build(),
                "sk_test_dummy", "whsec_test", false);
        var refund = new elec5619_lab07_group02.bookStore.ticket.TicketDataRepository.Refund(id,1,2,1234,"aud","ch_paid",null,"PROCESSING",1,Instant.now(),Instant.now());
        assertThat(gateway.refundTicket(refund).status()).isEqualTo("pending");
        var request = ArgumentCaptor.forClass(StripeRequest.class);
        verify(http).requestWithRetries(request.capture());
        assertThat(request.getValue().options().getIdempotencyKey()).isEqualTo("ticket-refund-" + id);
        assertThat(request.getValue().params()).containsEntry("charge","ch_paid").containsEntry("amount",1234L);
    }
    @Test void ticketRefundRetrievesKnownProviderIdAndRejectsMismatchedAmounts() throws Exception {
        var id = UUID.randomUUID();
        HttpClient http = mock(HttpClient.class);
        when(http.requestWithRetries(any())).thenReturn(response("""
            {"id":"re_ticket","object":"refund","charge":"ch_paid","amount":9999,
             "currency":"aud","status":"succeeded","metadata":{"ticket_refund_id":"%s"}}
            """.formatted(id)));
        var gateway = new StripeGateway(StripeClient.builder().setApiKey("sk_test_dummy").setHttpClient(http).build(),
                "sk_test_dummy", "whsec_test", false);
        var refund = new elec5619_lab07_group02.bookStore.ticket.TicketDataRepository.Refund(id,1,2,1234,"aud","ch_paid","re_ticket","PROCESSING",2,Instant.now(),Instant.now());
        assertThatThrownBy(() -> gateway.refundTicket(refund)).isInstanceOf(IllegalStateException.class).hasMessageContaining("does not match");
        var request = ArgumentCaptor.forClass(StripeRequest.class);
        verify(http).requestWithRetries(request.capture());
        assertThat(request.getValue().method().name()).isEqualTo("GET");
        assertThat(request.getValue().url().toString()).endsWith("/v1/refunds/re_ticket");
    }

}
