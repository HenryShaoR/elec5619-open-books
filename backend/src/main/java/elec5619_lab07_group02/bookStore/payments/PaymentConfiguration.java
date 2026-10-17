package elec5619_lab07_group02.bookStore.payments;

import com.stripe.StripeClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class PaymentConfiguration {
    @Bean
    StripeClient stripeClient(@Value("${app.stripe.secret-key:}") String key) {
        // Other application features remain usable when payments are not configured.
        return StripeClient.builder().setApiKey(key.isBlank() ? "sk_test_unconfigured" : key)
                .setMaxNetworkRetries(2).setConnectTimeout(10000).setReadTimeout(30000).build();
    }
}
