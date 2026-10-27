package elec5619_lab07_group02.bookStore.ticket;

import static org.assertj.core.api.Assertions.*;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class BookReturnCalculationTest {
    @Test void fractionalWeeksIncludeSubsecondBoundaries() {
        var start = Instant.parse("2026-10-01T00:00:00Z");
        assertThat(BookReturnTicketHandler.borrowedWeeks(start,start)).isZero();
        assertThat(BookReturnTicketHandler.borrowedWeeks(start,start.plusNanos(1))).isEqualTo(1);
        assertThat(BookReturnTicketHandler.borrowedWeeks(start,start.plusSeconds(604800))).isEqualTo(1);
        assertThat(BookReturnTicketHandler.borrowedWeeks(start,start.plusSeconds(604800).plusNanos(1))).isEqualTo(2);
        assertThat(BookReturnTicketHandler.borrowedWeeks(start,start.plusSeconds(1209600))).isEqualTo(2);
        assertThatThrownBy(() -> BookReturnTicketHandler.borrowedWeeks(start,start.minusNanos(1))).hasMessageContaining("invalid");
    }
    @Test void rentalRefundIsBoundedByZeroAndOriginalPrice() {
        assertThat(BookReturnTicketHandler.refundAmount(new BigDecimal("30"),new BigDecimal("4"),2)).isEqualByComparingTo("22");
        assertThat(BookReturnTicketHandler.refundAmount(new BigDecimal("30"),new BigDecimal("4"),8)).isEqualByComparingTo("0");
        assertThat(BookReturnTicketHandler.refundAmount(new BigDecimal("30"),BigDecimal.ZERO,8)).isEqualByComparingTo("30");
        assertThatThrownBy(() -> BookReturnTicketHandler.refundAmount(new BigDecimal("30"),null,2)).hasMessageContaining("missing or invalid");
    }
}
