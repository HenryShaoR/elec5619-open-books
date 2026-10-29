package elec5619_lab07_group02.bookStore.sell;

import java.time.Clock;
import java.time.Instant;
import com.stripe.exception.StripeException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import elec5619_lab07_group02.bookStore.service.LoginService;

@Service
public class SellerConnectService {
    private final SellerPaymentRepository records;
    private final StripeConnectGateway stripe;
    private final LoginService accounts;
    private final Clock clock;
    public SellerConnectService(SellerPaymentRepository records, StripeConnectGateway stripe, LoginService accounts, Clock clock) {
        this.records = records; this.stripe = stripe; this.accounts = accounts; this.clock = clock;
    }
    public record Status(boolean enabled, boolean connected, boolean ready) {}
    public record Onboarding(String url) {}
    public Status status(long userId) {
        var user = accounts.requireAccount(userId);
        if (user != null && user.getRole() == elec5619_lab07_group02.bookStore.model.User.Role.ADMIN) {
            throw SellException.adminCannotSell();
        }
        if (!stripe.enabled()) return new Status(false, false, false);
        var account = records.account(userId);
        if (account.isEmpty() || account.get().accountId() == null) return new Status(true, false, false);
        try {
            boolean ready = stripe.ready(account.get().accountId(), userId);
            records.ready(userId, ready);
            return new Status(true, true, ready);
        } catch (StripeException failure) { throw unavailable(); }
    }
    public Onboarding onboarding(long userId) {
        var user = accounts.requireAccount(userId);
        if (user != null && user.getRole() == elec5619_lab07_group02.bookStore.model.User.Role.ADMIN) {
            throw SellException.adminCannotSell();
        }
        stripe.requireTestMode();
        // Persist the request identity before any provider call; retries reuse it.
        var account = records.prepareAccount(userId);
        try {
            // Express account type cannot be changed after hosted onboarding starts.
            // Only unfinished, unpaid test setups may receive a fresh personal account.
            if (account.accountId() != null && !stripe.individual(account.accountId(), userId)) {
                if (stripe.ready(account.accountId(), userId))
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "This payout account has already completed setup. Contact the admin to change its account type.");
                account = records.restartUnpaidSetup(account);
            }
            if (account.accountId() == null) {
                if (Instant.now(clock).isAfter(account.createdAt().plusSeconds(23 * 3600)))
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "The payout account setup needs admin review before retrying.");
                records.attachAccount(account, stripe.createAccount(user, account));
                account = records.account(userId).orElseThrow();
            }
            return new Onboarding(stripe.onboarding(account.accountId()));
        } catch (StripeException failure) { throw unavailable(); }
    }
    public String requireReady(long userId) {
        stripe.requireTestMode();
        var account = records.account(userId).filter(a -> a.accountId() != null)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "The seller must set up Stripe payouts on the Sell page before approval."));
        try {
            boolean ready = stripe.ready(account.accountId(), userId);
            records.ready(userId, ready);
            if (!ready) throw new ResponseStatusException(HttpStatus.CONFLICT, "The seller must finish Stripe payout setup before approval.");
            return account.accountId();
        } catch (StripeException failure) { throw unavailable(); }
    }
    private ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Stripe Connect is unavailable. Enable Connect for the platform's test account and retry.");
    }
}
