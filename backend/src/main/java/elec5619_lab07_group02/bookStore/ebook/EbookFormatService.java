package elec5619_lab07_group02.bookStore.ebook;

import java.time.Duration;
import java.util.Locale;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

/** Format check kept inside the eBook module so the shared Open Library client is untouched. */
@Service
public class EbookFormatService {
    private final BookEditionRepository editions;
    private final RestClient openLibrary;

    public EbookFormatService(BookEditionRepository editions) {
        this.editions = editions;
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(5));
        requests.setReadTimeout(Duration.ofSeconds(10));
        this.openLibrary = RestClient.builder().baseUrl("https://openlibrary.org")
                .requestFactory(requests).defaultHeader("User-Agent", "OpenBooks/1.0 (ebook-module)")
                .build();
    }

    public String classifyIsbn(String isbn) {
        var local = editions.findByIsbnAny(isbn);
        if (local.isPresent()) {
            return "EBOOK".equalsIgnoreCase(local.get().getBookType()) ? "EBOOK" : "PAPER";
        }
        try {
            EditionFormat edition = openLibrary.get().uri("/isbn/" + isbn + ".json")
                    .retrieve().body(EditionFormat.class);
            return classifyFormat(edition == null ? null : edition.physical_format());
        } catch (Exception unavailable) {
            return "UNKNOWN";
        }
    }

    public static String classifyFormat(String physicalFormat) {
        if (physicalFormat == null) return "UNKNOWN";
        String value = physicalFormat.toLowerCase(Locale.ROOT);
        if (value.contains("ebook") || value.contains("e-book") || value.contains("electronic")
                || value.contains("digital") || value.contains("epub") || value.contains("kindle")) return "EBOOK";
        if (value.contains("paper") || value.contains("hardcover") || value.contains("hardback")
                || value.contains("softcover") || value.contains("print")) return "PAPER";
        return "UNKNOWN";
    }

    public record EditionFormat(String physical_format) {}
}
