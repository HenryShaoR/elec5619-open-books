package elec5619_lab07_group02.bookStore.ebook;

import org.springframework.http.HttpStatus;

public class EbookException extends RuntimeException {
    private final HttpStatus status;

    public EbookException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() { return status; }
}
