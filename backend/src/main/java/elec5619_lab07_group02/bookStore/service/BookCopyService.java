package elec5619_lab07_group02.bookStore.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.request.CopyRequest;
import elec5619_lab07_group02.bookStore.dto.request.UpdateCopiesRequest;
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
		return copies.findAllWithDetails(Sort.by(Sort.Direction.DESC, "createdAt"))
				.stream()
				.map(AdminCopyResponse::from)
				.toList();
	}

	@Transactional(readOnly = true)
	public Page<AdminCopyResponse> listCopiesForEdition(Long editionId, Long copyIdFilter, Pageable pageable) {
		return copies.findByEditionIdWithDetails(editionId, copyIdFilter, pageable)
				.map(AdminCopyResponse::from);
	}

	@Transactional
	public void updateCopies(Long editionId, UpdateCopiesRequest request) {
		if (request == null || request.copyIds() == null || request.copyIds().isEmpty()) {
			return;
		}
		List<BookCopy> toUpdate = copies.findByIdInAndEditionId(request.copyIds(), editionId);
		for (BookCopy copy : toUpdate) {
			BookCopy.Status currentStatus = copy.getStatus() != null ? copy.getStatus() : BookCopy.Status.AVAILABLE;
			if (currentStatus == BookCopy.Status.SOLD || currentStatus == BookCopy.Status.RENTED) {
				throw BookAdminException.badRequest("Cannot update copy #" + copy.getId() + " because it is currently " + currentStatus.name().toLowerCase() + ".");
			}
			if (request.status() != null && !request.status().isBlank()) {
				if ("AVAILABLE".equalsIgnoreCase(request.status())) {
					copy.setStatus(BookCopy.Status.AVAILABLE);
				} else if ("REMOVED".equalsIgnoreCase(request.status())) {
					copy.setStatus(BookCopy.Status.REMOVED);
				} else {
					throw BookAdminException.badRequest("Status can only be toggled between AVAILABLE and REMOVED.");
				}
			}
			if (request.isNew() != null) {
				copy.setNew(request.isNew());
			}
			if (request.buyPrice() != null) {
				copy.setBuyPrice(request.buyPrice());
			}
			if (Boolean.FALSE.equals(request.canBorrow())) {
				copy.setRentPrice(null);
			} else if (request.rentPrice() != null) {
				copy.setRentPrice(request.rentPrice());
			}
		}
		copies.saveAll(toUpdate);
		log.info("Updated {} copies for edition {}", toUpdate.size(), editionId);
	}

	@Transactional
	public void batchDeleteCopies(Long editionId, List<Long> copyIds) {
		if (copyIds == null || copyIds.isEmpty()) {
			return;
		}
		List<BookCopy> toDelete = copies.findByIdInAndEditionId(copyIds, editionId);
		for (BookCopy copy : toDelete) {
			BookCopy.Status currentStatus = copy.getStatus() != null ? copy.getStatus() : BookCopy.Status.AVAILABLE;
			if (currentStatus == BookCopy.Status.SOLD || currentStatus == BookCopy.Status.RENTED) {
				throw BookAdminException.badRequest("Cannot delete copy #" + copy.getId() + " because it is currently " + currentStatus.name().toLowerCase() + ".");
			}
		}
		copies.deleteAll(toDelete);
		log.info("Deleted {} copies for edition {}", toDelete.size(), editionId);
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
