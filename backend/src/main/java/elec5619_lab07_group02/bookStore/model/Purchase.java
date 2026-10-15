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

@Entity
@Table(name = "purchases")
public class Purchase {

	public enum Status {
		PENDING, PAID, COMPLETED, CANCELLED
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "purchase_id")
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "buyer_id", nullable = false)
	private User buyer;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "order_id")
	private PurchaseOrder order;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "copy_id", nullable = false)
	private BookCopy bookCopy;

	@Generated(event = EventType.INSERT)
	@Column(name = "purchase_date", insertable = false, updatable = false)
	private Instant purchaseDate;

	@Column(name = "payment_amount", nullable = false, precision = 10, scale = 2)
	private BigDecimal paymentAmount;

	@Enumerated(EnumType.STRING)
	@Column(name = "order_status", nullable = false, length = 20)
	private Status orderStatus;
	@Column(name = "transaction_mode", nullable = false, length = 10)
	private String transactionMode = "buy";

	protected Purchase() {
		// required by JPA
	}

	public Purchase(User buyer, BookCopy bookCopy, BigDecimal paymentAmount, Status orderStatus) {
		this.buyer = buyer;
		this.bookCopy = bookCopy;
		this.paymentAmount = paymentAmount;
		this.orderStatus = orderStatus;
	}

	public Long getId() {
		return id;
	}

	public User getBuyer() {
		return buyer;
	}

	public BookCopy getBookCopy() {
		return bookCopy;
	}

	public Instant getPurchaseDate() {
		return purchaseDate;
	}

	public BigDecimal getPaymentAmount() {
		return paymentAmount;
	}

	public Status getOrderStatus() {
		return orderStatus;
	}

	public void setOrderStatus(Status orderStatus) {
		this.orderStatus = orderStatus;
	}

	public PurchaseOrder getOrder() {
    return order;
	}

	public void setOrder(PurchaseOrder order) {
    this.order = order;
	}

	public String getTransactionMode() {
    	return transactionMode;
	}

	public void setTransactionMode(String transactionMode) {
    	if (!"buy".equals(transactionMode)
            	&& !"borrow".equals(transactionMode)) {
        	throw new IllegalArgumentException("Invalid transaction mode");
    	}

    	this.transactionMode = transactionMode;
	}
}