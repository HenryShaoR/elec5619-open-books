package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.model.BookCopy;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.OrderBooks;
import elec5619_lab07_group02.bookStore.model.Orders;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.OrderBooksRepository;
import elec5619_lab07_group02.bookStore.repository.OrdersRepository;

@ExtendWith(MockitoExtension.class)
class PurchaseServiceTest {

    @Mock private OrderBooksRepository books;
    @Mock private OrdersRepository orders;

    @Test
    void historyUsesOrderMetadataAndPaidPriceWhileKeepingExistingResponseFields() {
        User buyer = new User("reader@example.com", "hash", "salt", "reader");
        BookEdition edition = new BookEdition("Dune");
        edition.setIsbn13("9780441172719");
        BookCopy copy = new BookCopy(edition, buyer, false, new BigDecimal("30.00"), new BigDecimal("8.00"));
        Instant created = Instant.parse("2026-10-16T12:00:00Z");
        Orders order = new Orders(buyer, new BigDecimal("10.39"), Orders.Status.PAID);
        ReflectionTestUtils.setField(order, "id", 50L);
        ReflectionTestUtils.setField(order, "createdTime", created);
        OrderBooks item = new OrderBooks(order, copy, new BigDecimal("5.00"));
        item.setTransactionMode("borrow");
        when(orders.findByUserIdOrderByCreatedTimeDesc(1L)).thenReturn(List.of(order));
        when(books.findByOrder_Id(50L)).thenReturn(List.of(item));

        var service = new PurchaseService(books, orders);
        var history = service.getPurchaseOrders(1L);

        assertThat(history).hasSize(1);
        var result = history.getFirst();
        assertThat(result.orderId()).isEqualTo(50L);
        assertThat(result.orderDate()).isEqualTo(created);
        assertThat(result.totalAmount()).isEqualByComparingTo("10.39");
        assertThat(result.orderStatus()).isEqualTo("PAID");
        assertThat(result.books()).hasSize(1);
        var book = result.books().getFirst();
        assertThat(book.bookTitle()).isEqualTo("Dune");
        assertThat(book.isbn13()).isEqualTo("9780441172719");
        assertThat(book.purchaseDate()).isEqualTo(created);
        assertThat(book.paymentAmount()).isEqualByComparingTo("5.00");
        assertThat(book.orderStatus()).isEqualTo("PAID");
        assertThat(book.transactionMode()).isEqualTo("borrow");
        assertThat(book.rentPrice()).isEqualByComparingTo("8.00");

        when(orders.findById(50L)).thenReturn(Optional.of(order));
        assertThat(service.findOrderById(50L)).contains(result);

        item.setTransactionMode("buy");
        assertThat(service.findOrderById(50L).orElseThrow().books().getFirst().rentPrice()).isNull();

        item.setTransactionMode("borrow");
        copy.setRentPrice(null);
        assertThat(service.findOrderById(50L).orElseThrow().books().getFirst().rentPrice()).isNull();
    }

    @Test
    void missingOrderDoesNotReadBookLines() {
        when(orders.findById(999L)).thenReturn(Optional.empty());

        assertThat(new PurchaseService(books, orders).findOrderById(999L)).isEmpty();

        verifyNoInteractions(books);
    }
}
