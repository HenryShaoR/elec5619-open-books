package elec5619_lab07_group02.bookStore.payments;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PaymentConfigurationTest {
    @ParameterizedTest
    @ValueSource(strings = {"", " ", "sk_test_example"})
    void paymentClientCanInitializeWithOrWithoutConfiguredKey(String key) {
        assertThat(new PaymentConfiguration().stripeClient(key)).isNotNull();
    }
}
