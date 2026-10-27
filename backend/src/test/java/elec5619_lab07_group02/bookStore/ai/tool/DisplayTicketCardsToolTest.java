package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.dto.DisplayTicketCardsInput;
import elec5619_lab07_group02.bookStore.ticket.Ticket;
import elec5619_lab07_group02.bookStore.ticket.TicketResponse;

class DisplayTicketCardsToolTest {

	private TicketToolCache cache;
	private DisplayTicketCardsTool tool;

	@BeforeEach
	void setUp() {
		cache = mock(TicketToolCache.class);
		tool = new DisplayTicketCardsTool(cache);
	}

	@Test
	void providesCorrectNameAndSchema() {
		assertThat(tool.getName()).isEqualTo("display_ticket_cards");
		assertThat(tool.getDescription()).contains("interactive ticket cards");
		assertThat(tool.getParameterSchema()).containsKey("properties");
		assertThat(tool.getInputType()).isEqualTo(DisplayTicketCardsInput.class);
	}

	@Test
	void resolvesTicketsAndEmitsFrontendRpcReturningNull() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		TicketResponse ticket = new TicketResponse(
				5L, Ticket.Type.RETURN, Ticket.State.OPEN, null,
				1L, "alice", "Return Dune", "Finished", null,
				Instant.now(), Instant.now(), null, null, 1L,
				10L, 2L, "Dune", "123", new BigDecimal("30.00"),
				null, null, new BigDecimal("30.00"), BigDecimal.ZERO, new BigDecimal("30.00"),
				null, null, null, null, null, null);

		when(cache.resolveByIds(1L, List.of(5L))).thenReturn(List.of(ticket));

		Void output = tool.execute(new DisplayTicketCardsInput(List.of(5L)), 1L, frontendRpcs);

		assertThat(output).isNull();
		verify(cache).resolveByIds(1L, List.of(5L));
		assertThat(frontendRpcs).hasSize(1);
		assertThat(frontendRpcs.get(0).name()).isEqualTo("display_ticket_cards");
		assertThat(frontendRpcs.get(0).parameters()).isEqualTo(List.of(ticket));
	}

	@Test
	void handlesNullUserOrEmptyGracefully() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		assertThat(tool.execute(new DisplayTicketCardsInput(List.of(5L)), null, frontendRpcs)).isNull();
		assertThat(tool.execute(new DisplayTicketCardsInput(List.of()), 1L, frontendRpcs)).isNull();
		assertThat(frontendRpcs).isEmpty();
	}
}

