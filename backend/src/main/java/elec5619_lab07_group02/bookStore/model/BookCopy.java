package elec5619_lab07_group02.bookStore.model;

import java.math.BigDecimal;
import java.time.Instant;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * BookCopy: a concrete book object that refers to a physical paperback book.
 */
@Entity
@Table(name = "book_copies")
public class BookCopy {

	public enum Status {
		AVAILABLE,
		REMOVED,
		SOLD,
		RENTED
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "copy_id")
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "edition_id", nullable = false)
	private BookEdition edition;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "uploaded_by", nullable = false)
	private User uploadedBy;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private Status status = Status.AVAILABLE;

	@Column(name = "buy_price", precision = 10, scale = 2)
	private BigDecimal buyPrice;

	@Column(name = "rent_price", precision = 10, scale = 2)
	private BigDecimal rentPrice;

	@Column(name = "is_new", nullable = false)
	private boolean isNew = false;

	@Generated(event = EventType.INSERT)
	@Column(name = "created_at", insertable = false, updatable = false)
	private Instant createdAt;

	protected BookCopy() {
		// required by JPA
	}

	public BookCopy(BookEdition edition, User uploadedBy, boolean isNew, BigDecimal buyPrice, BigDecimal rentPrice) {
		this.edition = edition;
		this.uploadedBy = uploadedBy;
		this.isNew = isNew;
		this.buyPrice = buyPrice;
		this.rentPrice = rentPrice;
	}

	public Long getId() {
		return id;
	}

	public BookEdition getEdition() {
		return edition;
	}

	public void setEdition(BookEdition edition) {
		this.edition = edition;
	}

	public User getUploadedBy() {
		return uploadedBy;
	}

	public void setUploadedBy(User uploadedBy) {
		this.uploadedBy = uploadedBy;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public BigDecimal getBuyPrice() {
		return buyPrice;
	}

	public void setBuyPrice(BigDecimal buyPrice) {
		this.buyPrice = buyPrice;
	}

	public BigDecimal getRentPrice() {
		return rentPrice;
	}

	public void setRentPrice(BigDecimal rentPrice) {
		this.rentPrice = rentPrice;
	}

	public boolean isNew() {
		return isNew;
	}

	public void setNew(boolean isNew) {
		this.isNew = isNew;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
