package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import elec5619_lab07_group02.bookStore.ai.tool.dto.FindUserTicketsInput;
import elec5619_lab07_group02.bookStore.ticket.Ticket;
import elec5619_lab07_group02.bookStore.ticket.TicketResponse;
import elec5619_lab07_group02.bookStore.ticket.TicketService;

class FindUserTicketsToolTest {

	private TicketService ticketService;
	private TicketToolCache cache;
	private FindUserTicketsTool tool;

	@BeforeEach
	void setUp() {
		ticketService = mock(TicketService.class);
		cache = mock(TicketToolCache.class);
		tool = new FindUserTicketsTool(ticketService, cache);
	}

	@Test
	void specificTicketMustMatchRequestedTypeAndState() {
		when(ticketService.get(1L, 5L)).thenReturn(sampleTicket(5L, Ticket.Type.RETURN, Ticket.State.OPEN));
		assertThat(tool.execute(new FindUserTicketsInput(5L, "REFUND", null), 1L, new ArrayList<>())).isEmpty();
		assertThat(tool.execute(new FindUserTicketsInput(5L, null, "CLOSED"), 1L, new ArrayList<>())).isEmpty();
		org.mockito.Mockito.verifyNoInteractions(cache);
	}

	@Test
	void serviceFailuresDoNotExposeTicketsOrSeedCache() {
		when(ticketService.get(1L, 5L)).thenThrow(new IllegalStateException("Unavailable"));
		when(ticketService.mine(1L)).thenThrow(new IllegalStateException("Unavailable"));
		assertThat(tool.execute(new FindUserTicketsInput(5L, null, null), 1L, new ArrayList<>())).isEmpty();
		assertThat(tool.execute(new FindUserTicketsInput(null, null, null), 1L, new ArrayList<>())).isEmpty();
		org.mockito.Mockito.verifyNoInteractions(cache);
	}

	private TicketResponse sampleTicket(Long id, Ticket.Type type, Ticket.State state) {
		return new TicketResponse(
				id, type, state, null,
				1L, "alice", "Test Ticket " + id, "Description", null,
				Instant.now(), Instant.now(), null, null, 1L,
				10L, 5L, "Book " + id, "123", new BigDecimal("20.00"),
				null, null, new BigDecimal("20.00"), BigDecimal.ZERO, new BigDecimal("20.00"),
				null, null, null, null, null, null);
	}

	@Test
	void providesCorrectNameAndSchema() {
		assertThat(tool.getName()).isEqualTo("find_user_tickets");
		assertThat(tool.getDescription()).contains("signed-in user's customer support tickets");
		assertThat(tool.getParameterSchema()).containsKey("properties");
		assertThat(tool.getInputType()).isEqualTo(FindUserTicketsInput.class);
	}

	@Test
	void returnsEmptyWhenUnauthenticated() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		List<TicketResponse> results = tool.execute(new FindUserTicketsInput(null, null, null), null, frontendRpcs);

		assertThat(results).isEmpty();
	}

	@Test
	void looksUpSpecificTicketById() {
		TicketResponse ticket = sampleTicket(5L, Ticket.Type.RETURN, Ticket.State.OPEN);
		when(ticketService.get(1L, 5L)).thenReturn(ticket);

		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		List<TicketResponse> results = tool.execute(new FindUserTicketsInput(5L, null, null), 1L, frontendRpcs);

		assertThat(results).containsExactly(ticket);
		verify(cache).cacheAll(eq(1L), any());
	}

	@Test
	void filtersUserTicketsByTypeAndState() {
		TicketResponse t1 = sampleTicket(1L, Ticket.Type.RETURN, Ticket.State.OPEN);
		TicketResponse t2 = sampleTicket(2L, Ticket.Type.REFUND, Ticket.State.OPEN);
		TicketResponse t3 = sampleTicket(3L, Ticket.Type.RETURN, Ticket.State.CLOSED);

		when(ticketService.mine(1L)).thenReturn(List.of(t1, t2, t3));

		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		FindUserTicketsInput input = new FindUserTicketsInput(null, "RETURN", "OPEN");
		List<TicketResponse> results = tool.execute(input, 1L, frontendRpcs);

		assertThat(results).containsExactly(t1);
		verify(cache).cacheAll(eq(1L), eq(List.of(t1)));
	}
}

