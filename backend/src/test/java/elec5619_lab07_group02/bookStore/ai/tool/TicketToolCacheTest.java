package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.ticket.Ticket;
import elec5619_lab07_group02.bookStore.ticket.TicketResponse;
import elec5619_lab07_group02.bookStore.ticket.TicketService;
import elec5619_lab07_group02.bookStore.util.ExpiringStore;

class TicketToolCacheTest {

	private ExpiringStore store;
	private TicketService ticketService;
	private TicketToolCache cache;

	@BeforeEach
	void setUp() {
		store = mock(ExpiringStore.class);
		ticketService = mock(TicketService.class);
		cache = new TicketToolCache(store, ticketService);
	}

	@Test
	void missingContextOrServiceFailureReturnsEmpty() {
		assertThat(cache.resolveById(null, 7L)).isEmpty();
		assertThat(new TicketToolCache(store, null).resolveById(1L, 7L)).isEmpty();
		when(ticketService.get(1L, 7L)).thenThrow(new IllegalStateException("Unavailable"));
		assertThat(cache.resolveById(1L, 7L)).isEmpty();
	}

	private TicketResponse sampleTicket(Long id, Ticket.Type type, Ticket.State state) {
		return new TicketResponse(
				id, type, state, null,
				1L, "alice", "Test Subject", "Test Description", null,
				Instant.now(), Instant.now(), null, null, 1L,
				10L, 5L, "Dune", "12345", new BigDecimal("30.00"),
				null, null, new BigDecimal("30.00"), BigDecimal.ZERO, new BigDecimal("30.00"),
				null, null, null, null, null, null);
	}

	@Test
	void cachesTicketResponseWithExpectedKeyAndTtl() {
		TicketResponse ticket = sampleTicket(7L, Ticket.Type.RETURN, Ticket.State.OPEN);
		cache.cacheAll(1L, List.of(ticket));

		verify(store).put(eq("ai:ticket-tool:1:7"), any(String.class), eq(Duration.ofMinutes(1)));
	}

	@Test
	void resolvesFromRedisWhenPresent() {
		when(store.get("ai:ticket-tool:1:7")).thenReturn(Optional.of("""
				{
					"id": 7,
					"type": "RETURN",
					"state": "OPEN",
					"requesterId": 1,
					"requesterName": "alice",
					"subject": "Cached Ticket",
					"description": "Cached Description",
					"version": 1
				}
				"""));

		Optional<TicketResponse> resolved = cache.resolveById(1L, 7L);

		assertThat(resolved).isPresent();
		assertThat(resolved.get().id()).isEqualTo(7L);
		assertThat(resolved.get().subject()).isEqualTo("Cached Ticket");
	}

	@Test
	void fallsBackToTicketServiceWhenRedisMisses() {
		when(store.get("ai:ticket-tool:1:7")).thenReturn(Optional.empty());
		TicketResponse dbTicket = sampleTicket(7L, Ticket.Type.RETURN, Ticket.State.OPEN);
		when(ticketService.get(1L, 7L)).thenReturn(dbTicket);

		Optional<TicketResponse> resolved = cache.resolveById(1L, 7L);

		assertThat(resolved).isPresent();
		assertThat(resolved.get().id()).isEqualTo(7L);
		verify(ticketService).get(1L, 7L);
	}

	@Test
	void resolvesMultipleIdsInOrder() {
		TicketResponse t1 = sampleTicket(1L, Ticket.Type.GENERAL, Ticket.State.OPEN);
		TicketResponse t2 = sampleTicket(2L, Ticket.Type.REFUND, Ticket.State.CLOSED);

		when(store.get("ai:ticket-tool:1:1")).thenReturn(Optional.empty());
		when(store.get("ai:ticket-tool:1:2")).thenReturn(Optional.empty());
		when(ticketService.get(1L, 1L)).thenReturn(t1);
		when(ticketService.get(1L, 2L)).thenReturn(t2);

		List<TicketResponse> results = cache.resolveByIds(1L, List.of(1L, 2L));

		assertThat(results).hasSize(2);
		assertThat(results.get(0).id()).isEqualTo(1L);
		assertThat(results.get(1).id()).isEqualTo(2L);
	}
}

