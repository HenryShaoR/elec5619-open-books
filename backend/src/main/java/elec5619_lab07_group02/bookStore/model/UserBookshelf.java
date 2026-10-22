package elec5619_lab07_group02.bookStore.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Tracks books a user has purchased or borrowed in the past, forming their personal bookshelf.
 */
@Entity
@Table(name = "user_bookshelf")
public class UserBookshelf {

    @EmbeddedId
    private UserBookshelfId id;

    @MapsId("userId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @MapsId("editionId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "edition_id", nullable = false)
    private BookEdition edition;

    @Column(name = "added_at", nullable = false)
    private Instant addedAt;

    protected UserBookshelf() {
        // required by JPA
    }

    public UserBookshelf(User user, BookEdition edition) {
        this.user = user;
        this.edition = edition;
        this.id = new UserBookshelfId(user.getId(), edition.getId());
        this.addedAt = Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        if (this.addedAt == null) {
            this.addedAt = Instant.now();
        }
    }

    public UserBookshelfId getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public BookEdition getEdition() {
        return edition;
    }

    public Instant getAddedAt() {
        return addedAt;
    }
}
