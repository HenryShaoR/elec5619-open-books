package elec5619_lab07_group02.bookStore.ebook;

import java.util.List;
import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;

public record EbookLookupResponse(String title, List<String> authors, String isbn13,
        String isbn10, Integer pageNumber, String description, String coverImage,
        String publishYear, String publisher, String provider, String format) {
    public static EbookLookupResponse from(BookCandidateDto candidate, String format) {
        return new EbookLookupResponse(candidate.title(), candidate.authors(),
                candidate.isbn13(), candidate.isbn10(), candidate.pageNumber(),
                candidate.description(), candidate.coverImage(), candidate.publishYear(),
                candidate.publisher(), candidate.provider(), format);
    }
}
