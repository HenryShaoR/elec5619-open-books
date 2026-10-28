package elec5619_lab07_group02.bookStore.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

/**
 * Public book catalogue queries for storefront customers and visitors.
 */
@Service
public class BookService {

	private final BookEditionRepository editions;

	public BookService(BookEditionRepository editions) {
		this.editions = editions;
	}

	@Transactional(readOnly = true)
	public List<BookEdition> listAll(String search) {
		if (search != null && !search.trim().isEmpty()) {
			return editions.searchAvailable(search.trim(), Sort.by(Sort.Direction.DESC, "createdAt"));
		}
		return editions.findAvailable(Sort.by(Sort.Direction.DESC, "createdAt"));
	}

	@Transactional(readOnly = true)
	public Page<BookEdition> listPaginated(String search, String format, String sortKey, int page, int size) {
		return listPaginated(search, format, sortKey, false, null, page, size);
	}

	@Transactional(readOnly = true)
	public Page<BookEdition> listPaginated(String search, String format, String sortKey, Boolean orderedOnly, Long userId, int page, int size) {
		String cleanSearch = (search != null && !search.trim().isEmpty()) ? search.trim() : null;
		String cleanFormat = (format != null && !format.trim().isEmpty()) ? format.trim().toLowerCase() : "all";
		Sort sort = resolveBookSort(sortKey);
		Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size), sort);

		if (Boolean.TRUE.equals(orderedOnly)) {
			if (userId == null) {
				return org.springframework.data.domain.Page.empty(pageable);
			}
			return editions.findBookshelfPaginated(userId, cleanSearch, cleanFormat, pageable);
		}

		return editions.findAvailablePaginated(cleanSearch, cleanFormat, pageable);
	}

	private Sort resolveBookSort(String sortKey) {
		if ("price-low".equalsIgnoreCase(sortKey)) {
			return Sort.by(Sort.Order.asc("price").nullsLast(), Sort.Order.desc("id"));
		} else if ("price-high".equalsIgnoreCase(sortKey)) {
			return Sort.by(Sort.Order.desc("price").nullsLast(), Sort.Order.desc("id"));
		} else if ("title".equalsIgnoreCase(sortKey)) {
			return Sort.by(Sort.Order.asc("title"), Sort.Order.desc("id"));
		} else if ("newest".equalsIgnoreCase(sortKey)) {
			return Sort.by(Sort.Order.desc("createdAt").nullsLast(), Sort.Order.desc("id"));
		}
		return Sort.by(Sort.Order.desc("rating").nullsLast(), Sort.Order.desc("ratingNumber").nullsLast(), Sort.Order.desc("id"));
	}

	@Transactional(readOnly = true)
	public List<BookEdition> findRecommendations(Long excludeId, int limit) {
		if (excludeId == null || limit <= 0) {
			return List.of();
		}
		Pageable pageable = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt"));
		return editions.findAvailableExcluding(excludeId, pageable);
	}

	@Transactional(readOnly = true)
	public Optional<BookEdition> findById(Long id) {
		return editions.findById(id);
	}

	@Transactional(readOnly = true)
	public List<BookEdition> findAllById(List<Long> ids) {
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}
		return editions.findAllById(ids);
	}
}
