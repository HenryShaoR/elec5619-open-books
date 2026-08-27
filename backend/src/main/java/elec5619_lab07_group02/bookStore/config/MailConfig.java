package elec5619_lab07_group02.bookStore.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Enables {@link AppProperties} binding and the {@code @Async} executor that
 * keeps SMTP delivery off the request thread.
 */
@Configuration
@EnableAsync
@EnableConfigurationProperties(AppProperties.class)
public class MailConfig {
}
