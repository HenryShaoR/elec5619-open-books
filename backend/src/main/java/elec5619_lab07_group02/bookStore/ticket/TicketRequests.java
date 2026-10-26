package elec5619_lab07_group02.bookStore.ticket;

import java.math.BigDecimal;
import jakarta.validation.constraints.*;

public final class TicketRequests {
    private TicketRequests() {}
    public record Create(@NotNull Ticket.Type type, @Size(max = 200) String subject,
            @Size(max = 5000) String description, Long orderId, Long bookCopyId,
            BigDecimal expectedAmount, @Size(max = 32) String isbn, BigDecimal price) {}
    public record Edit(@NotNull Long version, @Size(max = 200) String subject,
            @Size(max = 5000) String description, BigDecimal expectedAmount,
            @Size(max = 32) String isbn, BigDecimal price) {}
    public record Version(@NotNull Long version) {}
    public record Resolve(@NotNull Long version, @NotNull Ticket.Resolution resolution,
            @Size(max = 2000) String adminNote, BigDecimal refundAmount, Boolean received,
            @jakarta.validation.Valid elec5619_lab07_group02.bookStore.dto.request.CopyRequest copy) {
        public Resolve(Long version, Ticket.Resolution resolution, String adminNote, BigDecimal refundAmount, Boolean received) {
            this(version, resolution, adminNote, refundAmount, received, null);
        }
    }
}
