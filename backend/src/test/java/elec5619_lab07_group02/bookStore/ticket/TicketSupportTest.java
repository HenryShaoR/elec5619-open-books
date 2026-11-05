package elec5619_lab07_group02.bookStore.ticket;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import elec5619_lab07_group02.bookStore.sell.SellException;

class TicketSupportTest {
    @Test
    void ticketDefaultsMatchDraftLifecycleAndGeneralHandlerNeedsNoPreview() {
        Ticket ticket = new Ticket() {};
        assertThat(ticket.getId()).isNull();
        assertThat(ticket.getType()).isNull();
        assertThat(ticket.getState()).isEqualTo(Ticket.State.DRAFT);
        assertThat(ticket.getVersion()).isZero();
        TicketHandler handler = mock(TicketHandler.class, CALLS_REAL_METHODS);
        assertThat(handler.preview(ticket)).isNull();
    }

    @Test
    void ticketErrorsPreserveStatusAndProvideConflictGuidance() {
        var handler = new TicketExceptionHandler();
        assertThat(handler.sell(SellException.bookNotFound()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(handler.status(new ResponseStatusException(HttpStatus.BAD_REQUEST)).getBody())
                .containsEntry("message", "Ticket operation failed.");
        assertThat(handler.conflict(new OptimisticLockingFailureException("stale")).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(handler.conflict(new OptimisticLockingFailureException("stale")).getBody().get("message")).contains("Refresh");
    }

    @Test
    void monetaryValidationRequiresAmountsOnlyWhenRequested() {
        assertThat(PhysicalTicketSupport.money(null, false)).isNull();
        assertThatThrownBy(() -> PhysicalTicketSupport.money(null, true)).hasMessageContaining("Enter an amount");
        assertThat(PhysicalTicketSupport.money(BigDecimal.TEN, true)).isEqualTo(new BigDecimal("10.00"));
        assertThatThrownBy(() -> PhysicalTicketSupport.item(new GeneralTicket(), mock(TicketDataRepository.class), false))
                .hasMessageContaining("Select a physical book");
    }
}
