package elec5619_lab07_group02.bookStore.ebook;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ebooks")
public class EbookCatalogueController {
    private final EbookService ebooks;

    public EbookCatalogueController(EbookService ebooks) { this.ebooks = ebooks; }

    @GetMapping
    public List<EbookResponse> list() { return ebooks.list(); }

    @GetMapping("/{id}")
    public EbookResponse get(@PathVariable long id) { return ebooks.find(id); }

    @ExceptionHandler(EbookException.class)
    public ResponseEntity<Map<String, Object>> failure(EbookException error) {
        return ResponseEntity.status(error.getStatus()).body(Map.of(
                "timestamp", Instant.now().toString(),
                "status", error.getStatus().value(), "message", error.getMessage()));
    }
}
