package elec5619_lab07_group02.bookStore.ebook;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import elec5619_lab07_group02.bookStore.provider.BookProviderClient;
import elec5619_lab07_group02.bookStore.service.BookAdminService;

@Service
public class EbookLookupService {
    private final BookAdminService books;
    private final EbookFormatService formats;

    public EbookLookupService(BookAdminService books, EbookFormatService formats) {
        this.books = books;
        this.formats = formats;
    }

    public EbookLookupResponse lookup(String rawIsbn) {
        String isbn = BookProviderClient.cleanIsbn(rawIsbn);
        if (!BookProviderClient.isValidIsbn13(isbn)) {
            throw new EbookException(HttpStatus.BAD_REQUEST, "A valid ISBN-13 is required for an eBook.");
        }
        var candidate = books.lookupCandidateByIsbn(isbn)
                .orElseThrow(() -> new EbookException(HttpStatus.NOT_FOUND,
                        "ISBN not found in Open Library or the catalogue."));
        return EbookLookupResponse.from(candidate, formats.classifyIsbn(isbn));
    }
}
