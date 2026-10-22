package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.dto.request.CheckoutRequest;
import elec5619_lab07_group02.bookStore.model.BookCopy;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.OrderBooks;
import elec5619_lab07_group02.bookStore.model.OrderBooksId;
import elec5619_lab07_group02.bookStore.model.Orders;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.BookCopyRepository;
import elec5619_lab07_group02.bookStore.repository.OrderBooksRepository;
import elec5619_lab07_group02.bookStore.repository.OrdersRepository;
import elec5619_lab07_group02.bookStore.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceTest {

    @Mock private BookCopyRepository copies;
    @Mock private OrdersRepository orders;
    @Mock private OrderBooksRepository books;
    @Mock private UserRepository users;
    @Mock private elec5619_lab07_group02.bookStore.repository.PaymentRepository paymentRepository;
    @Captor private ArgumentCaptor<List<OrderBooks>> savedBooks;

    private CheckoutService service;
    private User buyer;
    private BookCopy first;
    private BookCopy second;

    @BeforeEach
    void setUp() {
        service = new CheckoutService(copies, orders, books, users, paymentRepository, "http://localhost:5173", false);
        buyer = new User("reader@example.com", "hash", "salt", "reader");
        BookEdition edition = new BookEdition("Dune");
        ReflectionTestUtils.setField(edition, "id", 100L);
        first = new BookCopy(edition, buyer, true, new BigDecimal("20.00"), new BigDecimal("5.00"));
        second = new BookCopy(edition, buyer, true, new BigDecimal("20.00"), new BigDecimal("5.00"));
        ReflectionTestUtils.setField(first, "id", 10L);
        ReflectionTestUtils.setField(second, "id", 11L);
        when(users.findByIdForUpdate(1L)).thenReturn(Optional.of(buyer));
        when(copies.findAvailableForUpdate(List.of(100L))).thenReturn(List.of(first, second));
    }

    @Test
    void mixedCheckoutLinksCopiesToOneOrderAndKeepsPricesActuallyPaid() {
        when(orders.saveAndFlush(any(Orders.class))).thenAnswer(invocation -> {
            Orders order = invocation.getArgument(0);
            ReflectionTestUtils.setField(order, "id", 50L);
            return order;
        });

        service.reserve(1L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(100L, true, 1, "buy", new BigDecimal("20.00")),
                new CheckoutRequest.CheckoutItem(100L, true, 1, "borrow", new BigDecimal("20.00"))
        )), "request-123");

        verify(paymentRepository).create(org.mockito.ArgumentMatchers.eq(50L), org.mockito.ArgumentMatchers.eq("request-123"),
                any(), org.mockito.ArgumentMatchers.eq(4000L), org.mockito.ArgumentMatchers.eq(499L),
                org.mockito.ArgumentMatchers.eq(320L), org.mockito.ArgumentMatchers.eq(false), any());
        verify(books).saveAll(savedBooks.capture());
        List<OrderBooks> items = savedBooks.getValue();
        assertThat(items).hasSize(2);
        assertThat(items.get(0).getOrder().getUser()).isSameAs(buyer);
        assertThat(items.get(0).getOrder().getPaymentId()).isNull();
        assertThat(items.get(0).getOrder().getOrderStatus()).isEqualTo(Orders.Status.PENDING);
        assertThat(items.get(0).getOrder().getTotalAmount()).isEqualByComparingTo("48.19");
        assertThat(items.get(1).getOrder()).isSameAs(items.get(0).getOrder());
        assertThat(items.get(0).getId()).isEqualTo(new OrderBooksId(10L, 50L));
        assertThat(items.get(1).getId()).isEqualTo(new OrderBooksId(11L, 50L));
        assertThat(items).extracting(OrderBooks::getTransactionMode).containsExactly("buy", "borrow");
        assertThat(items.get(0).getBorrowRentPrice()).isNull();
        assertThat(items.get(1).getBorrowRentPrice()).isEqualByComparingTo("5.00");
        assertThat(items.get(0).getBookCopy().getStatus()).isEqualTo(BookCopy.Status.SOLD);
        assertThat(items.get(1).getBookCopy().getStatus()).isEqualTo(BookCopy.Status.RENTED);
        assertThat(items).allSatisfy(item -> {
            assertThat(item.getDueTime()).isNull();
            assertThat(item.getReturnTime()).isNull();
        });

        first.setBuyPrice(new BigDecimal("30.00"));
        second.setRentPrice(new BigDecimal("7.00"));
        second.setBuyPrice(new BigDecimal("35.00"));
        assertThat(items.get(0).getActualPrice()).isEqualByComparingTo("20.00");
        assertThat(items.get(1).getActualPrice()).isEqualByComparingTo("20.00");
        assertThat(items.get(1).getBorrowRentPrice()).isEqualByComparingTo("5.00");
        verify(copies).saveAll(List.of(first, second));
    }

    @Test
    void borrowingCannotPayOnlyTheWeeklyRentalPrice() {
        var item = new CheckoutRequest.CheckoutItem(100L, true, 1, "borrow", new BigDecimal("5.00"));

        assertThatThrownBy(() -> service.reserve(1L, new CheckoutRequest(List.of(item)), "request-123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Insufficient stock or changed price");

        verify(orders, never()).saveAndFlush(any());
        verify(books, never()).saveAll(any());
        assertThat(first.getStatus()).isEqualTo(BookCopy.Status.AVAILABLE);
        assertThat(second.getStatus()).isEqualTo(BookCopy.Status.AVAILABLE);
    }

    @Test
    void borrowingRequiresAnEligibleCopyEvenWhenTheFullPriceMatches() {
        first.setRentPrice(null);
        second.setRentPrice(null);
        var item = new CheckoutRequest.CheckoutItem(100L, true, 1, "borrow", new BigDecimal("20.00"));

        assertThatThrownBy(() -> service.reserve(1L, new CheckoutRequest(List.of(item)), "request-123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Insufficient stock");

        verify(orders, never()).saveAndFlush(any());
    }

    @Test
    void borrowingRequiresAFullBookPrice() {
        first.setBuyPrice(null);
        second.setBuyPrice(null);
        var item = new CheckoutRequest.CheckoutItem(100L, true, 1, "borrow", new BigDecimal("5.00"));

        assertThatThrownBy(() -> service.reserve(1L, new CheckoutRequest(List.of(item)), "request-123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Insufficient stock");

        verify(orders, never()).saveAndFlush(any());
    }

    @Test
    void sameCopyCannotBeSelectedTwiceAcrossCartLines() {
        var item = new CheckoutRequest.CheckoutItem(100L, true, 2, "buy", new BigDecimal("20.00"));

        assertThatThrownBy(() -> service.reserve(1L, new CheckoutRequest(List.of(item, item)), "request-123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Insufficient stock");

        verify(orders, never()).saveAndFlush(any());
        verify(books, never()).saveAll(any());
        assertThat(first.getStatus()).isEqualTo(BookCopy.Status.AVAILABLE);
        assertThat(second.getStatus()).isEqualTo(BookCopy.Status.AVAILABLE);
    }
}
