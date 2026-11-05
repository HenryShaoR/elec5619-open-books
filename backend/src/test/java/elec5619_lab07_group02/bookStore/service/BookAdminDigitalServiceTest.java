package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import elec5619_lab07_group02.bookStore.dto.request.DigitalBookUploadRequest;
import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.provider.BookProviderClient;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class BookAdminDigitalServiceTest {
    private static final String ISBN = "9780593135204";

    @Mock BookEditionRepository editions;
    @Mock BookCopyService copies;
    @Mock AuthorService authors;
    @Mock BookProviderClient provider;
    @Mock S3StorageService storage;
    @Mock UserRepository users;
    @Mock BookFormatService formats;
    @Mock elec5619_lab07_group02.bookStore.ai.BookAiEnrichmentService aiEnrichmentService;
    @Mock BookCoverStorageService coverStorageService;

    private BookAdminService service;

    @BeforeEach
    void setUp() {
        service = new BookAdminService(editions, copies, authors, provider, storage, users, formats, aiEnrichmentService, coverStorageService);
    }

    private static DigitalBookUploadRequest metadata() {
        return new DigitalBookUploadRequest("Digital Book", List.of(), ISBN, 120,
                "Description", "", "2024", "Publisher", new BigDecimal("12.00"), "ebooks/test.epub");
    }

    @Test
    void classificationNormalizesIsbn10AndRejectsInvalidIsbn() {
        when(formats.classifyIsbn("9780441172719")).thenReturn("PAPER");
        assertThat(service.classifyIsbn("0-441-17271-7")).isEqualTo("PAPER");
        assertThatThrownBy(() -> service.classifyIsbn("invalid")).isInstanceOf(BookAdminException.class);
    }

    @Test
    void digitalMetadataAndStorageConfigurationAreRequired() {
        assertThatThrownBy(() -> service.addDigital(null, null)).hasMessageContaining("Metadata is required");
        var missingKey = new DigitalBookUploadRequest("Book", List.of(), ISBN, 1, "", "", "", "", BigDecimal.TEN, " ");
        assertThatThrownBy(() -> service.addDigital(missingKey, null)).hasMessageContaining("Storage key is required");
        var invalidKey = new DigitalBookUploadRequest("Book", List.of(), ISBN, 1, "", "", "", "", BigDecimal.TEN, "covers/book.epub");
        assertThatThrownBy(() -> service.addDigital(invalidKey, null)).hasMessageContaining("Invalid storage key prefix");
        assertThatThrownBy(() -> service.addDigital(metadata(), null)).isInstanceOf(BookAdminException.class);
        assertThatThrownBy(() -> service.createPresignedUpload(null, null)).hasMessageContaining("Asset type is required");
    }

    @Test
    void rolledBackDigitalUploadDeletesPrivateAsset() {
        when(storage.isConfigured()).thenReturn(true);
        when(storage.doesObjectExist("ebooks/test.epub")).thenReturn(true);
        when(formats.classifyIsbn(ISBN)).thenReturn("EBOOK");
        when(editions.saveAndFlush(any(BookEdition.class))).thenAnswer(call -> call.getArgument(0));
        when(authors.resolveAuthors(List.of())).thenReturn(Set.of());
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.addDigital(metadata(), null);
            for (var synchronization : TransactionSynchronizationManager.getSynchronizations()) {
                synchronization.afterCompletion(org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK);
            }
            verify(storage).deletePrivateObject("ebooks/test.epub");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void catalogueQueriesAndPhysicalCopyOperationsDelegateToTheirRepositories() {
        BookEdition edition = new BookEdition("Paper book");
        when(editions.findById(11L)).thenReturn(java.util.Optional.of(edition));
        var pageable = org.springframework.data.domain.PageRequest.of(0, 10);
        when(editions.searchAdmin("Paper", pageable)).thenReturn(org.springframework.data.domain.Page.empty(pageable));
        when(copies.listCopiesForEdition(11L, null, pageable)).thenReturn(org.springframework.data.domain.Page.empty(pageable));
        assertThat(service.getById(11L)).isSameAs(edition);
        assertThat(service.list("Paper", pageable)).isEmpty();
        assertThat(service.listCopiesForEdition(11L, null, pageable)).isEmpty();
        var admin = new elec5619_lab07_group02.bookStore.model.User("admin@example.com", "hash", "salt", "admin");
        when(users.findFirstByRole(elec5619_lab07_group02.bookStore.model.User.Role.ADMIN)).thenReturn(java.util.Optional.of(admin));
        var requests = List.of(new elec5619_lab07_group02.bookStore.dto.request.CopyRequest(true, BigDecimal.TEN, null, 1));
        service.addCopiesForEdition(11L, null, requests);
        var update = new elec5619_lab07_group02.bookStore.dto.request.UpdateCopiesRequest(List.of(15L), false, BigDecimal.TEN, null, false);
        service.updateCopies(11L, update);
        service.batchDeleteCopies(11L, List.of(15L));
        verify(copies).createCopies(edition, admin, requests);
        verify(copies).updateCopies(11L, update);
        verify(copies).batchDeleteCopies(11L, List.of(15L));
        verify(editions).save(edition);
    }

    @Test
    void newEditionTruncatesMetadataAndResolvesOnlyKnownTags() {
        when(editions.saveAndFlush(any(BookEdition.class))).thenAnswer(call -> call.getArgument(0));
        when(authors.resolveAuthors(List.of())).thenReturn(Set.of());
        var request = new elec5619_lab07_group02.bookStore.dto.request.BookRequest("X".repeat(210), List.of(), "0-441-17271-7",
                BigDecimal.TEN, "PAPER".repeat(5), -1, "", "", "", "", List.of(), List.of("FICTION", "invalid"));
        BookEdition saved = service.add(request);
        assertThat(saved.getTitle()).hasSize(200);
        assertThat(saved.getBookType()).hasSize(20);
        assertThat(saved.getPageNumber()).isNull();
        assertThat(saved.getIsbn13()).isEqualTo("9780441172719");
        assertThat(saved.getTags()).containsExactly(elec5619_lab07_group02.bookStore.model.BookTag.FICTION);
    }

    @Test
    void createPresignedUploadReturnsUrl() {
        when(storage.isConfigured()).thenReturn(true);
        when(storage.generatePresignedPutUrl(anyString(), anyString(), any(java.time.Duration.class)))
                .thenReturn(java.util.Optional.of("https://s3.example.com/upload-target"));

        var req = new elec5619_lab07_group02.bookStore.dto.request.PresignedUploadRequest(
                elec5619_lab07_group02.bookStore.model.DigitalAssetType.EBOOK, "book.epub", "application/epub+zip");
        var res = service.createPresignedUpload(req, null);

        assertThat(res.uploadUrl()).isEqualTo("https://s3.example.com/upload-target");
        assertThat(res.storageKey()).startsWith("ebooks/").endsWith(".epub");
    }

    @Test
    void rejectsPaperIsbnBeforeUploading() {
        when(storage.isConfigured()).thenReturn(true);
        when(storage.doesObjectExist("ebooks/test.epub")).thenReturn(true);
        when(formats.classifyIsbn(ISBN)).thenReturn("PAPER");
        assertThatThrownBy(() -> service.addDigital(metadata(), null))
                .isInstanceOf(BookAdminException.class).hasMessageContaining("paper book");
    }

    @Test
    void rejectsMissingOrUnuploadedStorageKey() {
        when(storage.isConfigured()).thenReturn(true);
        when(storage.doesObjectExist("ebooks/test.epub")).thenReturn(false);
        assertThatThrownBy(() -> service.addDigital(metadata(), null))
                .isInstanceOf(BookAdminException.class).hasMessageContaining("not found in storage");
    }

    @Test
    void requiresBuyPriceBeforeUploading() {
        when(storage.isConfigured()).thenReturn(true);
        when(storage.doesObjectExist("ebooks/test.epub")).thenReturn(true);
        when(formats.classifyIsbn(ISBN)).thenReturn("EBOOK");
        var noPrice = new DigitalBookUploadRequest("Digital Book", List.of(), ISBN, 120,
                "Description", "", "2024", "Publisher", null, "ebooks/test.epub");
        assertThatThrownBy(() -> service.addDigital(noPrice, null))
                .isInstanceOf(BookAdminException.class).hasMessageContaining("buy price");
    }

    @Test
    void storesDigitalPricesAndPrivateKeyOnOrdinaryEdition() {
        when(storage.isConfigured()).thenReturn(true);
        when(storage.doesObjectExist("ebooks/test.epub")).thenReturn(true);
        when(formats.classifyIsbn(ISBN)).thenReturn("EBOOK");
        when(editions.saveAndFlush(any(BookEdition.class))).thenAnswer(call -> call.getArgument(0));
        when(authors.resolveAuthors(List.of())).thenReturn(Set.of());

        TransactionSynchronizationManager.initSynchronization();
        try {
            BookEdition saved = service.addDigital(metadata(), null);
            assertThat(saved.getBookType()).isEqualTo("EBOOK");
            assertThat(saved.getUrl()).isEqualTo("ebooks/test.epub");
            assertThat(saved.getPrice()).isEqualByComparingTo("12.00");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void createPresignedUploadForAudiobookReturnsUrl() {
        when(storage.isConfigured()).thenReturn(true);
        when(storage.generatePresignedPutUrl(anyString(), anyString(), any(java.time.Duration.class)))
                .thenReturn(java.util.Optional.of("https://s3.example.com/upload-target"));

        var req = new elec5619_lab07_group02.bookStore.dto.request.PresignedUploadRequest(
                elec5619_lab07_group02.bookStore.model.DigitalAssetType.AUDIOBOOK, "narration.mp3", "audio/mpeg");
        var res = service.createPresignedUpload(req, null);

        assertThat(res.uploadUrl()).isEqualTo("https://s3.example.com/upload-target");
        assertThat(res.storageKey()).startsWith("audiobooks/").endsWith(".mp3");
    }

    @Test
    void storesAudiobookPricesAndPrivateKeyWithAudiobookType() {
        when(storage.isConfigured()).thenReturn(true);
        when(storage.doesObjectExist("audiobooks/test.mp3")).thenReturn(true);
        when(formats.classifyIsbn(ISBN)).thenReturn("AUDIOBOOK");
        when(editions.saveAndFlush(any(BookEdition.class))).thenAnswer(call -> call.getArgument(0));
        when(authors.resolveAuthors(List.of())).thenReturn(Set.of());

        var audioMeta = new DigitalBookUploadRequest("Audio Book", List.of(), ISBN, 360,
                "Audiobook description", "", "2024", "Publisher", new BigDecimal("19.99"), "audiobooks/test.mp3");

        TransactionSynchronizationManager.initSynchronization();
        try {
            BookEdition saved = service.addDigital(audioMeta, null);
            assertThat(saved.getBookType()).isEqualTo("AUDIOBOOK");
            assertThat(saved.getUrl()).isEqualTo("audiobooks/test.mp3");
            assertThat(saved.getPrice()).isEqualByComparingTo("19.99");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void rejectsEbookIsbnForAudiobookUpload() {
        when(storage.isConfigured()).thenReturn(true);
        when(storage.doesObjectExist("audiobooks/test.mp3")).thenReturn(true);
        when(formats.classifyIsbn(ISBN)).thenReturn("EBOOK");

        var audioMeta = new DigitalBookUploadRequest("Audio Book", List.of(), ISBN, 360,
                "Description", "", "2024", "Publisher", new BigDecimal("19.99"), "audiobooks/test.mp3");

        assertThatThrownBy(() -> service.addDigital(audioMeta, null))
                .isInstanceOf(BookAdminException.class).hasMessageContaining("This ISBN is an eBook");
    }

    @Test
    void rejectsAudiobookIsbnForEbookUpload() {
        when(storage.isConfigured()).thenReturn(true);
        when(storage.doesObjectExist("ebooks/test.epub")).thenReturn(true);
        when(formats.classifyIsbn(ISBN)).thenReturn("AUDIOBOOK");

        assertThatThrownBy(() -> service.addDigital(metadata(), null))
                .isInstanceOf(BookAdminException.class).hasMessageContaining("This ISBN is an audiobook");
    }

    private static byte[] epub() throws Exception {
        byte[] mime = "application/epub+zip".getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(mime);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            ZipEntry entry = new ZipEntry("mimetype");
            entry.setMethod(ZipEntry.STORED);
            entry.setSize(mime.length);
            entry.setCompressedSize(mime.length);
            entry.setCrc(crc.getValue());
            zip.putNextEntry(entry);
            zip.write(mime);
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("META-INF/container.xml"));
            zip.write("<container/>".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return output.toByteArray();
    }
}
