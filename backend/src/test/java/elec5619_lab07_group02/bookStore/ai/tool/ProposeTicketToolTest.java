package elec5619_lab07_group02.bookStore.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.tool.dto.ProposeTicketInput;
import elec5619_lab07_group02.bookStore.ai.tool.dto.ProposeTicketResult;
import elec5619_lab07_group02.bookStore.repository.BookReturnRepository;
import elec5619_lab07_group02.bookStore.ticket.Ticket;
import elec5619_lab07_group02.bookStore.ticket.TicketDataRepository;
import elec5619_lab07_group02.bookStore.ticket.TicketRepository;

class ProposeTicketToolTest {

	private TicketRepository ticketRepository;
	private TicketDataRepository dataRepository;
	private BookReturnRepository returnRepository;
	private ProposeTicketTool tool;

	@BeforeEach
	void setUp() {
		ticketRepository = mock(TicketRepository.class);
		dataRepository = mock(TicketDataRepository.class);
		returnRepository = mock(BookReturnRepository.class);
		tool = new ProposeTicketTool(ticketRepository, dataRepository, returnRepository);
	}

	@Test
	void invalidInputOrTypeCannotProduceAProposal() {
		assertThat(tool.execute(null, 1L, new ArrayList<>()).valid()).isFalse();
		assertThat(tool.execute(new ProposeTicketInput("INVALID", "Help", "Details", null, null, null), 1L, new ArrayList<>()).message())
				.contains("Invalid ticket type");
		assertThat(tool.execute(new ProposeTicketInput("GENERAL", "Help", "Details", null, null, null), new ArrayList<>()).valid()).isFalse();
	}

	@Test
	void generalProposalTruncatesFieldsToTicketLimits() {
		var result = tool.execute(new ProposeTicketInput("GENERAL", "S".repeat(210), "D".repeat(5100), null, null, null), 1L, new ArrayList<>());
		assertThat(result.valid()).isTrue();
		assertThat(result.proposal().subject()).hasSize(200);
		assertThat(result.proposal().description()).hasSize(5000);
	}

	@Test
	void providesCorrectNameAndSchema() {
		assertThat(tool.getName()).isEqualTo("propose_ticket");
		assertThat(tool.getDescription()).contains("proposes a customer support ticket");
		assertThat(tool.getParameterSchema()).containsKey("properties");
		assertThat(tool.getInputType()).isEqualTo(ProposeTicketInput.class);
	}

	@Test
	void rejectsUnauthenticatedUser() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		ProposeTicketInput input = new ProposeTicketInput("GENERAL", "Help", "Need info", null, null, null);

		ProposeTicketResult result = tool.execute(input, null, frontendRpcs);

		assertThat(result.valid()).isFalse();
		assertThat(result.message()).contains("signed in");
		assertThat(frontendRpcs).isEmpty();
	}

	@Test
	void rejectsSellTicketAndDirectsToSellPage() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		ProposeTicketInput input = new ProposeTicketInput("SELL", "Sell Dune", "Used copy", null, null, null);

		ProposeTicketResult result = tool.execute(input, 1L, frontendRpcs);

		assertThat(result.valid()).isFalse();
		assertThat(result.message()).contains("/sell");
		assertThat(frontendRpcs).isEmpty();
	}

	@Test
	void rejectsBlankSubject() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		ProposeTicketInput input = new ProposeTicketInput("GENERAL", "   ", "Details", null, null, null);

		ProposeTicketResult result = tool.execute(input, 1L, frontendRpcs);

		assertThat(result.valid()).isFalse();
		assertThat(result.message()).contains("subject is required");
		assertThat(frontendRpcs).isEmpty();
	}

	@Test
	void proposesGeneralTicketSuccessfully() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		ProposeTicketInput input = new ProposeTicketInput("GENERAL", "Opening hours", "When are you open?", null, null, null);

		ProposeTicketResult result = tool.execute(input, 1L, frontendRpcs);

		assertThat(result.valid()).isTrue();
		assertThat(result.proposal()).isNotNull();
		assertThat(result.proposal().type()).isEqualTo("GENERAL");
		assertThat(result.proposal().subject()).isEqualTo("Opening hours");
		assertThat(result.proposal().orderId()).isNull();
		assertThat(frontendRpcs).hasSize(1);
		assertThat(frontendRpcs.get(0).name()).isEqualTo("propose_ticket");
	}

	@Test
	void rejectsMissingOrderOrCopyIdForReturn() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		ProposeTicketInput input = new ProposeTicketInput("RETURN", "Return book", "Done reading", null, 5L, null);

		ProposeTicketResult result = tool.execute(input, 1L, frontendRpcs);

		assertThat(result.valid()).isFalse();
		assertThat(result.message()).contains("Order ID and Copy ID are required");
		assertThat(frontendRpcs).isEmpty();
	}

	@Test
	void rejectsItemOwnedByDifferentUser() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		TicketDataRepository.Item item = new TicketDataRepository.Item(
				99L, "Dune", "123", "PAPER", "borrow", "PAID",
				new BigDecimal("30.00"), new BigDecimal("5.00"), null);

		when(dataRepository.item(10L, 5L, false)).thenReturn(item);

		ProposeTicketInput input = new ProposeTicketInput("RETURN", "Return Dune", "Finished", 10L, 5L, null);
		ProposeTicketResult result = tool.execute(input, 1L, frontendRpcs);

		assertThat(result.valid()).isFalse();
		assertThat(result.message()).contains("does not belong to your account");
		assertThat(frontendRpcs).isEmpty();
	}

	@Test
	void rejectsDigitalFormatForReturnOrRefund() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		TicketDataRepository.Item item = new TicketDataRepository.Item(
				1L, "Dune eBook", "123", "EBOOK", "buy", "PAID",
				new BigDecimal("15.00"), null, null);

		when(dataRepository.item(10L, 5L, false)).thenReturn(item);

		ProposeTicketInput input = new ProposeTicketInput("REFUND", "Refund eBook", "Did not like", 10L, 5L, null);
		ProposeTicketResult result = tool.execute(input, 1L, frontendRpcs);

		assertThat(result.valid()).isFalse();
		assertThat(result.message()).contains("Digital books");
		assertThat(frontendRpcs).isEmpty();
	}

	@Test
	void rejectsDuplicateActiveTicket() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		TicketDataRepository.Item item = new TicketDataRepository.Item(
				1L, "Dune", "123", "PAPER", "borrow", "PAID",
				new BigDecimal("30.00"), new BigDecimal("5.00"), null);

		when(dataRepository.item(10L, 5L, false)).thenReturn(item);
		when(ticketRepository.existsByTypeAndOrderIdAndBookCopyIdAndStateNot(
				eq(Ticket.Type.RETURN), eq(10L), eq(5L), eq(Ticket.State.CLOSED))).thenReturn(true);

		ProposeTicketInput input = new ProposeTicketInput("RETURN", "Return Dune", "Finished", 10L, 5L, null);
		ProposeTicketResult result = tool.execute(input, 1L, frontendRpcs);

		assertThat(result.valid()).isFalse();
		assertThat(result.message()).contains("already has a Draft or Open RETURN ticket");
		assertThat(frontendRpcs).isEmpty();
	}

	@Test
	void proposesReturnTicketSuccessfully() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		TicketDataRepository.Item item = new TicketDataRepository.Item(
				1L, "Dune", "123", "PAPER", "borrow", "PAID",
				new BigDecimal("30.00"), new BigDecimal("5.00"), null);

		when(dataRepository.item(10L, 5L, false)).thenReturn(item);
		when(ticketRepository.existsByTypeAndOrderIdAndBookCopyIdAndStateNot(
				eq(Ticket.Type.RETURN), eq(10L), eq(5L), eq(Ticket.State.CLOSED))).thenReturn(false);
		when(returnRepository.find(10L, 5L)).thenReturn(Optional.empty());

		ProposeTicketInput input = new ProposeTicketInput("RETURN", "Return Dune", "Finished", 10L, 5L, null);
		ProposeTicketResult result = tool.execute(input, 1L, frontendRpcs);

		assertThat(result.valid()).isTrue();
		assertThat(result.proposal()).isNotNull();
		assertThat(result.proposal().type()).isEqualTo("RETURN");
		assertThat(result.proposal().bookTitle()).isEqualTo("Dune");
		assertThat(result.proposal().orderId()).isEqualTo(10L);
		assertThat(result.proposal().bookCopyId()).isEqualTo(5L);
		assertThat(frontendRpcs).hasSize(1);
		assertThat(frontendRpcs.get(0).name()).isEqualTo("propose_ticket");
	}

	@Test
	void rejectsRefundWhenExpectedAmountExceedsRemainingBalance() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		TicketDataRepository.Item item = new TicketDataRepository.Item(
				1L, "Clean Code", "456", "HARDCOVER", "buy", "PAID",
				new BigDecimal("50.00"), null, null);

		when(dataRepository.item(20L, 8L, false)).thenReturn(item);
		when(dataRepository.itemRefunds(20L, 8L)).thenReturn(new BigDecimal("20.00")); // $30 remaining

		ProposeTicketInput input = new ProposeTicketInput("REFUND", "Refund book", "Damaged", 20L, 8L, new BigDecimal("35.00"));
		ProposeTicketResult result = tool.execute(input, 1L, frontendRpcs);

		assertThat(result.valid()).isFalse();
		assertThat(result.message()).contains("exceeds the remaining refundable balance of $30.00");
		assertThat(frontendRpcs).isEmpty();
	}

	@Test
	void proposesRefundTicketSuccessfullyWithExpectedAmount() {
		List<AiFunctionCall> frontendRpcs = new ArrayList<>();
		TicketDataRepository.Item item = new TicketDataRepository.Item(
				1L, "Clean Code", "456", "HARDCOVER", "buy", "PAID",
				new BigDecimal("50.00"), null, null);

		when(dataRepository.item(20L, 8L, false)).thenReturn(item);
		when(dataRepository.itemRefunds(20L, 8L)).thenReturn(new BigDecimal("10.00")); // $40 remaining
		when(ticketRepository.existsByTypeAndOrderIdAndBookCopyIdAndStateNot(
				eq(Ticket.Type.REFUND), eq(20L), eq(8L), eq(Ticket.State.CLOSED))).thenReturn(false);

		ProposeTicketInput input = new ProposeTicketInput("REFUND", "Refund book", "Damaged cover", 20L, 8L, new BigDecimal("25.00"));
		ProposeTicketResult result = tool.execute(input, 1L, frontendRpcs);

		assertThat(result.valid()).isTrue();
		assertThat(result.proposal()).isNotNull();
		assertThat(result.proposal().type()).isEqualTo("REFUND");
		assertThat(result.proposal().bookTitle()).isEqualTo("Clean Code");
		assertThat(result.proposal().paidAmount()).isEqualTo(new BigDecimal("50.00"));
		assertThat(result.proposal().refundableAmount()).isEqualTo(new BigDecimal("40.00"));
		assertThat(result.proposal().expectedAmount()).isEqualTo(new BigDecimal("25.00"));
		assertThat(frontendRpcs).hasSize(1);
	}
}

