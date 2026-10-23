package elec5619_lab07_group02.bookStore.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record PurchaseHistoryResponse(
        String bookTitle,
        String isbn13,
        Instant purchaseDate,
        BigDecimal paymentAmount,
        String orderStatus,
        String transactionMode,
        BigDecimal rentPrice,
        Long bookCopyId,
        Instant returnTime,
        Long editionId,
        String coverImage,
        String bookType
) {
    public PurchaseHistoryResponse(
            String bookTitle,
            String isbn13,
            Instant purchaseDate,
            BigDecimal paymentAmount,
            String orderStatus,
            String transactionMode,
            BigDecimal rentPrice,
            Long bookCopyId,
            Instant returnTime) {
        this(bookTitle, isbn13, purchaseDate, paymentAmount, orderStatus, transactionMode, rentPrice, bookCopyId, returnTime, null, null, null);
    }

    public PurchaseHistoryResponse(
            String bookTitle,
            String isbn13,
            Instant purchaseDate,
            BigDecimal paymentAmount,
            String orderStatus,
            String transactionMode,
            BigDecimal rentPrice,
            Long bookCopyId,
            Instant returnTime,
            Long editionId) {
        this(bookTitle, isbn13, purchaseDate, paymentAmount, orderStatus, transactionMode, rentPrice, bookCopyId, returnTime, editionId, null, null);
    }

    public PurchaseHistoryResponse(
            String bookTitle,
            String isbn13,
            Instant purchaseDate,
            BigDecimal paymentAmount,
            String orderStatus,
            String transactionMode,
            BigDecimal rentPrice,
            Long bookCopyId,
            Instant returnTime,
            Long editionId,
            String coverImage) {
        this(bookTitle, isbn13, purchaseDate, paymentAmount, orderStatus, transactionMode, rentPrice, bookCopyId, returnTime, editionId, coverImage, null);
    }
}
