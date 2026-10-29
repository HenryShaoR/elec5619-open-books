package elec5619_lab07_group02.bookStore.sell;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.request.BookRequest;
import elec5619_lab07_group02.bookStore.dto.response.BookCandidateDto;
import elec5619_lab07_group02.bookStore.service.BookFormatService;
import elec5619_lab07_group02.bookStore.model.BookCopy;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.provider.BookProviderClient;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.service.BookAdminService;
import elec5619_lab07_group02.bookStore.service.LoginService;

/** Seller-owned physical listings. Catalogue and authentication remain shared services. */
@Service
public class SellService {
	private final BookAdminService bookAdminService;
	private final BookEditionRepository editions;
	private final SellListingRepository listings;
	private final LoginService loginService;
	private final BookFormatService formats;

	public SellService(BookAdminService bookAdminService, BookEditionRepository editions,
			SellListingRepository listings, LoginService loginService, BookFormatService formats) {
		this.bookAdminService = bookAdminService;
		this.editions = editions;
		this.listings = listings;
		this.loginService = loginService;
		this.formats = formats;
	}

	@Transactional(readOnly = true)
	public BookCandidateDto lookup(Long sellerId, String rawIsbn) {
		requireSeller(sellerId);
		String isbn = normalizeIsbn(rawIsbn);
		requirePhysical(isbn);
		return findCandidate(isbn);
	}

    /** A bookstore buyout uses admin-owned inventory and the admin's resale/rental prices. */
    @Transactional
    public SellListingResponse acquire(User admin, String rawIsbn,
            elec5619_lab07_group02.bookStore.dto.request.CopyRequest request) {
        if (admin == null || admin.getRole() != User.Role.ADMIN || admin.getStatus() != User.Status.ACTIVE)
            throw elec5619_lab07_group02.bookStore.exception.LoginException.adminOnly();
        String isbn = normalizeIsbn(rawIsbn);
        requirePhysical(isbn);
        BookCandidateDto candidate = findCandidate(isbn);
        BookEdition edition = editions.findByIsbnAny(isbn)
                .or(() -> candidate.isbn13() == null ? java.util.Optional.empty() : editions.findByIsbn13(candidate.isbn13()))
                .orElseGet(() -> bookAdminService.add(new BookRequest(candidate.title(), candidate.authors(),
                    candidate.isbn13() == null ? "" : candidate.isbn13(), request.buyPrice(), "PHYSICAL",
                    candidate.pageNumber(), candidate.description(), candidate.coverImage(), candidate.publishYear(),
                    candidate.publisher(), List.of()), admin));
        BookCopy copy = listings.saveAndFlush(new BookCopy(edition, admin, false, request.buyPrice(), request.rentPrice()));
        return SellListingResponse.from(copy);
    }

	@Transactional(readOnly = true)
	public List<SellListingResponse> mine(Long sellerId) {
		requireSeller(sellerId);
		return listings.findMine(sellerId).stream().map(SellListingResponse::from).toList();
	}

	@Transactional
	public void withdraw(Long sellerId, Long listingId) {
		requireSeller(sellerId);
		BookCopy copy = listings.lockById(listingId).orElseThrow(SellException::listingNotFound);
		if (!copy.getUploadedBy().getId().equals(sellerId)) {
			throw SellException.notOwner();
		}
		if (copy.getStatus() == BookCopy.Status.SOLD || copy.getStatus() == BookCopy.Status.RENTED) {
			throw SellException.listingUnavailable();
		}
		copy.setStatus(BookCopy.Status.REMOVED);
	}

	private User requireSeller(Long sellerId) {
		User seller = loginService.requireAccount(sellerId);
		if (seller != null && seller.getRole() == User.Role.ADMIN) {
			throw SellException.adminCannotSell();
		}
		return seller;
	}

	private BookCandidateDto findCandidate(String isbn) {
		BookCandidateDto candidate = bookAdminService.lookupCandidateByIsbn(isbn)
				.orElseThrow(SellException::bookNotFound);
		if (candidate.title() == null || candidate.title().isBlank()) {
			throw SellException.bookNotFound();
		}
		return candidate;
	}

	private void requirePhysical(String isbn) {
		if (java.util.Set.of("EBOOK", "AUDIOBOOK").contains(formats.classifyIsbn(isbn))) {
			throw SellException.ebookIsbn();
		}
	}

	private static String normalizeIsbn(String rawIsbn) {
		String isbn = BookProviderClient.cleanIsbn(rawIsbn);
		if (!BookProviderClient.isValidIsbn10(isbn) && !BookProviderClient.isValidIsbn13(isbn)) {
			throw SellException.invalidIsbn();
		}
		if (BookProviderClient.isValidIsbn10(isbn)) {
			return BookProviderClient.isbn10ToIsbn13(isbn);
		}
		return isbn;
	}
}
