package elec5619_lab07_group02.bookStore.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.EnableAsync;

import elec5619_lab07_group02.bookStore.service.EmailService;
import elec5619_lab07_group02.bookStore.service.ResendEmailService;
import elec5619_lab07_group02.bookStore.service.SmtpEmailService;

/**
 * Enables {@link AppProperties} binding, the {@code @Async} executor, and
 * selects the active {@link EmailService} provider.
 */
@Configuration
@EnableAsync
@EnableConfigurationProperties(AppProperties.class)
public class MailConfig {

	@Bean
	public EmailService emailService(ObjectProvider<JavaMailSender> mailSender, AppProperties properties) {
		// One-line switch between ResendEmailService and SmtpEmailService (Gmail):
		return new ResendEmailService(properties);
		// return new SmtpEmailService(mailSender.getObject(), properties);
	}
}
