package elec5619_lab07_group02.bookStore.ebook;

import java.time.Instant;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.security.AdminAccess;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/ebooks")
public class EbookController {
    private final EbookService ebooks;
    private final EbookLookupService lookup;
    private final AdminAccess adminAccess;

    public EbookController(EbookService ebooks, EbookLookupService lookup, AdminAccess adminAccess) {
        this.ebooks = ebooks;
        this.lookup = lookup;
        this.adminAccess = adminAccess;
    }

    @GetMapping("/lookup/{isbn}")
    public EbookLookupResponse lookup(@PathVariable String isbn, HttpServletRequest request) {
        adminAccess.require(request);
        return lookup.lookup(isbn);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<EbookResponse> upload(@Valid @RequestPart("book") EbookUploadRequest metadata,
            @RequestPart("epub") MultipartFile epub, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ebooks.upload(metadata, epub, adminAccess.require(request)));
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class,
            BookAdminException.class, EbookException.class, LoginException.class})
    public ResponseEntity<Map<String, Object>> failure(RuntimeException error) {
        HttpStatus status = error instanceof EbookException ebookError ? ebookError.getStatus()
                : error instanceof BookAdminException bookError ? bookError.getStatus()
                : error instanceof LoginException loginError ? loginError.getStatus()
                : error instanceof IllegalStateException ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(Map.of("timestamp", Instant.now().toString(),
                "status", status.value(), "message", error.getMessage()));
    }
}
