package elec5619_lab07_group02.bookStore.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;

import elec5619_lab07_group02.bookStore.config.AppProperties;
import elec5619_lab07_group02.bookStore.util.EmailContent;
import elec5619_lab07_group02.bookStore.util.EmailTemplate;

/**
 * Sends transactional email via the Resend HTTPS API.
 */
public class ResendEmailService implements EmailService {

	private static final Logger log = LoggerFactory.getLogger(ResendEmailService.class);
	private static final URI DEFAULT_API_URI = URI.create("https://api.resend.com/emails");

	private final AppProperties properties;
	private final HttpClient httpClient;
	private final URI apiUri;

	public ResendEmailService(AppProperties properties) {
		this(properties, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(), DEFAULT_API_URI);
	}

	ResendEmailService(AppProperties properties, HttpClient httpClient, URI apiUri) {
		this.properties = properties;
		this.httpClient = httpClient;
		this.apiUri = apiUri;
	}

	@Async
	@Override
	public void sendVerificationCode(String to, String username, String code) {
		String expiry = humanise(properties.verification().codeTtl());

		send(to, "Your OpenBooks verification code", EmailTemplate.renderCode(
				"Verify your email",
				greeting(username),
				"Enter this code to finish creating your OpenBooks account and start "
						+ "buying, selling, and reviewing books.",
				code,
				"This code expires in " + expiry + ". If you didn't try to create an OpenBooks "
						+ "account, you can ignore this email."));
	}

	@Async
	@Override
	public void sendPasswordResetCode(String to, String username, String code) {
		String expiry = humanise(properties.verification().codeTtl());

		send(to, "Reset your OpenBooks password", EmailTemplate.renderCode(
				"Reset your password",
				greeting(username),
				"Enter this code to choose a new password for your OpenBooks account.",
				code,
				"This code expires in " + expiry + ". If you didn't ask to reset your "
						+ "password, it is unchanged and you can ignore this email."));
	}

	private void send(String to, String subject, EmailContent content) {
		String apiKey = properties.mail().resendApiKey();
		if (apiKey == null || apiKey.isBlank()) {
			log.error("Failed to send \"{}\" to {}: RESEND_API_KEY is not configured", subject, to);
			return;
		}

		String fromName = properties.mail().fromName();
		String fromEmail = properties.mail().from();
		String fromHeader = (fromName == null || fromName.isBlank())
				? fromEmail
				: fromName + " <" + fromEmail + ">";

		String payload = buildPayload(fromHeader, to, subject, content);
		HttpRequest request = HttpRequest.newBuilder(apiUri)
				.timeout(Duration.ofSeconds(10))
				.header("Authorization", "Bearer " + apiKey)
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(payload))
				.build();

		try {
			HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() >= 200 && response.statusCode() < 300) {
				log.info("Sent \"{}\" to {} via Resend", subject, to);
			} else {
				log.error("Failed to send \"{}\" to {} via Resend (HTTP {}): {}",
						subject, to, response.statusCode(), response.body());
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			log.error("Interrupted while sending \"{}\" to {} via Resend", subject, to, e);
		} catch (IOException e) {
			log.error("Failed to send \"{}\" to {} via Resend: {}", subject, to, e.getMessage(), e);
		}
	}

	private static String buildPayload(String from, String to, String subject, EmailContent content) {
		return "{"
				+ "\"from\":" + jsonString(from) + ","
				+ "\"to\":[" + jsonString(to) + "],"
				+ "\"subject\":" + jsonString(subject) + ","
				+ "\"text\":" + jsonString(content.plainText()) + ","
				+ "\"html\":" + jsonString(content.html())
				+ "}";
	}

	private static String jsonString(String value) {
		if (value == null) {
			return "null";
		}
		StringBuilder sb = new StringBuilder(value.length() + 16);
		sb.append('"');
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			switch (c) {
				case '"' -> sb.append("\\\"");
				case '\\' -> sb.append("\\\\");
				case '\b' -> sb.append("\\b");
				case '\f' -> sb.append("\\f");
				case '\n' -> sb.append("\\n");
				case '\r' -> sb.append("\\r");
				case '\t' -> sb.append("\\t");
				default -> {
					if (c < 0x20) {
						sb.append(String.format("\\u%04x", (int) c));
					} else {
						sb.append(c);
					}
				}
			}
		}
		sb.append('"');
		return sb.toString();
	}

	private static String greeting(String username) {
		return (username == null || username.isBlank()) ? "Hello," : "Hello " + username + ",";
	}

	private static String humanise(Duration ttl) {
		long hours = ttl.toHours();
		if (hours >= 1) {
			return hours + (hours == 1 ? " hour" : " hours");
		}
		long minutes = Math.max(1, ttl.toMinutes());
		return minutes + (minutes == 1 ? " minute" : " minutes");
	}
}
