package elec5619_lab07_group02.bookStore.dto.response;

import static org.assertj.core.api.Assertions.assertThat;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class PurchaseHistoryResponseTest {
    @Test
    void compatibilityConstructorsPreserveEditionAndCoverAndDefaultNewFields() {
        Instant purchased = Instant.parse("2026-01-01T00:00:00Z");
        var edition = new PurchaseHistoryResponse("Book", "isbn", purchased, BigDecimal.TEN, "PAID", "buy", null, 11L, null, 21L);
        var covered = new PurchaseHistoryResponse("Book", "isbn", purchased, BigDecimal.TEN, "PAID", "buy", null, 11L, null, 21L, "/cover.jpg");
        assertThat(edition).isEqualTo(new PurchaseHistoryResponse("Book", "isbn", purchased, BigDecimal.TEN, "PAID", "buy", null, 11L, null, 21L, null, null));
        assertThat(covered).isEqualTo(new PurchaseHistoryResponse("Book", "isbn", purchased, BigDecimal.TEN, "PAID", "buy", null, 11L, null, 21L, "/cover.jpg", null));
    }
}
