package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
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
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.OrderDigitalItem;
import elec5619_lab07_group02.bookStore.model.UserDigitalLicense;
import elec5619_lab07_group02.bookStore.repository.BookCopyRepository;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.repository.OrderBooksRepository;
import elec5619_lab07_group02.bookStore.repository.OrderDigitalItemRepository;
import elec5619_lab07_group02.bookStore.repository.OrdersRepository;
import elec5619_lab07_group02.bookStore.repository.UserDigitalLicenseRepository;
import elec5619_lab07_group02.bookStore.model.UserBorrowedBook;
import elec5619_lab07_group02.bookStore.repository.UserBorrowedBookRepository;
import elec5619_lab07_group02.bookStore.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceTest {

    @Mock private BookCopyRepository copies;
    @Mock private OrdersRepository orders;
    @Mock private OrderBooksRepository books;
    @Mock private UserRepository users;
    @Mock private elec5619_lab07_group02.bookStore.repository.PaymentRepository paymentRepository;
    @Mock private BookEditionRepository editions;
    @Mock private OrderDigitalItemRepository orderDigitalItems;
    @Mock private UserDigitalLicenseRepository userDigitalLicenses;
    @Mock private UserBorrowedBookRepository userBorrowedBooks;
    @Captor private ArgumentCaptor<List<OrderBooks>> savedBooks;
    @Captor private ArgumentCaptor<List<OrderDigitalItem>> savedDigitalItems;
    @Captor private ArgumentCaptor<UserBorrowedBook> savedBorrow;

    private CheckoutService service;
    private User buyer;
    private BookEdition edition;
    private BookCopy first;
    private BookCopy second;

    @BeforeEach
    void setUp() {
        service = new CheckoutService(copies, orders, books, users, paymentRepository, editions, orderDigitalItems, userDigitalLicenses, userBorrowedBooks, "http://localhost:5173", false);
        buyer = new User("reader@example.com", "hash", "salt", "reader");
        edition = new BookEdition("Dune");
        ReflectionTestUtils.setField(edition, "id", 100L);
        edition.setBookType("PAPERBACK");
        first = new BookCopy(edition, buyer, true, new BigDecimal("20.00"), new BigDecimal("5.00"));
        second = new BookCopy(edition, buyer, true, new BigDecimal("20.00"), new BigDecimal("5.00"));
        ReflectionTestUtils.setField(first, "id", 10L);
        ReflectionTestUtils.setField(second, "id", 11L);
        lenient().when(users.findByIdForUpdate(1L)).thenReturn(Optional.of(buyer));
        lenient().when(copies.findAvailableForUpdate(List.of(100L))).thenReturn(List.of(first, second));
        lenient().when(editions.findAllById(any())).thenReturn(List.of(edition));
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
                any(), org.mockito.ArgumentMatchers.eq(4000L),
                org.mockito.ArgumentMatchers.eq(320L), org.mockito.ArgumentMatchers.eq(false), any());
        verify(books).saveAll(savedBooks.capture());
        List<OrderBooks> items = savedBooks.getValue();
        assertThat(items).hasSize(2);
        assertThat(items.get(0).getOrder().getUser()).isSameAs(buyer);
        assertThat(items.get(0).getOrder().getPaymentId()).isNull();
        assertThat(items.get(0).getOrder().getOrderStatus()).isEqualTo(Orders.Status.PENDING);
        assertThat(items.get(0).getOrder().getTotalAmount()).isEqualByComparingTo("43.20");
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

    @Test
    void digitalEbookCheckoutCalculatesZeroShippingAndSavesDigitalLine() {
        BookEdition ebookEdition = new BookEdition("Digital Fortress");
        ReflectionTestUtils.setField(ebookEdition, "id", 200L);
        ebookEdition.setBookType("EBOOK");
        ebookEdition.setPrice(new BigDecimal("15.00"));

        when(editions.findAllById(List.of(200L))).thenReturn(List.of(ebookEdition));
        when(orders.saveAndFlush(any(Orders.class))).thenAnswer(invocation -> {
            Orders order = invocation.getArgument(0);
            ReflectionTestUtils.setField(order, "id", 60L);
            return order;
        });

        service.reserve(1L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(200L, false, 1, "buy", new BigDecimal("15.00"))
        )), "ebook-key-1");

        // Subtotal: 15.00 (1500 cents), Tax: 1.20 (120 cents), Total: 16.20 (1620 cents)
        verify(paymentRepository).create(org.mockito.ArgumentMatchers.eq(60L), org.mockito.ArgumentMatchers.eq("ebook-key-1"),
                any(), org.mockito.ArgumentMatchers.eq(1500L),
                org.mockito.ArgumentMatchers.eq(120L), org.mockito.ArgumentMatchers.eq(false), any());

        verify(orderDigitalItems).saveAll(savedDigitalItems.capture());
        List<OrderDigitalItem> digitalSaved = savedDigitalItems.getValue();
        assertThat(digitalSaved).hasSize(1);
        assertThat(digitalSaved.get(0).getEdition().getId()).isEqualTo(200L);
        assertThat(digitalSaved.get(0).getActualPrice()).isEqualByComparingTo("15.00");
        verify(books, never()).saveAll(any());
        verify(copies, never()).saveAll(any());
    }

    @Test
    void digitalEbookDuplicatePurchaseIsBlockedWhenUserAlreadyOwnsLicense() {
        BookEdition ebookEdition = new BookEdition("Digital Fortress");
        ReflectionTestUtils.setField(ebookEdition, "id", 200L);
        ebookEdition.setBookType("EBOOK");
        ebookEdition.setPrice(new BigDecimal("15.00"));

        when(editions.findAllById(List.of(200L))).thenReturn(List.of(ebookEdition));
        when(userDigitalLicenses.existsByUserIdAndEditionIdAndStatus(1L, 200L, UserDigitalLicense.STATUS_ACTIVE)).thenReturn(true);

        assertThatThrownBy(() -> service.reserve(1L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(200L, false, 1, "buy", new BigDecimal("15.00"))
        )), "ebook-key-dup"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("You already own the eBook");

        verify(orders, never()).saveAndFlush(any());
    }

    @Test
    void digitalEbookCannotBeBorrowed() {
        BookEdition ebookEdition = new BookEdition("Digital Fortress");
        ReflectionTestUtils.setField(ebookEdition, "id", 200L);
        ebookEdition.setBookType("EBOOK");
        ebookEdition.setPrice(new BigDecimal("15.00"));

        when(editions.findAllById(List.of(200L))).thenReturn(List.of(ebookEdition));

        assertThatThrownBy(() -> service.reserve(1L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(200L, false, 1, "borrow", new BigDecimal("15.00"))
        )), "ebook-key-borrow"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("eBooks cannot be borrowed");

        verify(orders, never()).saveAndFlush(any());
    }

    @Test
    void digitalEbookCannotHaveQuantityGreaterThanOne() {
        BookEdition ebookEdition = new BookEdition("Digital Fortress");
        ReflectionTestUtils.setField(ebookEdition, "id", 200L);
        ebookEdition.setBookType("EBOOK");
        ebookEdition.setPrice(new BigDecimal("15.00"));

        when(editions.findAllById(List.of(200L))).thenReturn(List.of(ebookEdition));

        assertThatThrownBy(() -> service.reserve(1L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(200L, false, 2, "buy", new BigDecimal("15.00"))
        )), "ebook-key-qty"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("quantity of 1");

        verify(orders, never()).saveAndFlush(any());
    }

    @Test
    void digitalAudiobookCheckoutCalculatesZeroShippingAndSavesDigitalLine() {
        BookEdition audiobookEdition = new BookEdition("The Hobbit (Audiobook)");
        ReflectionTestUtils.setField(audiobookEdition, "id", 201L);
        audiobookEdition.setBookType("AUDIOBOOK");
        audiobookEdition.setPrice(new BigDecimal("20.00"));

        when(editions.findAllById(List.of(201L))).thenReturn(List.of(audiobookEdition));
        when(orders.saveAndFlush(any(Orders.class))).thenAnswer(invocation -> {
            Orders order = invocation.getArgument(0);
            ReflectionTestUtils.setField(order, "id", 61L);
            return order;
        });

        service.reserve(1L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(201L, false, 1, "buy", new BigDecimal("20.00"))
        )), "audiobook-key-1");

        // Subtotal: 20.00 (2000 cents), Tax: 1.60 (160 cents), Total: 21.60 (2160 cents)
        verify(paymentRepository).create(org.mockito.ArgumentMatchers.eq(61L), org.mockito.ArgumentMatchers.eq("audiobook-key-1"),
                any(), org.mockito.ArgumentMatchers.eq(2000L),
                org.mockito.ArgumentMatchers.eq(160L), org.mockito.ArgumentMatchers.eq(false), any());

        verify(orderDigitalItems).saveAll(savedDigitalItems.capture());
        List<OrderDigitalItem> digitalSaved = savedDigitalItems.getValue();
        assertThat(digitalSaved).hasSize(1);
        assertThat(digitalSaved.get(0).getEdition().getId()).isEqualTo(201L);
        assertThat(digitalSaved.get(0).getActualPrice()).isEqualByComparingTo("20.00");
        assertThat(digitalSaved.get(0).getFormat()).isEqualTo("AUDIOBOOK");
        verify(books, never()).saveAll(any());
        verify(copies, never()).saveAll(any());
    }

    @Test
    void digitalAudiobookDuplicatePurchaseIsBlockedWhenUserAlreadyOwnsLicense() {
        BookEdition audiobookEdition = new BookEdition("The Hobbit (Audiobook)");
        ReflectionTestUtils.setField(audiobookEdition, "id", 201L);
        audiobookEdition.setBookType("AUDIOBOOK");
        audiobookEdition.setPrice(new BigDecimal("20.00"));

        when(editions.findAllById(List.of(201L))).thenReturn(List.of(audiobookEdition));
        when(userDigitalLicenses.existsByUserIdAndEditionIdAndStatus(1L, 201L, UserDigitalLicense.STATUS_ACTIVE)).thenReturn(true);

        assertThatThrownBy(() -> service.reserve(1L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(201L, false, 1, "buy", new BigDecimal("20.00"))
        )), "audiobook-key-dup"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("You already own the Audiobook");

        verify(orders, never()).saveAndFlush(any());
    }

    @Test
    void digitalAudiobookCannotBeBorrowed() {
        BookEdition audiobookEdition = new BookEdition("The Hobbit (Audiobook)");
        ReflectionTestUtils.setField(audiobookEdition, "id", 201L);
        audiobookEdition.setBookType("AUDIOBOOK");
        audiobookEdition.setPrice(new BigDecimal("20.00"));

        when(editions.findAllById(List.of(201L))).thenReturn(List.of(audiobookEdition));

        assertThatThrownBy(() -> service.reserve(1L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(201L, false, 1, "borrow", new BigDecimal("20.00"))
        )), "audiobook-key-borrow"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Audiobooks cannot be borrowed");

        verify(orders, never()).saveAndFlush(any());
    }

    @Test
    void digitalAudiobookCannotHaveQuantityGreaterThanOne() {
        BookEdition audiobookEdition = new BookEdition("The Hobbit (Audiobook)");
        ReflectionTestUtils.setField(audiobookEdition, "id", 201L);
        audiobookEdition.setBookType("AUDIOBOOK");
        audiobookEdition.setPrice(new BigDecimal("20.00"));

        when(editions.findAllById(List.of(201L))).thenReturn(List.of(audiobookEdition));

        assertThatThrownBy(() -> service.reserve(1L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(201L, false, 2, "buy", new BigDecimal("20.00"))
        )), "audiobook-key-qty"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("quantity of 1");

        verify(orders, never()).saveAndFlush(any());
    }

    @Test
    void adminCannotPurchaseOrBorrowBooks() {
        ReflectionTestUtils.setField(buyer, "role", User.Role.ADMIN);

        assertThatThrownBy(() -> service.reserve(1L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(100L, true, 1, "buy", new BigDecimal("20.00"))
        )), "admin-checkout-key"))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("Administrators cannot purchase or borrow books");

        verify(orders, never()).saveAndFlush(any());
    }

    @Test
    void cannotBorrowMoreThanOneBookInSameCheckout() {
        assertThatThrownBy(() -> service.reserve(1L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(100L, true, 2, "borrow", new BigDecimal("20.00"))
        )), "multi-borrow-key"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("You can only borrow one book at a time");

        verify(orders, never()).saveAndFlush(any());
    }

    @Test
    void cannotBorrowWhenUserAlreadyHasUnreturnedBorrowedBook() {
        when(userBorrowedBooks.existsByUserId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.reserve(1L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(100L, true, 1, "borrow", new BigDecimal("20.00"))
        )), "existing-borrow-key"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("You already have an unreturned borrowed book");

        verify(orders, never()).saveAndFlush(any());
    }

    @Test
    void successfulBorrowSavesUserBorrowedBook() {
        when(orders.saveAndFlush(any(Orders.class))).thenAnswer(invocation -> {
            Orders order = invocation.getArgument(0);
            ReflectionTestUtils.setField(order, "id", 70L);
            return order;
        });

        service.reserve(1L, new CheckoutRequest(List.of(
                new CheckoutRequest.CheckoutItem(100L, true, 1, "borrow", new BigDecimal("20.00"))
        )), "single-borrow-key");

        verify(userBorrowedBooks).save(savedBorrow.capture());
        UserBorrowedBook record = savedBorrow.getValue();
        assertThat(record.getUserId()).isEqualTo(1L);
        assertThat(record.getOrderId()).isEqualTo(70L);
        assertThat(record.getBookCopyId()).isEqualTo(10L);
    }
}
