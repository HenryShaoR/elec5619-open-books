package elec5619_lab07_group02.bookStore.sell;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import com.stripe.exception.ApiConnectionException;
import org.junit.jupiter.api.Test;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.service.LoginService;

class SellerConnectServiceTest {
    private final SellerPaymentRepository records = mock(SellerPaymentRepository.class);
    private final StripeConnectGateway stripe = mock(StripeConnectGateway.class);
    private final LoginService accounts = mock(LoginService.class);
    private final Instant now = Instant.parse("2026-01-02T00:00:00Z");
    private final SellerConnectService service = new SellerConnectService(records, stripe, accounts, Clock.fixed(now, ZoneOffset.UTC));

    @Test
    void administratorsCannotStartOrInspectSellerOnboarding() {
        User admin = mock(User.class);
        when(admin.getRole()).thenReturn(User.Role.ADMIN);
        when(accounts.requireAccount(7L)).thenReturn(admin);
        assertThatThrownBy(() -> service.status(7L)).isInstanceOf(SellException.class);
        assertThatThrownBy(() -> service.onboarding(7L)).isInstanceOf(SellException.class);
        verifyNoInteractions(records, stripe);
    }

    @Test
    void completedBusinessAccountCannotBeReplacedByAnotherAccountType() throws Exception {
        var account = new SellerPaymentRepository.Account(7L, UUID.randomUUID(), "acct_existing", true, now);
        when(records.prepareAccount(7L)).thenReturn(account);
        when(stripe.individual("acct_existing", 7L)).thenReturn(false);
        when(stripe.ready("acct_existing", 7L)).thenReturn(true);
        assertThatThrownBy(() -> service.onboarding(7L)).hasMessageContaining("409").hasMessageContaining("already completed");
        verify(records, never()).restartUnpaidSetup(any());
    }

    @Test
    void oldUnattachedAccountRequiresReviewInsteadOfCreatingAnotherAccount() throws Exception {
        when(records.prepareAccount(7L)).thenReturn(new SellerPaymentRepository.Account(7L, UUID.randomUUID(), null, false, now.minusSeconds(24 * 3600)));
        assertThatThrownBy(() -> service.onboarding(7L)).hasMessageContaining("409").hasMessageContaining("admin review");
        verify(stripe, never()).createAccount(any(), any());
    }

    @Test
    void providerFailuresReturnAnActionableGatewayError() throws Exception {
        var account = new SellerPaymentRepository.Account(7L, UUID.randomUUID(), "acct_existing", false, now);
        when(stripe.enabled()).thenReturn(true);
        when(records.account(7L)).thenReturn(Optional.of(account));
        when(records.prepareAccount(7L)).thenReturn(account);
        when(stripe.ready("acct_existing", 7L)).thenThrow(new ApiConnectionException("Outage"));
        when(stripe.individual("acct_existing", 7L)).thenThrow(new ApiConnectionException("Outage"));
        assertThatThrownBy(() -> service.status(7L)).hasMessageContaining("502");
        assertThatThrownBy(() -> service.onboarding(7L)).hasMessageContaining("502");
        assertThatThrownBy(() -> service.requireReady(7L)).hasMessageContaining("502");
    }
}
