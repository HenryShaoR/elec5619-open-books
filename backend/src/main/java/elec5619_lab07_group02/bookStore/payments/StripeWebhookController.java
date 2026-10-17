package elec5619_lab07_group02.bookStore.payments;

import java.nio.charset.StandardCharsets;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class StripeWebhookController {
    private final StripeGateway stripe;
    private final PaymentStore store;
    public StripeWebhookController(StripeGateway stripe, PaymentStore store) { this.stripe = stripe; this.store = store; }

    @PostMapping("/api/webhooks/stripe/platform")
    public ResponseEntity<Void> receive(@RequestBody byte[] rawBody,
            @RequestHeader(value = "Stripe-Signature", required = false) String signature) {
        String payload = new String(rawBody, StandardCharsets.UTF_8);
        var event = stripe.verify(payload, signature);
        // A database failure propagates as 5xx, allowing Stripe to redeliver.
        store.ingest(event.id(), event.type(), payload);
        return ResponseEntity.ok().build();
    }
}
