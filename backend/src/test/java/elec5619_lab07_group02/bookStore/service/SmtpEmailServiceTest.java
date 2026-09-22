package elec5619_lab07_group02.bookStore.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import elec5619_lab07_group02.bookStore.config.AppProperties;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

class SmtpEmailServiceTest {

	private JavaMailSender mailSender;
	private AppProperties properties;
	private SmtpEmailService service;

	@BeforeEach
	void setUp() {
		mailSender = mock(JavaMailSender.class);
		properties = mock(AppProperties.class);

		AppProperties.Verification verification = mock(AppProperties.Verification.class);
		when(verification.codeTtl()).thenReturn(Duration.ofMinutes(15));
		when(properties.verification()).thenReturn(verification);

		AppProperties.Mail mail = mock(AppProperties.Mail.class);
		when(mail.from()).thenReturn("noreply@openbook.test");
		when(mail.fromName()).thenReturn("OpenBook");
		when(properties.mail()).thenReturn(mail);

		when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((Session) null));

		service = new SmtpEmailService(mailSender, properties);
	}

	@Test
	void sendVerificationCodeWithNullUsernameAndMinutesTtl() {
		service.sendVerificationCode("reader@test.com", null, "123456");

		verify(mailSender).send(any(MimeMessage.class));
	}

	@Test
	void sendVerificationCodeWithBlankUsernameAndSingleMinuteTtl() {
		when(properties.verification().codeTtl()).thenReturn(Duration.ofMinutes(1));

		service.sendVerificationCode("reader@test.com", "   ", "123456");

		verify(mailSender).send(any(MimeMessage.class));
	}

	@Test
	void sendPasswordResetCodeWithUsernameAndHoursTtl() {
		when(properties.verification().codeTtl()).thenReturn(Duration.ofHours(24));

		service.sendPasswordResetCode("reader@test.com", "Alice", "654321");

		verify(mailSender).send(any(MimeMessage.class));
	}

	@Test
	void sendPasswordResetCodeWithSingleHourTtl() {
		when(properties.verification().codeTtl()).thenReturn(Duration.ofHours(1));

		service.sendPasswordResetCode("reader@test.com", "Bob", "654321");

		verify(mailSender).send(any(MimeMessage.class));
	}

	@Test
	void sendSwallowsMailExceptionGracefully() {
		doThrow(new MailSendException("SMTP connection failed")).when(mailSender).send(any(MimeMessage.class));

		service.sendVerificationCode("reader@test.com", "Charlie", "123456");

		verify(mailSender).send(any(MimeMessage.class));
	}
}
