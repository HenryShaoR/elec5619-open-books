package elec5619_lab07_group02.bookStore.dto.request;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Metadata submitted for digital edition creation after direct-to-S3 upload. */
public record DigitalBookUploadRequest(
        @NotBlank @Size(max = 200) String title,
        List<String> authors,
        @NotBlank String isbn13,
        Integer pageNumber,
        String description,
        String coverImage,
        String publishYear,
        String publisher,
        @DecimalMin("0.0") @Digits(integer = 8, fraction = 2) BigDecimal buyPrice,
        @NotBlank String storageKey,
        List<String> tags) {

    public DigitalBookUploadRequest(
            String title,
            List<String> authors,
            String isbn13,
            Integer pageNumber,
            String description,
            String coverImage,
            String publishYear,
            String publisher,
            BigDecimal buyPrice,
            String storageKey) {
        this(title, authors, isbn13, pageNumber, description, coverImage, publishYear, publisher, buyPrice, storageKey, List.of());
    }
}
