package elec5619_lab07_group02.bookStore.ebook;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpStatus;

import elec5619_lab07_group02.bookStore.dto.request.BookRequest;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.provider.BookProviderClient;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.service.BookAdminService;

@Service
public class EbookService {
    private final BookAdminService bookAdminService;
    private final BookEditionRepository editions;
    private final EbookAssetRepository assets;
    private final EbookStorageService storage;
    private final EbookLookupService lookup;

    public EbookService(BookAdminService bookAdminService, BookEditionRepository editions,
            EbookAssetRepository assets, EbookStorageService storage, EbookLookupService lookup) {
        this.bookAdminService = bookAdminService;
        this.editions = editions;
        this.assets = assets;
        this.storage = storage;
        this.lookup = lookup;
    }

    @Transactional
    public EbookResponse upload(EbookUploadRequest metadata, MultipartFile epub, User admin) {
        EbookLookupResponse candidate = lookup.lookup(metadata.isbn13());
        String isbn = BookProviderClient.cleanIsbn(metadata.isbn13());
        if ("PAPER".equals(candidate.format())) {
            throw new EbookException(HttpStatus.BAD_REQUEST,
                    "This ISBN is a paper book. Use Add Paper Book instead.");
        }
        if (metadata.buyPrice() == null && metadata.rentPrice() == null) {
            throw new IllegalArgumentException("Enter a buy price, a borrow price, or both.");
        }
        if (epub == null || epub.isEmpty() || epub.getSize() > 25L * 1024 * 1024
                || epub.getOriginalFilename() == null
                || !epub.getOriginalFilename().toLowerCase(java.util.Locale.ROOT).endsWith(".epub")) {
            throw new IllegalArgumentException("Upload an EPUB file no larger than 25 MB.");
        }
        if (editions.existsByIsbn13(isbn)) {
            throw new EbookException(HttpStatus.CONFLICT, "That ISBN is already in the catalogue.");
        }

        String key = storage.put(epub);
        try {
            BookRequest request = new BookRequest(metadata.title(), metadata.authors(), isbn,
                    metadata.isbn10(), metadata.buyPrice() != null ? metadata.buyPrice() : metadata.rentPrice(),
                    "EBOOK", metadata.pageNumber(), metadata.description(), metadata.coverImage(),
                    metadata.publishYear(), metadata.publisher(), java.util.List.of());
            BookEdition edition = bookAdminService.add(request, admin);
            EbookAsset asset = assets.saveAndFlush(new EbookAsset(edition, key,
                    metadata.buyPrice(), metadata.rentPrice()));
            return EbookResponse.from(asset);
        } catch (RuntimeException failure) {
            try { storage.delete(key); } catch (RuntimeException cleanupFailure) { failure.addSuppressed(cleanupFailure); }
            throw failure;
        }
    }

    @Transactional(readOnly = true)
    public java.util.List<EbookResponse> list() {
        return assets.findByAvailableTrue().stream().map(EbookResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public EbookResponse find(long id) {
        return assets.findByEditionIdAndAvailableTrue(id).map(EbookResponse::from)
                .orElseThrow(() -> new EbookException(HttpStatus.NOT_FOUND, "No such eBook."));
    }
}
