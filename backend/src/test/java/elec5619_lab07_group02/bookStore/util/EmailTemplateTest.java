package elec5619_lab07_group02.bookStore.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class EmailTemplateTest {

	private static final String LINK = "http://localhost:5173/verify-email?token=abc123";

	private static EmailContent render(String greeting) {
		return EmailTemplate.render(
				"Verify your email", greeting, "Body copy.", "Verify email", LINK, "Footer note.");
	}

	@Test
	void rendersEveryFieldIntoBothRepresentations() {
		EmailContent content = render("Hello Alice,");

		assertThat(content.html())
				.contains("Verify your email")
				.contains("Hello Alice,")
				.contains("Body copy.")
				.contains("Verify email")
				.contains("Footer note.")
				.contains(LINK);

		assertThat(content.plainText())
				.contains("Verify your email")
				.contains("Hello Alice,")
				.contains(LINK);
	}

	@Test
	void keepsLiteralPercentSignsFromTheTableWidths() {
		// The template is a String.formatted() call, so the 100% table widths
		// have to survive as literal text rather than being eaten as tokens.
		assertThat(render("Hello,").html()).contains("width=\"100%\"").doesNotContain("100%%");
	}

	@Test
	void rendersTheVerificationCodeInBothRepresentations() {
		EmailContent content = EmailTemplate.renderCode(
				"Verify your email", "Hello Alice,", "Enter this code.", "482915", "Expires soon.");

		assertThat(content.html()).contains("482915").doesNotContain("<a href");
		assertThat(content.plainText()).contains("Your code: 482915");
	}

	@Test
	void escapesHtmlInDisplayNameSuppliedAtRegistration() {
		EmailContent content = render("Hello <script>alert('xss')</script>,");

		assertThat(content.html())
				.doesNotContain("<script>")
				.contains("&lt;script&gt;")
				.contains("&#39;xss&#39;");
	}

	@Test
	void handlesNullValuesSafelyInEscape() {
		EmailContent content = EmailTemplate.render("Heading", null, "Body", "Button", "http://test", null);
		assertThat(content.html()).isNotNull();
		assertThat(content.plainText()).isNotNull();
	}
}
