package elec5619_lab07_group02.bookStore.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * The work as published — one row per edition, not per second-hand copy.
 *
 * <p>Title, cover and blurb belong to everybody's copy of the book, so they
 * live here; condition, asking price and owner belong to one listing and live
 * on {@code book_copies}.
 *
 *
 * <p>The {@code publisher} column is mapped as JSON to match the database schema.
 */
@Entity
@Table(name = "book_edition")
public class BookEdition {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "edition_id")
	private Long id;

	@Column(length = 10)
	private String isbn10;

	@Column(length = 13)
	private String isbn13;

	@Column(nullable = false, length = 200)
	private String title;

	@Column(name = "publish_date")
	private Instant publishDate;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(columnDefinition = "jsonb")
	private String publisher;

	@Column(columnDefinition = "text")
	private String description;

	@Column(name = "cover_image", columnDefinition = "text")
	private String coverImage;

	@Column(name = "page_number")
	private Integer pageNumber;

	@Column(precision = 10, scale = 2)
	private BigDecimal price;

	/** Optional digital borrowing price; physical borrowing prices remain on copies. */
	@Column(name = "borrow_price", precision = 10, scale = 2)
	private BigDecimal borrowPrice;

	@Column(name = "book_type", length = 20)
	private String bookType;

	/** Cached from the reviews table so the browse grid can sort without aggregating. */
	@Column(precision = 2, scale = 1)
	private BigDecimal rating;

	@Column(name = "rating_number", nullable = false)
	private Integer ratingNumber = 0;

	/** Private S3 object key for an EPUB when book_type is EBOOK. */
	@Column(columnDefinition = "text")
	private String url;

	@Generated(event = EventType.INSERT)
	@Column(name = "created_at", insertable = false, updatable = false)
	private Instant createdAt;

	/**
	 * Eager because every screen that shows a book shows who wrote it, and a
	 * lazy collection here would mean a query per row of the catalogue.
	 */
	@ManyToMany(fetch = FetchType.EAGER)
	@JoinTable(
			name = "book_authors",
			joinColumns = @JoinColumn(name = "edition_id"),
			inverseJoinColumns = @JoinColumn(name = "author_id"))
	private Set<Author> authors = new LinkedHashSet<>();

	@OneToMany(mappedBy = "edition", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true)
	private java.util.List<BookCopy> copies = new java.util.ArrayList<>();

	protected BookEdition() {
		// required by JPA
	}

	public BookEdition(String title) {
		this.title = title;
	}

	public Long getId() {
		return id;
	}

	public String getIsbn10() {
		return isbn10;
	}

	public void setIsbn10(String isbn10) {
		this.isbn10 = isbn10;
	}

	public String getIsbn13() {
		return isbn13;
	}

	public void setIsbn13(String isbn13) {
		this.isbn13 = isbn13;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public Instant getPublishDate() {
		return publishDate;
	}

	public void setPublishDate(Instant publishDate) {
		this.publishDate = publishDate;
	}

	public String getPublisher() {
		return publisher;
	}

	public void setPublisher(String publisher) {
		this.publisher = publisher;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public String getCoverImage() {
		return coverImage;
	}

	public void setCoverImage(String coverImage) {
		this.coverImage = coverImage;
	}

	public Integer getPageNumber() {
		return pageNumber;
	}

	public void setPageNumber(Integer pageNumber) {
		this.pageNumber = pageNumber;
	}

	public BigDecimal getPrice() {
		return price;
	}

	public void setPrice(BigDecimal price) {
		this.price = price;
	}

	public BigDecimal getBorrowPrice() {
		return borrowPrice;
	}

	public void setBorrowPrice(BigDecimal borrowPrice) {
		this.borrowPrice = borrowPrice;
	}

	public String getBookType() {
		return bookType;
	}

	public void setBookType(String bookType) {
		this.bookType = bookType;
	}

	public BigDecimal getRating() {
		return rating;
	}

	public void setRating(BigDecimal rating) {
		this.rating = rating;
	}

	public Integer getRatingNumber() {
		return ratingNumber;
	}

	public void setRatingNumber(Integer ratingNumber) {
		this.ratingNumber = ratingNumber;
	}

	public String getUrl() {
		return url;
	}

	public void setUrl(String url) {
		this.url = url;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Set<Author> getAuthors() {
		return authors;
	}

	public void setAuthors(Set<Author> authors) {
		this.authors = authors;
	}

	public java.util.List<BookCopy> getCopies() {
		return copies;
	}

	public void setCopies(java.util.List<BookCopy> copies) {
		this.copies = copies;
	}
}
