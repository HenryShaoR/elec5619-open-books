package elec5619_lab07_group02.bookStore.email;

/**
 * Renders the Folio-branded shell shared by every transactional email.
 *
 * <p>Layout uses tables and inline styles on purpose — email clients strip
 * {@code <style>} blocks and have patchy flexbox support, so the modern CSS
 * the web app uses would fall apart here.
 */
final class EmailTemplate {

	private EmailTemplate() {
	}

	/** A message whose call to action is a 6-digit code the user retypes. */
	static EmailContent renderCode(
			String heading, String greeting, String body, String code, String footer) {

		String actionHtml = """
				<div style="display:inline-block;background-color:#f4faf0;border:1px solid #dceacd;
				     border-radius:12px;padding:18px 32px;font-family:'Courier New',Courier,monospace;
				     font-size:34px;font-weight:bold;letter-spacing:10px;color:#12300f;">%s</div>
				""".formatted(escape(code));

		return shell(heading, greeting, body, actionHtml, "Your code: " + code, footer);
	}

	/** A message whose call to action is a button linking into the web app. */
	static EmailContent render(
			String heading, String greeting, String body,
			String buttonLabel, String link, String footer) {

		String actionHtml = """
				<a href="%s" style="display:inline-block;background-color:#41692f;color:#ffffff;
				   font-family:Helvetica,Arial,sans-serif;font-size:15px;font-weight:bold;
				   padding:14px 32px;border-radius:8px;text-decoration:none;">%s</a>
				<p style="margin:16px 0 0;font-family:Helvetica,Arial,sans-serif;font-size:12px;
				   line-height:1.5;color:#8ab86a;">
				  If the button doesn't work, paste this into your browser:<br>
				  <span style="word-break:break-all;">%s</span>
				</p>
				""".formatted(escape(link), escape(buttonLabel), escape(link));

		return shell(heading, greeting, body, actionHtml, buttonLabel + ": " + link, footer);
	}

	private static EmailContent shell(
			String heading, String greeting, String body,
			String actionHtml, String actionPlain, String footer) {

		String html = """
				<!doctype html>
				<html lang="en">
				<body style="margin:0;padding:0;background-color:#f4faf0;">
				  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0"
				         style="background-color:#f4faf0;padding:32px 16px;">
				    <tr><td align="center">
				      <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" border="0"
				             style="max-width:560px;background-color:#ffffff;border:1px solid #dceacd;border-radius:16px;">
				        <tr><td style="padding:36px 40px 0;">
				          <span style="font-family:Georgia,'Times New Roman',serif;font-size:26px;font-weight:bold;color:#12300f;">Folio</span>
				          <span style="font-family:Helvetica,Arial,sans-serif;font-size:11px;font-weight:bold;letter-spacing:2px;color:#41692f;">BOOKS</span>
				        </td></tr>
				        <tr><td style="padding:28px 40px 0;font-family:Helvetica,Arial,sans-serif;">
				          <h1 style="margin:0;font-family:Georgia,'Times New Roman',serif;font-size:28px;line-height:1.2;color:#12300f;">%s</h1>
				          <p style="margin:20px 0 0;font-size:15px;line-height:1.6;color:#24401a;">%s</p>
				          <p style="margin:12px 0 0;font-size:15px;line-height:1.6;color:#24401a;">%s</p>
				        </td></tr>
				        <tr><td style="padding:28px 40px 0;">%s</td></tr>
				        <tr><td style="padding:28px 40px 36px;font-family:Helvetica,Arial,sans-serif;">
				          <p style="margin:0;font-size:13px;line-height:1.6;color:#5f9243;">%s</p>
				        </td></tr>
				      </table>
				    </td></tr>
				  </table>
				</body>
				</html>
				""".formatted(escape(heading), escape(greeting), escape(body), actionHtml, escape(footer));

		String plainText = """
				%s

				%s

				%s

				%s

				%s
				""".formatted(heading, greeting, body, actionPlain, footer);

		return new EmailContent(plainText, html);
	}

	/**
	 * Escapes the five XML metacharacters.
	 *
	 * <p>Usernames come straight from the registration form, so a name like
	 * {@code <script>} would otherwise be injected into every email we send.
	 */
	private static String escape(String value) {
		if (value == null) {
			return "";
		}
		return value.replace("&", "&amp;")
				.replace("<", "&lt;")
				.replace(">", "&gt;")
				.replace("\"", "&quot;")
				.replace("'", "&#39;");
	}
}
