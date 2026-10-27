package elec5619_lab07_group02.bookStore.sell;

import java.util.Objects;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.net.RequestOptions;
import com.stripe.param.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.payments.StripeGateway;

/** Seller buyouts are intentionally restricted to Stripe test mode. */
@Component
public class StripeConnectGateway {
    private final StripeClient client;
    private final StripeGateway payments;
    private final String frontendUrl;
    private final String country;
    public StripeConnectGateway(StripeClient client, StripeGateway payments,
            @Value("${app.frontend-base-url:http://localhost:5173}") String frontendUrl,
            @Value("${app.stripe.connect-country:AU}") String country) {
        this.client = client; this.payments = payments;
        this.frontendUrl = frontendUrl.replaceAll("/+$", ""); this.country = country;
    }
    public void requireTestMode() {
        payments.requireConfigured();
        if (payments.live()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Seller transfers are available in Stripe test mode only.");
    }
    public boolean enabled() { return payments.configured() && !payments.live(); }
    public String createAccount(User user, SellerPaymentRepository.Account request) throws StripeException {
        requireTestMode();
        var params = AccountCreateParams.builder().setType(AccountCreateParams.Type.EXPRESS).setCountry(country)
                .setBusinessType(AccountCreateParams.BusinessType.INDIVIDUAL)
                .setEmail(user.getEmail())
                .setCapabilities(AccountCreateParams.Capabilities.builder()
                    .setTransfers(AccountCreateParams.Capabilities.Transfers.builder().setRequested(true).build()).build())
                .putMetadata("bookstore_user_id", user.getId().toString()).build();
        var account = client.v1().accounts().create(params,
                RequestOptions.builder().setIdempotencyKey("seller-account-" + request.requestId()).build());
        verifyOwner(account, user.getId());
        return account.getId();
    }
    public boolean ready(String accountId, long userId) throws StripeException {
        requireTestMode();
        var account = client.v1().accounts().retrieve(accountId);
        verifyOwner(account, userId);
        return Boolean.TRUE.equals(account.getDetailsSubmitted()) && Boolean.TRUE.equals(account.getPayoutsEnabled())
                && account.getCapabilities() != null && "active".equals(account.getCapabilities().getTransfers());
    }
    public boolean individual(String accountId, long userId) throws StripeException {
        requireTestMode();
        var account = client.v1().accounts().retrieve(accountId);
        verifyOwner(account, userId);
        return "individual".equals(account.getBusinessType());
    }
    private void verifyOwner(com.stripe.model.Account account, long userId) {
        if (account.getId() == null || !account.getId().startsWith("acct_") || account.getMetadata() == null
                || !Long.toString(userId).equals(account.getMetadata().get("bookstore_user_id")))
            throw new IllegalStateException("Stripe account does not belong to this seller.");
    }
    public String onboarding(String accountId) throws StripeException {
        requireTestMode();
        var link = client.v1().accountLinks().create(AccountLinkCreateParams.builder().setAccount(accountId)
                .setType(AccountLinkCreateParams.Type.ACCOUNT_ONBOARDING)
                .setReturnUrl(frontendUrl + "/sell?connect=return")
                .setRefreshUrl(frontendUrl + "/sell?connect=refresh").build());
        if (link.getUrl() == null || !link.getUrl().startsWith("https://connect.stripe.com/"))
            throw new IllegalStateException("Stripe returned an invalid onboarding URL.");
        return link.getUrl();
    }
    public String transfer(SellerPaymentRepository.Payment payment) throws StripeException {
        requireTestMode();
        var result = payment.transferId() == null
            ? client.v1().transfers().create(TransferCreateParams.builder()
                .setAmount(payment.cents()).setCurrency(payment.currency()).setDestination(payment.destination())
                .setTransferGroup("bookstore-sell-" + payment.ticketId())
                .putMetadata("seller_payment_id", payment.id().toString())
                .putMetadata("ticket_id", Long.toString(payment.ticketId()))
                .putMetadata("seller_id", Long.toString(payment.sellerId())).build(),
                RequestOptions.builder().setIdempotencyKey("seller-payment-" + payment.id()).build())
            : client.v1().transfers().retrieve(payment.transferId());
        if (result.getId() == null || !result.getId().startsWith("tr_") || !Boolean.FALSE.equals(result.getLivemode())
                || !Objects.equals(result.getAmount(), payment.cents()) || !payment.currency().equals(result.getCurrency())
                || !payment.destination().equals(result.getDestination()) || Boolean.TRUE.equals(result.getReversed())
                || (result.getAmountReversed() != null && result.getAmountReversed() != 0)
                || result.getMetadata() == null || !payment.id().toString().equals(result.getMetadata().get("seller_payment_id")))
            throw new IllegalStateException("Stripe transfer does not match the seller payment.");
        return result.getId();
    }
}
