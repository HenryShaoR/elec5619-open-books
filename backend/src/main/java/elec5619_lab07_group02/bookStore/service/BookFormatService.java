package elec5619_lab07_group02.bookStore.service;

import java.time.Duration;
import java.util.Locale;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

/** Classifies an ISBN using the existing catalogue, then Open Library metadata. */
@Service
public class BookFormatService {
    private final BookEditionRepository editions;
    private final RestClient openLibrary;

    public BookFormatService(BookEditionRepository editions) {
        this.editions = editions;
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(5));
        requests.setReadTimeout(Duration.ofSeconds(10));
        this.openLibrary = RestClient.builder().baseUrl("https://openlibrary.org")
                .requestFactory(requests).defaultHeader("User-Agent", "OpenBooks/1.0")
                .build();
    }

    public String classifyIsbn(String isbn) {
        var local = editions.findByIsbnAny(isbn);
        if (local.isPresent()) {
            String localType = local.get().getBookType();
            if ("AUDIOBOOK".equalsIgnoreCase(localType)) {
                return "AUDIOBOOK";
            }
            return "EBOOK".equalsIgnoreCase(localType) ? "EBOOK" : "PAPER";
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
        if (value.contains("audio") || value.contains("sound") || value.contains("spoken")
                || value.contains("mp3") || value.contains("cd") || value.contains("cassette")) return "AUDIOBOOK";
        if (value.contains("ebook") || value.contains("e-book") || value.contains("electronic")
                || value.contains("digital") || value.contains("epub") || value.contains("kindle")) return "EBOOK";
        if (value.contains("paper") || value.contains("hardcover") || value.contains("hardback")
                || value.contains("softcover") || value.contains("print")) return "PAPER";
        return "UNKNOWN";
    }

    private record EditionFormat(String physical_format) {}
}
