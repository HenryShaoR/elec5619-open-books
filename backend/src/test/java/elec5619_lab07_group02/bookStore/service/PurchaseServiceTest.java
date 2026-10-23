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

    @Test
    void includesDigitalItemsInOrderResponse() {
        User buyer = new User("reader@example.com", "hash", "salt", "reader");
        BookEdition ebook = new BookEdition("Ender's Game");
        ebook.setIsbn13("9780812550702");
        ReflectionTestUtils.setField(ebook, "id", 205L);
        ebook.setBookType("EBOOK");
        ebook.setPrice(new BigDecimal("12.99"));

        Orders order = new Orders(buyer, new BigDecimal("14.03"), Orders.Status.PAID);
        ReflectionTestUtils.setField(order, "id", 75L);
        ReflectionTestUtils.setField(order, "createdTime", Instant.now());

        elec5619_lab07_group02.bookStore.model.OrderDigitalItem digitalItem =
                new elec5619_lab07_group02.bookStore.model.OrderDigitalItem(order, ebook, new BigDecimal("12.99"), "EBOOK");

        elec5619_lab07_group02.bookStore.repository.OrderDigitalItemRepository digitalRepo =
                org.mockito.Mockito.mock(elec5619_lab07_group02.bookStore.repository.OrderDigitalItemRepository.class);

        when(orders.findByUserIdOrderByCreatedTimeDesc(1L)).thenReturn(List.of(order));
        when(books.findByOrder_Id(75L)).thenReturn(List.of());
        when(digitalRepo.findByOrderId(75L)).thenReturn(List.of(digitalItem));

        var service = new PurchaseService(books, orders, digitalRepo);
        var history = service.getPurchaseOrders(1L);

        assertThat(history).hasSize(1);
        var orderResponse = history.getFirst();
        assertThat(orderResponse.books()).hasSize(1);
        var bookItem = orderResponse.books().getFirst();
        assertThat(bookItem.bookTitle()).isEqualTo("Ender's Game");
        assertThat(bookItem.isbn13()).isEqualTo("9780812550702");
        assertThat(bookItem.paymentAmount()).isEqualByComparingTo("12.99");
        assertThat(bookItem.transactionMode()).isEqualTo("buy");
        assertThat(bookItem.editionId()).isEqualTo(205L);
        assertThat(bookItem.bookCopyId()).isNull();
        assertThat(bookItem.bookType()).isEqualTo("EBOOK");
    }

    @Test
    void includesAudiobookItemsInOrderResponse() {
        User buyer = new User("listener@example.com", "hash", "salt", "listener");
        BookEdition audiobook = new BookEdition("The Hobbit (Audio)");
        audiobook.setIsbn13("9780007440832");
        ReflectionTestUtils.setField(audiobook, "id", 206L);
        audiobook.setBookType("AUDIOBOOK");
        audiobook.setPrice(new BigDecimal("24.99"));

        Orders order = new Orders(buyer, new BigDecimal("26.99"), Orders.Status.PAID);
        ReflectionTestUtils.setField(order, "id", 76L);
        ReflectionTestUtils.setField(order, "createdTime", Instant.now());

        elec5619_lab07_group02.bookStore.model.OrderDigitalItem digitalItem =
                new elec5619_lab07_group02.bookStore.model.OrderDigitalItem(order, audiobook, new BigDecimal("24.99"), "AUDIOBOOK");

        elec5619_lab07_group02.bookStore.repository.OrderDigitalItemRepository digitalRepo =
                org.mockito.Mockito.mock(elec5619_lab07_group02.bookStore.repository.OrderDigitalItemRepository.class);

        when(orders.findByUserIdOrderByCreatedTimeDesc(1L)).thenReturn(List.of(order));
        when(books.findByOrder_Id(76L)).thenReturn(List.of());
        when(digitalRepo.findByOrderId(76L)).thenReturn(List.of(digitalItem));

        var service = new PurchaseService(books, orders, digitalRepo);
        var history = service.getPurchaseOrders(1L);

        assertThat(history).hasSize(1);
        var orderResponse = history.getFirst();
        assertThat(orderResponse.books()).hasSize(1);
        var bookItem = orderResponse.books().getFirst();
        assertThat(bookItem.bookTitle()).isEqualTo("The Hobbit (Audio)");
        assertThat(bookItem.isbn13()).isEqualTo("9780007440832");
        assertThat(bookItem.paymentAmount()).isEqualByComparingTo("24.99");
        assertThat(bookItem.transactionMode()).isEqualTo("buy");
        assertThat(bookItem.editionId()).isEqualTo(206L);
        assertThat(bookItem.bookCopyId()).isNull();
        assertThat(bookItem.bookType()).isEqualTo("AUDIOBOOK");
    }
}
