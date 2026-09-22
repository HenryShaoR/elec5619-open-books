package elec5619_lab07_group02.bookStore.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.request.CopyRequest;
import elec5619_lab07_group02.bookStore.dto.response.AdminCopyResponse;
import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.model.BookCopy;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.BookCopyRepository;

@Service
public class BookCopyService {

	private static final Logger log = LoggerFactory.getLogger(BookCopyService.class);

	private final BookCopyRepository copies;

	public BookCopyService(BookCopyRepository copies) {
		this.copies = copies;
	}

	@Transactional(readOnly = true)
	public List<AdminCopyResponse> listCopies() {
		return copies.findAllWithDetails(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
				.map(AdminCopyResponse::from)
				.toList();
	}

	@Transactional
	public void removeCopy(long copyId) {
		BookCopy copy = copies.findById(copyId)
				.orElseThrow(BookAdminException::notFound);
		copies.delete(copy);
		log.info("Removed copy {} of edition {}", copyId, copy.getEdition().getTitle());
	}

	@Transactional
	public void createCopies(BookEdition edition, User uploader, List<CopyRequest> copyRequests) {
		if (copyRequests == null || copyRequests.isEmpty()) {
			return;
		}
		if (uploader == null) {
			throw new IllegalArgumentException("Uploader cannot be null when creating book copies.");
		}

		for (CopyRequest cr : copyRequests) {
			for (int i = 0; i < cr.amount(); i++) {
				edition.getCopies().add(new BookCopy(
						edition, uploader, cr.isNew(), cr.buyPrice(), cr.rentPrice()));
			}
		}
	}
}
