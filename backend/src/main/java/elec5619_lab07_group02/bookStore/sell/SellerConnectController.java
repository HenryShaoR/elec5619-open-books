package elec5619_lab07_group02.bookStore.sell;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;

@RestController @RequestMapping("/api/sell/payout-account")
public class SellerConnectController {
    private final SellerConnectService connect;
    public SellerConnectController(SellerConnectService connect) { this.connect = connect; }
    @GetMapping public SellerConnectService.Status status(HttpServletRequest request) { return connect.status(user(request)); }
    @PostMapping("/onboarding") public SellerConnectService.Onboarding onboarding(HttpServletRequest request) { return connect.onboarding(user(request)); }
    private long user(HttpServletRequest request) {
        Long id = (Long) request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
        if (id == null) throw LoginException.notSignedIn();
        return id;
    }
}
