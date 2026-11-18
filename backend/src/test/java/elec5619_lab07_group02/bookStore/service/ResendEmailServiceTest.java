package elec5619_lab07_group02.bookStore.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import elec5619_lab07_group02.bookStore.config.AppProperties;

class ResendEmailServiceTest {

	private HttpClient httpClient;
	private AppProperties properties;
	private AppProperties.Mail mail;
	private ResendEmailService service;

	@BeforeEach
	void setUp() {
		httpClient = mock(HttpClient.class);
		properties = mock(AppProperties.class);

		AppProperties.Verification verification = mock(AppProperties.Verification.class);
		when(verification.codeTtl()).thenReturn(Duration.ofMinutes(15));
		when(properties.verification()).thenReturn(verification);

		mail = mock(AppProperties.Mail.class);
		when(mail.from()).thenReturn("noreply@openbook.test");
		when(mail.fromName()).thenReturn("OpenBooks");
		when(mail.resendApiKey()).thenReturn("re_test_123");
		when(properties.mail()).thenReturn(mail);

		service = new ResendEmailService(properties, httpClient, URI.create("https://api.resend.com/emails"));
	}

	@SuppressWarnings("unchecked")
	@Test
	void sendVerificationCodePostsToResendApi() throws Exception {
		HttpResponse<String> response = mock(HttpResponse.class);
		when(response.statusCode()).thenReturn(200);
		when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);

		service.sendVerificationCode("reader@test.com", "Alice", "123456");

		ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
		verify(httpClient).send(captor.capture(), any(HttpResponse.BodyHandler.class));
		HttpRequest req = captor.getValue();
		assertEquals(URI.create("https://api.resend.com/emails"), req.uri());
		assertEquals("Bearer re_test_123", req.headers().firstValue("Authorization").orElse(""));
		assertTrue(req.headers().firstValue("Content-Type").orElse("").contains("application/json"));
	}

	@SuppressWarnings("unchecked")
	@Test
	void sendSkipsRequestWhenApiKeyMissing() throws Exception {
		when(mail.resendApiKey()).thenReturn("");

		service.sendPasswordResetCode("reader@test.com", "Bob", "654321");

		verify(httpClient, never()).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
	}
}
