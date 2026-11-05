package elec5619_lab07_group02.bookStore.payments;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataAccessResourceFailureException;
import elec5619_lab07_group02.bookStore.repository.PaymentRepository;

class StripeWebhookControllerTest {
    private final StripeGateway stripe = mock(StripeGateway.class);
    private final PaymentRepository records = mock(PaymentRepository.class);
    private final StripeWebhookController controller = new StripeWebhookController(stripe, records);

    @Test
    void verifiesRawUtf8PayloadBeforePersistingEvent() {
        String payload = "{\"description\":\"Café\"}";
        when(stripe.verify(payload, "signature")).thenReturn(new StripeGateway.VerifiedEvent("evt_1", "checkout.session.completed"));
        assertThat(controller.receive(payload.getBytes(StandardCharsets.UTF_8), "signature").getStatusCode()).isEqualTo(HttpStatus.OK);
        var order = inOrder(stripe, records);
        order.verify(stripe).verify(payload, "signature");
        order.verify(records).ingest("evt_1", "checkout.session.completed", payload);
    }

    @Test
    void invalidSignatureCannotReachEventInbox() {
        when(stripe.verify("{}", null)).thenThrow(new IllegalArgumentException("Invalid signature"));
        assertThatThrownBy(() -> controller.receive("{}".getBytes(StandardCharsets.UTF_8), null)).hasMessage("Invalid signature");
        verifyNoInteractions(records);
    }

    @Test
    void databaseFailurePropagatesSoStripeCanRedeliver() {
        when(stripe.verify("{}", "signature")).thenReturn(new StripeGateway.VerifiedEvent("evt_1", "checkout.session.completed"));
        doThrow(new DataAccessResourceFailureException("Database unavailable")).when(records).ingest(any(), any(), any());
        assertThatThrownBy(() -> controller.receive("{}".getBytes(StandardCharsets.UTF_8), "signature"))
                .isInstanceOf(DataAccessResourceFailureException.class);
    }
}
