package elec5619_lab07_group02.bookStore.sell;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.stripe.StripeClient;
import com.stripe.net.*;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.payments.StripeGateway;
import org.springframework.test.util.ReflectionTestUtils;

class StripeConnectGatewayTest {
    StripeResponse response(String body) { return new StripeResponse(200,HttpHeaders.of(Map.of()),body); }
    StripeConnectGateway gateway(HttpClient http, boolean live) {
        var client = StripeClient.builder().setApiKey(live ? "sk_live_dummy" : "sk_test_dummy").setHttpClient(http).build();
        return new StripeConnectGateway(client,new StripeGateway(client,live ? "sk_live_dummy" : "sk_test_dummy","whsec_dummy",live),"http://localhost:5173/","AU");
    }
    SellerPaymentRepository.Payment payment(UUID id, String transferId) {
        return new SellerPaymentRepository.Payment(id,9,7,"acct_seller",1599,"aud",transferId,"PROCESSING",1,Instant.now(),null);
    }
    String transfer(UUID id, long cents, boolean live) {
        return """
            {"id":"tr_seller","object":"transfer","amount":%d,"amount_reversed":0,"currency":"aud",
             "destination":"acct_seller","livemode":%s,"reversed":false,"metadata":{"seller_payment_id":"%s"}}
            """.formatted(cents,live,id);
    }
    @Test void createsTestTransfersForExactRequestedAmountAndFrozenDestinationWithStableKey() throws Exception {
        var http = mock(HttpClient.class); var id = UUID.randomUUID();
        when(http.requestWithRetries(any())).thenReturn(response(transfer(id,1599,false)));
        assertThat(gateway(http,false).transfer(payment(id,null))).isEqualTo("tr_seller");
        var request=ArgumentCaptor.forClass(StripeRequest.class);verify(http).requestWithRetries(request.capture());
        assertThat(request.getValue().options().getIdempotencyKey()).isEqualTo("seller-payment-"+id);
        assertThat(request.getValue().params()).containsEntry("amount",1599L).containsEntry("currency","aud").containsEntry("destination","acct_seller");
    }
    @Test void retrievesKnownTransfersInsteadOfPayingAgain() throws Exception {
        var http=mock(HttpClient.class);var id=UUID.randomUUID();
        when(http.requestWithRetries(any())).thenReturn(response(transfer(id,1599,false)));
        gateway(http,false).transfer(payment(id,"tr_seller"));
        var request=ArgumentCaptor.forClass(StripeRequest.class);verify(http).requestWithRetries(request.capture());
        assertThat(request.getValue().method().name()).isEqualTo("GET");
        assertThat(request.getValue().url().toString()).endsWith("/v1/transfers/tr_seller");
    }
    @Test void liveModeCannotCreateAccountsOrTransfers() {
        var http=mock(HttpClient.class);var gateway=gateway(http,true);
        assertThat(gateway.enabled()).isFalse();
        assertThatThrownBy(() -> gateway.transfer(payment(UUID.randomUUID(),null))).hasMessageContaining("test mode only");
        assertThatThrownBy(() -> gateway.onboarding("acct_seller")).hasMessageContaining("test mode only");
        verifyNoInteractions(http);
    }
    @Test void rejectsIncorrectAmountsAndLiveResponses() throws Exception {
        var http=mock(HttpClient.class);var id=UUID.randomUUID();
        when(http.requestWithRetries(any())).thenReturn(response(transfer(id,1600,false)),response(transfer(id,1599,true)));
        var gateway=gateway(http,false);
        assertThatThrownBy(() -> gateway.transfer(payment(id,null))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> gateway.transfer(payment(id,null))).isInstanceOf(IllegalStateException.class);
    }
    @Test void accountCreationBindsMetadataToSessionUserAndUsesPersistedRequestIdentity() throws Exception {
        var http=mock(HttpClient.class);var id=UUID.randomUUID();
        when(http.requestWithRetries(any())).thenReturn(response("{\"id\":\"acct_seller\",\"object\":\"account\",\"metadata\":{\"bookstore_user_id\":\"7\"}}"));
        var user=new User("seller@example.test","hash","salt","Seller");ReflectionTestUtils.setField(user,"id",7L);
        assertThat(gateway(http,false).createAccount(user,new SellerPaymentRepository.Account(7,id,null,false,Instant.now()))).isEqualTo("acct_seller");
        var request=ArgumentCaptor.forClass(StripeRequest.class);verify(http).requestWithRetries(request.capture());
        assertThat(request.getValue().options().getIdempotencyKey()).isEqualTo("seller-account-"+id);
        assertThat(request.getValue().params()).containsEntry("country","AU").containsEntry("type","express")
            .containsEntry("business_type","individual");
        assertThat(request.getValue().params().get("metadata")).isEqualTo(Map.of("bookstore_user_id","7"));
    }
    @Test void onlyStripeVerifiedCapabilitiesEnablePayoutsAndAccountOwnerMustMatch() throws Exception {
        var http=mock(HttpClient.class);
        when(http.requestWithRetries(any())).thenReturn(response("""
            {"id":"acct_seller","object":"account","details_submitted":true,"payouts_enabled":true,
             "capabilities":{"transfers":"active"},"metadata":{"bookstore_user_id":"7"}}
            """));
        var gateway=gateway(http,false);
        assertThat(gateway.ready("acct_seller",7)).isTrue();
        assertThatThrownBy(() -> gateway.ready("acct_seller",99)).isInstanceOf(IllegalStateException.class);
    }
    @Test void onboardingRedirectsAreGeneratedFromConfiguredFrontendOnly() throws Exception {
        var http=mock(HttpClient.class);
        when(http.requestWithRetries(any())).thenReturn(response("{\"object\":\"account_link\",\"url\":\"https://connect.stripe.com/setup/test\"}"));
        assertThat(gateway(http,false).onboarding("acct_seller")).isEqualTo("https://connect.stripe.com/setup/test");
        var request=ArgumentCaptor.forClass(StripeRequest.class);verify(http).requestWithRetries(request.capture());
        assertThat(request.getValue().params()).containsEntry("account","acct_seller")
            .containsEntry("return_url","http://localhost:5173/sell?connect=return")
            .containsEntry("refresh_url","http://localhost:5173/sell?connect=refresh");
    }
}
