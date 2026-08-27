package elec5619_lab07_group02.bookStore.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Application settings bound from {@code app.*} in application.properties.
 *
 * @param frontendBaseUrl root URL of the React app; links emailed to users
 *                        point here, and the SPA then calls the API.
 * @param mail            sender identity and token lifetimes.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(String frontendBaseUrl, Mail mail) {

	public record Mail(
			String from,
			String fromName,
			Duration verificationTokenTtl,
			Duration passwordResetTokenTtl) {
	}
}
