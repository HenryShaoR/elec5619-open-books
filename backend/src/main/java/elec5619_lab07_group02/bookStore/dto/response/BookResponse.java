package elec5619_lab07_group02.bookStore.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import elec5619_lab07_group02.bookStore.model.Author;
import elec5619_lab07_group02.bookStore.model.BookCopy;
import elec5619_lab07_group02.bookStore.model.BookEdition;

/** A catalogue entry as returned to the client. */
public record BookResponse(
		Long id,
		String title,
		List<String> authors,
		String isbn13,
		BigDecimal price,
		String bookType,
		Integer pageNumber,
		String description,
		String coverImage,
		BigDecimal rating,
		Integer ratingNumber,
		Instant createdAt,
		String publisher,
		Instant publishDate,
		List<CopyGroupResponse> availableCopies,
		List<BookResponse> recommendations,
		Boolean hasOrdered,
		List<String> tags) {

	public BookResponse(
			Long id,
			String title,
			List<String> authors,
			String isbn13,
			BigDecimal price,
			String bookType,
			Integer pageNumber,
			String description,
			String coverImage,
			BigDecimal rating,
			Integer ratingNumber,
			Instant createdAt,
			String publisher,
			Instant publishDate,
			List<CopyGroupResponse> availableCopies,
			List<BookResponse> recommendations) {
		this(id, title, authors, isbn13, price, bookType, pageNumber, description, coverImage, rating, ratingNumber, createdAt, publisher, publishDate, availableCopies, recommendations, null, List.of());
	}

	public BookResponse(
			Long id,
			String title,
			List<String> authors,
			String isbn13,
			BigDecimal price,
			String bookType,
			Integer pageNumber,
			String description,
			String coverImage,
			BigDecimal rating,
			Integer ratingNumber,
			Instant createdAt,
			String publisher,
			Instant publishDate,
			List<CopyGroupResponse> availableCopies,
			List<BookResponse> recommendations,
			Boolean hasOrdered) {
		this(id, title, authors, isbn13, price, bookType, pageNumber, description, coverImage, rating, ratingNumber, createdAt, publisher, publishDate, availableCopies, recommendations, hasOrdered, List.of());
	}

	public BookResponse withRecommendations(List<BookResponse> newRecommendations) {
		return new BookResponse(id, title, authors, isbn13, price, bookType, pageNumber, description, coverImage, rating, ratingNumber, createdAt, publisher, publishDate, availableCopies, newRecommendations, hasOrdered, tags);
	}

	public BookResponse withHasOrdered(Boolean newHasOrdered) {
		return new BookResponse(id, title, authors, isbn13, price, bookType, pageNumber, description, coverImage, rating, ratingNumber, createdAt, publisher, publishDate, availableCopies, recommendations, newHasOrdered, tags);
	}

	public BookResponse withTags(List<String> newTags) {
		return new BookResponse(id, title, authors, isbn13, price, bookType, pageNumber, description, coverImage, rating, ratingNumber, createdAt, publisher, publishDate, availableCopies, recommendations, hasOrdered, newTags);
	}

	public static BookResponse from(BookEdition edition) {
		String cover = edition.getCoverImage();
		if (cover != null && cover.startsWith("/api/books/covers/") && !cover.contains("?")) {
			long version = edition.getCreatedAt() != null ? edition.getCreatedAt().toEpochMilli() : 1L;
			cover = cover + "?v=" + version;
		}
		
		List<CopyGroupResponse> availableCopies = new ArrayList<>();
		if (edition.getCopies() != null) {
			// Group by isNew, buyPrice, rentPrice, and whether it's uploaded by ADMIN
			Map<String, Long> groupedCopies = edition.getCopies().stream()
					.filter(c -> c.getStatus() == BookCopy.Status.AVAILABLE)
					.collect(Collectors.groupingBy(
							c -> c.isNew() + "|" + c.getBuyPrice() + "|" + c.getRentPrice() + "|" + 
								 (c.getUploadedBy() != null && c.getUploadedBy().getRole() == elec5619_lab07_group02.bookStore.model.User.Role.ADMIN),
							Collectors.counting()
					));

			for (Map.Entry<String, Long> entry : groupedCopies.entrySet()) {
				String[] parts = entry.getKey().split("\\|");
				boolean isNew = Boolean.parseBoolean(parts[0]);
				BigDecimal buyPrice = "null".equals(parts[1]) ? null : new BigDecimal(parts[1]);
				BigDecimal rentPrice = "null".equals(parts[2]) ? null : new BigDecimal(parts[2]);
				boolean isPlatform = Boolean.parseBoolean(parts[3]);
				availableCopies.add(new CopyGroupResponse(isNew, buyPrice, rentPrice, isPlatform, entry.getValue()));
			}
		}

		List<String> tags = (edition.getTags() != null)
				? edition.getTags().stream().map(elec5619_lab07_group02.bookStore.model.BookTag::name).toList()
				: List.of();

		return new BookResponse(
				edition.getId(),
				edition.getTitle(),
				edition.getAuthors().stream().map(Author::getName).toList(),
				edition.getIsbn13(),
				edition.getPrice(),
				edition.getBookType(),
				edition.getPageNumber(),
				edition.getDescription(),
				cover,
				edition.getRating(),
				edition.getRatingNumber(),
				edition.getCreatedAt(),
				edition.getPublisher(),
				edition.getPublishDate(),
				availableCopies,
				null,
				null,
				tags);
	}
}
