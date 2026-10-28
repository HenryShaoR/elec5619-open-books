package elec5619_lab07_group02.bookStore.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.response.BookResponse;
import elec5619_lab07_group02.bookStore.dto.response.CopyGroupResponse;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.repository.BookCopyRepository;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.repository.CopyGroupCount;

/**
 * Public book catalogue queries for storefront customers and visitors.
 */
@Service
public class BookService {

	private final BookEditionRepository editions;
	private final BookCopyRepository copies;

	public BookService(BookEditionRepository editions, BookCopyRepository copies) {
		this.editions = editions;
		this.copies = copies;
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

	@Transactional(readOnly = true)
	public Page<BookResponse> listPaginatedResponses(String search, String format, String sortKey, int page, int size) {
		return listPaginatedResponses(search, format, sortKey, false, null, page, size);
	}

	@Transactional(readOnly = true)
	public Page<BookResponse> listPaginatedResponses(String search, String format, String sortKey, Boolean orderedOnly, Long userId, int page, int size) {
		return toResponses(listPaginated(search, format, sortKey, orderedOnly, userId, page, size));
	}

	@Transactional(readOnly = true)
	public List<BookResponse> listResponses(String search) {
		return toResponses(listAll(search));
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
	public Optional<BookResponse> findResponseById(Long id) {
		if (id == null) {
			return Optional.empty();
		}
		return editions.findById(id).map(edition -> {
			List<BookEdition> recommendations = findRecommendations(id, 5);
			List<BookEdition> all = new ArrayList<>(recommendations.size() + 1);
			all.add(edition);
			all.addAll(recommendations);

			Map<Long, List<CopyGroupResponse>> copyGroups = loadCopyGroupsFor(all);
			List<BookResponse> recommended = recommendations.stream()
					.map(recommendation -> toResponse(recommendation, copyGroups))
					.toList();
			return toResponse(edition, copyGroups).withRecommendations(recommended);
		});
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

	@Transactional(readOnly = true)
	public List<BookResponse> findResponsesByIds(List<Long> ids) {
		return toResponses(findAllById(ids));
	}

	private Page<BookResponse> toResponses(Page<BookEdition> page) {
		if (page.isEmpty()) {
			return page.map(edition -> BookResponse.from(edition, List.of()));
		}
		Map<Long, List<CopyGroupResponse>> copyGroups = loadCopyGroupsFor(page.getContent());
		return page.map(edition -> toResponse(edition, copyGroups));
	}

	private List<BookResponse> toResponses(List<BookEdition> editions) {
		if (editions == null || editions.isEmpty()) {
			return List.of();
		}
		Map<Long, List<CopyGroupResponse>> copyGroups = loadCopyGroupsFor(editions);
		return editions.stream()
				.map(edition -> toResponse(edition, copyGroups))
				.toList();
	}

	private BookResponse toResponse(BookEdition edition, Map<Long, List<CopyGroupResponse>> copyGroups) {
		return BookResponse.from(edition, copyGroups.getOrDefault(edition.getId(), List.of()));
	}

	private Map<Long, List<CopyGroupResponse>> loadCopyGroupsFor(Collection<BookEdition> editions) {
		List<Long> editionIds = editions.stream()
				.map(BookEdition::getId)
				.filter(Objects::nonNull)
				.distinct()
				.toList();
		if (editionIds.isEmpty()) {
			return Map.of();
		}
		return copies.findAvailableCopyGroups(editionIds).stream()
				.filter(row -> row.getEditionId() != null)
				.collect(Collectors.groupingBy(
						CopyGroupCount::getEditionId,
						Collectors.mapping(row -> new CopyGroupResponse(
								Boolean.TRUE.equals(row.getIsNew()),
								row.getBuyPrice(),
								row.getRentPrice(),
								Boolean.TRUE.equals(row.getPlatformUpload()),
								row.getAmount() != null ? row.getAmount() : 0L),
								Collectors.toList())));
	}
}
