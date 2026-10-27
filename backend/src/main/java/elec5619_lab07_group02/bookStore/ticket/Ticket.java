package elec5619_lab07_group02.bookStore.ticket;

import java.time.Instant;
import jakarta.persistence.*;
import elec5619_lab07_group02.bookStore.model.User;

/** Shared lifecycle for every request sent to an administrator. */
@Entity
@Table(name = "tickets")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Ticket {
    public enum Type { RETURN, REFUND, SELL, GENERAL }
    public enum State { DRAFT, OPEN, CLOSED }
    public enum Resolution { APPROVED, REJECTED, CANCELLED, RESOLVED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false)
    User requester;
    @Enumerated(EnumType.STRING) @Column(nullable = false, updatable = false, length = 20)
    Type type;
    @Column(nullable = false, length = 200)
    String subject = "";
    @Column(nullable = false, columnDefinition = "text")
    String description = "";
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    State state = State.DRAFT;
    @Enumerated(EnumType.STRING) @Column(length = 20)
    Resolution resolution;
    @Column(name = "admin_note", columnDefinition = "text")
    String adminNote;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "resolved_by")
    User resolvedBy;
    // Physical item references are immutable. The composite FK also checks order membership.
    @Column(name = "order_id", updatable = false) Long orderId;
    @Column(name = "book_copy_id", updatable = false) Long bookCopyId;
    @Column(name = "created_at", nullable = false, updatable = false) Instant createdAt;
    @Column(name = "updated_at", nullable = false) Instant updatedAt;
    @Column(name = "submitted_at") Instant submittedAt;
    @Column(name = "closed_at") Instant closedAt;
    @Version @Column(nullable = false) long version;

    protected Ticket() {}
    protected Ticket(Type type) { this.type = type; }
    public Long getId() { return id; }
    public Type getType() { return type; }
    public State getState() { return state; }
    public long getVersion() { return version; }
}
