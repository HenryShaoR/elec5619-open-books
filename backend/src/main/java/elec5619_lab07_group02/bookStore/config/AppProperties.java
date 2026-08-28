package elec5619_lab07_group02.bookStore.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Application settings bound from {@code app.*} in application.properties.
 *
 * @param frontendBaseUrl root URL of the React app; links emailed to users
 *                        point here, and the SPA then calls the API.
 * @param mail            sender identity and token lifetimes.
 * @param registration    sign-up verification-code rules.
 * @param session         how long a signed-in session survives idle.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
		String frontendBaseUrl, Mail mail, Registration registration, Session session) {

	public record Mail(String from, String fromName, Duration passwordResetTokenTtl) {
	}

	public record Registration(Duration codeTtl, int codeLength) {
	}

	/**
	 * @param ttl          idle lifetime; every authenticated request pushes it
	 *                     back out to the full value.
	 * @param cookieSecure false only for local http development.
	 */
	public record Session(Duration ttl, boolean cookieSecure) {
	}
}
