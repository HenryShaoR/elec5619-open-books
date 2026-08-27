package elec5619_lab07_group02.bookStore.email;

/**
 * One message rendered in both representations.
 *
 * <p>Sending {@code multipart/alternative} rather than HTML alone keeps the
 * message readable in plain-text clients and reads as less spam-like to
 * filters, which matters for deliverability of verification links.
 */
public record EmailContent(String plainText, String html) {
}
