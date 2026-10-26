package elec5619_lab07_group02.bookStore.payments;

import elec5619_lab07_group02.bookStore.repository.PaymentRepository;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository;

import java.util.Map;
import java.time.Instant;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.net.Webhook;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.PaymentIntentRetrieveParams;
import com.stripe.param.checkout.SessionCreateParams;
import com.stripe.param.checkout.SessionRetrieveParams;
import com.stripe.param.checkout.SessionExpireParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Stripe SDK objects stay at the integration boundary. */
@Component
public class StripeGateway {
    private final StripeClient client;
    private final String secretKey;
    private final String webhookSecret;
    private final boolean live;

    public StripeGateway(StripeClient client, @Value("${app.stripe.secret-key:}") String secretKey,
            @Value("${app.stripe.webhook-secret:}") String webhookSecret,
            @Value("${app.stripe.livemode:false}") boolean live) {
        this.client = client;
        this.secretKey = secretKey;
        this.webhookSecret = webhookSecret;
        this.live = live;
    }
    public boolean configured() {
        return (secretKey.startsWith("sk_") || secretKey.startsWith("rk_")) && !secretKey.contains("unconfigured");
    }
    public boolean live() { return live; }
    public void requireConfigured() {
        if (!configured()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Stripe payments are not configured");
        if (live != secretKey.contains("_live_")) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Stripe environment configuration does not match");
        }
    }

    public record Checkout(String id, String url, String status, String paymentStatus, Long amount,
            String currency, Boolean livemode, String intentId, String orderId, String attemptId,
            Long expiresAt, String referenceId, String mode, String chargeId, Instant paidAt) {}
    public record RefundResult(String id, String status) {}
    public record VerifiedEvent(String id, String type) {}

    public Checkout create(PaymentRepository.Attempt a) throws StripeException {
        requireConfigured();
        Map<String, String> metadata = Map.of("order_id", Long.toString(a.orderId()), "payment_attempt_id", a.id().toString());
        var params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .addAllowedPaymentMethodType(SessionCreateParams.AllowedPaymentMethodType.CARD)
                .setClientReferenceId(Long.toString(a.orderId()))
                .putAllMetadata(metadata)
                .setPaymentIntentData(SessionCreateParams.PaymentIntentData.builder().putAllMetadata(metadata).build())
                .setSuccessUrl(a.successUrl()).setCancelUrl(a.cancelUrl())
                .setExpiresAt(a.expiresAt().getEpochSecond())
                .addLineItem(line("Books (purchase / borrowing)", a.subtotal(), a.currency()));
        if (a.shipping() > 0) params.addLineItem(line("Shipping", a.shipping(), a.currency()));
        if (a.tax() > 0) params.addLineItem(line("Tax (8%)", a.tax(), a.currency()));
        return map(client.v1().checkout().sessions().create(params.build(), options(a.key())));
    }
    private SessionCreateParams.LineItem line(String title, long cents, String currency) {
        return SessionCreateParams.LineItem.builder().setQuantity(1L)
                .setPriceData(SessionCreateParams.LineItem.PriceData.builder().setCurrency(currency).setUnitAmount(cents)
                    .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder().setName(title).build()).build())
                .build();
    }
    public Checkout retrieve(String sessionId) throws StripeException {
        requireConfigured();
        return map(client.v1().checkout().sessions().retrieve(sessionId,
                SessionRetrieveParams.builder().addExpand("payment_intent.latest_charge").build()));
    }
    public Checkout expire(String sessionId) throws StripeException {
        requireConfigured();
        return map(client.v1().checkout().sessions().expire(sessionId,
                SessionExpireParams.builder().addExpand("payment_intent.latest_charge").build()));
    }
    public RefundResult refund(PaymentRepository.Refund r) throws StripeException {
        requireConfigured();
        var result = r.providerId() == null
                ? client.v1().refunds().create(RefundCreateParams.builder().setPaymentIntent(r.intentId()).setAmount(r.amount())
                    .putMetadata("refund_request_id", r.id().toString()).build(), options("refund-" + r.id()))
                : client.v1().refunds().retrieve(r.providerId());
        return new RefundResult(result.getId(), result.getStatus());
    }
    public RefundResult refundBookReturn(BookReturnRepository.ReturnRefund r) throws StripeException {
        requireConfigured();
        var result = r.providerId() == null
                ? client.v1().refunds().create(RefundCreateParams.builder()
                    .setCharge(r.chargeId()).setAmount(r.refundCents())
                    .putMetadata("book_return_id", r.id().toString())
                    .putMetadata("order_id", Long.toString(r.orderId()))
                    .putMetadata("book_copy_id", Long.toString(r.bookCopyId())).build(),
                    options("book-return-" + r.id()))
                : client.v1().refunds().retrieve(r.providerId());
        if (result.getId() == null || result.getStatus() == null
                || !java.util.Objects.equals(r.chargeId(), result.getCharge())
                || !Long.valueOf(r.refundCents()).equals(result.getAmount())
                || !r.currency().equals(result.getCurrency())
                || result.getMetadata() == null
                || !r.id().toString().equals(result.getMetadata().get("book_return_id"))) {
            throw new IllegalStateException("Stripe refund does not match the recorded book return");
        }
        return new RefundResult(result.getId(), result.getStatus());
    }
    public RefundResult refundTicket(elec5619_lab07_group02.bookStore.ticket.TicketDataRepository.Refund r) throws StripeException {
        requireConfigured();
        var result = r.providerId() == null
                ? client.v1().refunds().create(RefundCreateParams.builder()
                    .setCharge(r.chargeId()).setAmount(r.amount())
                    .putMetadata("ticket_refund_id", r.id().toString())
                    .putMetadata("order_id", Long.toString(r.orderId()))
                    .putMetadata("book_copy_id", Long.toString(r.copyId())).build(), options("ticket-refund-" + r.id()))
                : client.v1().refunds().retrieve(r.providerId());
        if (result.getId() == null || result.getStatus() == null
                || !java.util.Objects.equals(r.chargeId(), result.getCharge())
                || !Long.valueOf(r.amount()).equals(result.getAmount())
                || !r.currency().equals(result.getCurrency())
                || result.getMetadata() == null
                || !r.id().toString().equals(result.getMetadata().get("ticket_refund_id"))) {
            throw new IllegalStateException("Stripe refund does not match the recorded ticket refund");
        }
        return new RefundResult(result.getId(), result.getStatus());
    }
    public VerifiedEvent verify(String payload, String signature) {
        if (webhookSecret.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Stripe webhook is not configured");
        try {
            Event event = Webhook.constructEvent(payload, signature, webhookSecret);
            if (event.getId() == null || event.getType() == null || event.getAccount() != null
                    || !Boolean.valueOf(live).equals(event.getLivemode())) {
                throw new IllegalArgumentException("Unexpected Stripe event context");
            }
            return new VerifiedEvent(event.getId(), event.getType());
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Stripe webhook");
        }
    }
    private RequestOptions options(String key) { return RequestOptions.builder().setIdempotencyKey(key).build(); }
    private Checkout map(Session s) throws StripeException {
        Map<String, String> meta = s.getMetadata() == null ? Map.of() : s.getMetadata();
        String chargeId = null;
        Instant paidAt = null;
        if ("paid".equals(s.getPaymentStatus()) && s.getPaymentIntent() != null) {
            var intent = s.getPaymentIntentObject();
            if (intent == null || intent.getLatestChargeObject() == null) {
                intent = client.v1().paymentIntents().retrieve(s.getPaymentIntent(),
                        PaymentIntentRetrieveParams.builder().addExpand("latest_charge").build());
            }
            var charge = intent.getLatestChargeObject();
            if (charge == null || !Boolean.TRUE.equals(charge.getPaid()) || !Boolean.TRUE.equals(charge.getCaptured())
                    || !"succeeded".equals(charge.getStatus()) || charge.getCreated() == null
                    || !java.util.Objects.equals(s.getPaymentIntent(), charge.getPaymentIntent())
                    || !java.util.Objects.equals(s.getAmountTotal(), charge.getAmount())
                    || !java.util.Objects.equals(s.getCurrency(), charge.getCurrency())
                    || !java.util.Objects.equals(s.getLivemode(), charge.getLivemode())) {
                throw new IllegalStateException("Paid Checkout Session has no matching successful captured Charge");
            }
            chargeId = charge.getId();
            paidAt = Instant.ofEpochSecond(charge.getCreated());
        }
        return new Checkout(s.getId(), s.getUrl(), s.getStatus(), s.getPaymentStatus(), s.getAmountTotal(), s.getCurrency(),
                s.getLivemode(), s.getPaymentIntent(), meta.get("order_id"), meta.get("payment_attempt_id"),
                s.getExpiresAt(), s.getClientReferenceId(), s.getMode(), chargeId, paidAt);
    }
}
