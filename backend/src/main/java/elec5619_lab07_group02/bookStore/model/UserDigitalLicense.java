package elec5619_lab07_group02.bookStore.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Entitlement record for digital book editions (eBooks, audiobooks, etc.) owned by a user.
 */
@Entity
@Table(name = "user_digital_licenses")
public class UserDigitalLicense {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_REVOKED = "REVOKED";

    public static final String FORMAT_EBOOK = "EBOOK";
    public static final String FORMAT_AUDIOBOOK = "AUDIOBOOK";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "edition_id", nullable = false)
    private BookEdition edition;

    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "format", nullable = false, length = 20)
    private String format = FORMAT_EBOOK;

    @Column(name = "status", nullable = false, length = 20)
    private String status = STATUS_ACTIVE;

    @Column(name = "granted_at", nullable = false)
    private Instant grantedAt;

    @Column(name = "last_location", columnDefinition = "text")
    private String lastLocation;

    @Column(name = "last_read_at")
    private Instant lastReadAt;

    protected UserDigitalLicense() {
        // required by JPA
    }

    public UserDigitalLicense(User user, BookEdition edition, Long orderId, String format) {
        this.user = user;
        this.edition = edition;
        this.orderId = orderId;
        this.format = format != null ? format : FORMAT_EBOOK;
        this.status = STATUS_ACTIVE;
        this.grantedAt = Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        if (this.grantedAt == null) {
            this.grantedAt = Instant.now();
        }
        if (this.status == null) {
            this.status = STATUS_ACTIVE;
        }
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public BookEdition getEdition() {
        return edition;
    }

    public Long getOrderId() {
        return orderId;
    }

    public String getFormat() {
        return format;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getGrantedAt() {
        return grantedAt;
    }

    public String getLastLocation() {
        return lastLocation;
    }

    public void setLastLocation(String lastLocation) {
        this.lastLocation = lastLocation;
    }

    public Instant getLastReadAt() {
        return lastReadAt;
    }

    public void setLastReadAt(Instant lastReadAt) {
        this.lastReadAt = lastReadAt;
    }
}
