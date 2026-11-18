package elec5619_lab07_group02.bookStore.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Application settings bound from {@code app.*} in application.properties.
 *
 * @param frontendBaseUrl root URL of the React app; links emailed to users
 *                        point here, and the SPA then calls the API.
 * @param mail            sender identity and token lifetimes.
 * @param verification    emailed-code rules, shared by sign-up and reset.
 * @param session         how long a signed-in session survives idle.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
		String frontendBaseUrl, Mail mail, Verification verification, Session session) {

	public record Mail(String from, String fromName, String resendApiKey) {
	}

	/** One TTL and one length for every emailed code, whatever it is for. */
	public record Verification(Duration codeTtl, int codeLength) {
	}

	/**
	 * @param ttl          idle lifetime; every authenticated request pushes it
	 *                     back out to the full value.
	 * @param cookieSecure false only for local http development.
	 */
	public record Session(Duration ttl, boolean cookieSecure) {
	}
}
