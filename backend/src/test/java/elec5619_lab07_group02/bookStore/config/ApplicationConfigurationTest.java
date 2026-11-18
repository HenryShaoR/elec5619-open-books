package elec5619_lab07_group02.bookStore.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ApplicationConfigurationTest {
    @Test
    void mailConfigurationBindsSenderAndAuthenticationLifetimes() {
        new ApplicationContextRunner().withUserConfiguration(MailConfig.class, TimeConfig.class)
                .withPropertyValues("app.frontend-base-url=https://books.example",
                        "app.mail.from=noreply@books.example", "app.mail.from-name=Open Books",
                        "app.mail.resend-api-key=re_test_key",
                        "app.verification.code-ttl=10m", "app.verification.code-length=6",
                        "app.session.ttl=2h", "app.session.cookie-secure=true")
                .run(context -> {
                    assertThat(context).hasNotFailed().hasSingleBean(AppProperties.class).hasSingleBean(Clock.class);
                    AppProperties properties = context.getBean(AppProperties.class);
                    assertThat(properties.frontendBaseUrl()).isEqualTo("https://books.example");
                    assertThat(properties.mail()).isEqualTo(new AppProperties.Mail("noreply@books.example", "Open Books", "re_test_key"));
                    assertThat(properties.verification()).isEqualTo(new AppProperties.Verification(Duration.ofMinutes(10), 6));
                    assertThat(properties.session()).isEqualTo(new AppProperties.Session(Duration.ofHours(2), true));
                    assertThat(context.getBean(Clock.class).getZone()).isEqualTo(ZoneOffset.UTC);
                });
    }
}
