package elec5619_lab07_group02.bookStore.dto.request;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Metadata submitted with an EPUB; the edition remains a normal book row. */
public record DigitalBookUploadRequest(
        @NotBlank @Size(max = 200) String title,
        List<String> authors,
        @NotBlank String isbn13,
        String isbn10,
        Integer pageNumber,
        String description,
        String coverImage,
        String publishYear,
        String publisher,
        @DecimalMin("0.0") @Digits(integer = 8, fraction = 2) BigDecimal buyPrice,
        @DecimalMin("0.0") @Digits(integer = 8, fraction = 2) BigDecimal rentPrice) {}
