package elec5619_lab07_group02.bookStore.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class OwnershipEntitiesTest {
    @Test
    void bookshelfIdentityUsesBothUserAndEdition() {
        UserBookshelfId id = new UserBookshelfId(7L, 11L);
        assertThat(id.getUserId()).isEqualTo(7L);
        assertThat(id.getEditionId()).isEqualTo(11L);
        assertThat(id).isEqualTo(id).isEqualTo(new UserBookshelfId(7L, 11L))
                .isNotEqualTo(new UserBookshelfId(8L, 11L)).isNotEqualTo(new UserBookshelfId(7L, 12L))
                .isNotEqualTo(null).isNotEqualTo("7:11");
        assertThat(id.hashCode()).isEqualTo(new UserBookshelfId(7L, 11L).hashCode());
        assertThat(new UserBookshelfId()).isEqualTo(new UserBookshelfId(null, null));
    }

    @Test
    void bookshelfPreservesOwnershipAndCreationTime() {
        User user = new User("reader@example.com", "hash", "salt", "reader");
        BookEdition edition = new BookEdition("Book");
        ReflectionTestUtils.setField(user, "id", 7L);
        ReflectionTestUtils.setField(edition, "id", 11L);
        UserBookshelf shelf = new UserBookshelf(user, edition);
        Instant added = shelf.getAddedAt();
        shelf.onCreate();
        assertThat(shelf.getId()).isEqualTo(new UserBookshelfId(7L, 11L));
        assertThat(shelf.getUser()).isSameAs(user);
        assertThat(shelf.getEdition()).isSameAs(edition);
        assertThat(shelf.getAddedAt()).isEqualTo(added);

        UserBookshelf hydrated = new UserBookshelf();
        hydrated.onCreate();
        assertThat(hydrated.getAddedAt()).isNotNull();
    }

    @Test
    void orderLineIdentityDistinguishesRepeatPurchasesOfTheSameCopy() {
        OrderBooksId id = new OrderBooksId(11L, 41L);
        assertThat(id.getBookId()).isEqualTo(11L);
        assertThat(id.getOrderId()).isEqualTo(41L);
        assertThat(id).isEqualTo(id).isEqualTo(new OrderBooksId(11L, 41L))
                .isNotEqualTo(new OrderBooksId(12L, 41L)).isNotEqualTo(new OrderBooksId(11L, 42L))
                .isNotEqualTo(null).isNotEqualTo("11:41");
        assertThat(id.hashCode()).isEqualTo(new OrderBooksId(11L, 41L).hashCode());
        assertThat(new OrderBooksId()).isEqualTo(new OrderBooksId(null, null));
    }

    @Test
    void borrowedBookCanBeHydratedAndUpdatedWithReturnTrackingReferences() {
        UserBorrowedBook borrowed = new UserBorrowedBook();
        Instant time = Instant.parse("2026-01-01T00:00:00Z");
        borrowed.setUserId(7L);
        borrowed.setOrderId(41L);
        borrowed.setBookCopyId(11L);
        borrowed.setBorrowedAt(time);
        assertThat(borrowed.getUserId()).isEqualTo(7L);
        assertThat(borrowed.getOrderId()).isEqualTo(41L);
        assertThat(borrowed.getBookCopyId()).isEqualTo(11L);
        assertThat(borrowed.getBorrowedAt()).isEqualTo(time);
        assertThat(new UserBorrowedBook(7L, 41L, 11L, null).getBorrowedAt()).isNotNull();
    }

    @Test
    void digitalItemDefaultsFormatAndPreservesItsPurchaseSnapshot() {
        User buyer = new User("reader@example.com", "hash", "salt", "reader");
        Orders order = new Orders(buyer, BigDecimal.TEN, Orders.Status.PAID);
        BookEdition edition = new BookEdition("Ebook");
        OrderDigitalItem item = new OrderDigitalItem(order, edition, BigDecimal.TEN, null);
        ReflectionTestUtils.setField(item, "id", 15L);
        Instant created = item.getCreatedAt();
        item.onCreate();
        assertThat(item.getId()).isEqualTo(15L);
        assertThat(item.getOrder()).isSameAs(order);
        assertThat(item.getEdition()).isSameAs(edition);
        assertThat(item.getActualPrice()).isEqualTo(BigDecimal.TEN);
        assertThat(item.getFormat()).isEqualTo("EBOOK");
        assertThat(item.getCreatedAt()).isEqualTo(created);
        OrderDigitalItem hydrated = new OrderDigitalItem();
        hydrated.onCreate();
        assertThat(hydrated.getCreatedAt()).isNotNull();
    }

    @Test
    void digitalLicenseTracksEntitlementAndRevocation() {
        User user = new User("reader@example.com", "hash", "salt", "reader");
        BookEdition edition = new BookEdition("Ebook");
        UserDigitalLicense license = new UserDigitalLicense(user, edition, 41L, null);
        ReflectionTestUtils.setField(license, "id", 15L);
        Instant granted = license.getGrantedAt();
        license.setStatus(UserDigitalLicense.STATUS_REVOKED);
        license.onCreate();
        assertThat(license.getId()).isEqualTo(15L);
        assertThat(license.getUser()).isSameAs(user);
        assertThat(license.getEdition()).isSameAs(edition);
        assertThat(license.getOrderId()).isEqualTo(41L);
        assertThat(license.getFormat()).isEqualTo("EBOOK");
        assertThat(license.getStatus()).isEqualTo("REVOKED");
        assertThat(license.getGrantedAt()).isEqualTo(granted);
        UserDigitalLicense hydrated = new UserDigitalLicense();
        hydrated.setStatus(null);
        hydrated.onCreate();
        assertThat(hydrated.getStatus()).isEqualTo("ACTIVE");
        assertThat(hydrated.getGrantedAt()).isNotNull();
    }

    @Test
    void orderLineTracksDueAndReturnDatesAndRejectsUnsupportedModes() {
        OrderBooks item = new OrderBooks();
        Instant due = Instant.parse("2026-02-01T00:00:00Z");
        Instant returned = due.minusSeconds(3600);
        item.setDueTime(due);
        item.setReturnTime(returned);
        assertThat(item.getDueTime()).isEqualTo(due);
        assertThat(item.getReturnTime()).isEqualTo(returned);
        assertThatIllegalArgumentException().isThrownBy(() -> item.setTransactionMode("gift"));
    }
}
