package elec5619_lab07_group02.bookStore.service;

import java.util.List;
import java.util.Optional;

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
