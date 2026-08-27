package elec5619_lab07_group02.bookStore.email;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import elec5619_lab07_group02.bookStore.config.AppProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Sends transactional email over SMTP (Gmail in development).
 *
 * <p>Every send runs on the {@code @Async} executor. SMTP round-trips take
 * hundreds of milliseconds at best and can hang until the configured timeout,
 * which is far too long to hold a registration request open.
 */
@Service
public class SmtpEmailService implements EmailService {

	private static final Logger log = LoggerFactory.getLogger(SmtpEmailService.class);

	private final JavaMailSender mailSender;
	private final AppProperties properties;

	public SmtpEmailService(JavaMailSender mailSender, AppProperties properties) {
		this.mailSender = mailSender;
		this.properties = properties;
	}

	@Async
	@Override
	public void sendVerificationEmail(String to, String displayName, String token) {
		String link = buildLink("/verify-email", token);
		String expiry = humanise(properties.mail().verificationTokenTtl());

		send(to, "Verify your Folio account", EmailTemplate.render(
				"Verify your email",
				greeting(displayName),
				"Thanks for joining Folio. Confirm this address to activate your account "
						+ "and start buying, selling, and reviewing books.",
				"Verify email",
				link,
				"This link expires in " + expiry + ". If you didn't create a Folio account, "
						+ "you can ignore this email."));
	}

	@Async
	@Override
	public void sendPasswordResetEmail(String to, String displayName, String token) {
		String link = buildLink("/reset-password", token);
		String expiry = humanise(properties.mail().passwordResetTokenTtl());

		send(to, "Reset your Folio password", EmailTemplate.render(
				"Reset your password",
				greeting(displayName),
				"We received a request to reset the password on your Folio account. "
						+ "Choose a new one using the button below.",
				"Reset password",
				link,
				"This link expires in " + expiry + ". If you didn't request a reset, "
						+ "your password is unchanged and no action is needed."));
	}

	/**
	 * Delivers one HTML message, converting any failure into a log entry.
	 *
	 * <p>Swallowing the failure is deliberate: an {@code @Async} caller has no
	 * way to observe a thrown exception, and a bounced verification email must
	 * not roll back an account that was already created. Users recover by
	 * requesting a new link.
	 */
	private void send(String to, String subject, EmailContent content) {
		try {
			MimeMessage message = mailSender.createMimeMessage();
			MimeMessageHelper helper = new MimeMessageHelper(
					message, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, StandardCharsets.UTF_8.name());

			helper.setFrom(properties.mail().from(), properties.mail().fromName());
			helper.setTo(to);
			helper.setSubject(subject);
			helper.setText(content.plainText(), content.html());

			mailSender.send(message);
			log.info("Sent \"{}\" to {}", subject, to);
		} catch (MessagingException | UnsupportedEncodingException | MailException e) {
			log.error("Failed to send \"{}\" to {}: {}", subject, to, e.getMessage(), e);
		}
	}

	private String buildLink(String path, String token) {
		return UriComponentsBuilder.fromUriString(properties.frontendBaseUrl())
				.path(path)
				.queryParam("token", token)
				.build()
				.toUriString();
	}

	private static String greeting(String displayName) {
		return (displayName == null || displayName.isBlank()) ? "Hello," : "Hello " + displayName + ",";
	}

	/** Renders a Duration as "24 hours" / "1 hour" / "30 minutes". */
	private static String humanise(Duration ttl) {
		long hours = ttl.toHours();
		if (hours >= 1) {
			return hours + (hours == 1 ? " hour" : " hours");
		}
		long minutes = Math.max(1, ttl.toMinutes());
		return minutes + (minutes == 1 ? " minute" : " minutes");
	}
}
