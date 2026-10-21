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

    private BookAdminService service;

    @BeforeEach
    void setUp() {
        service = new BookAdminService(editions, copies, authors, provider, storage, users, formats);
    }

    private static DigitalBookUploadRequest metadata() {
        return new DigitalBookUploadRequest("Digital Book", List.of(), ISBN, "", 120,
                "Description", "", "2024", "Publisher", new BigDecimal("12.00"));
    }

    @Test
    void rejectsPaperIsbnBeforeUploading() {
        when(formats.classifyIsbn(ISBN)).thenReturn("PAPER");
        assertThatThrownBy(() -> service.addDigital(metadata(), null, null))
                .isInstanceOf(BookAdminException.class).hasMessageContaining("paper book");
        verify(storage, never()).uploadPrivateBytes(anyString(), any(), anyString());
    }

    @Test
    void rejectsMalformedEpubBeforeUploading() {
        when(formats.classifyIsbn(ISBN)).thenReturn("EBOOK");
        when(storage.isConfigured()).thenReturn(true);
        var file = new MockMultipartFile("epub", "book.epub", "application/epub+zip", new byte[]{1, 2, 3});
        assertThatThrownBy(() -> service.addDigital(metadata(), file, null))
                .isInstanceOf(BookAdminException.class).hasMessageContaining("valid EPUB");
        verify(storage, never()).uploadPrivateBytes(anyString(), any(), anyString());
    }

    @Test
    void requiresBuyPriceBeforeUploading() {
        when(formats.classifyIsbn(ISBN)).thenReturn("EBOOK");
        var noPrice = new DigitalBookUploadRequest("Digital Book", List.of(), ISBN, "", 120,
                "Description", "", "2024", "Publisher", null);
        assertThatThrownBy(() -> service.addDigital(noPrice, null, null))
                .isInstanceOf(BookAdminException.class).hasMessageContaining("buy price");
        verify(storage, never()).uploadPrivateBytes(anyString(), any(), anyString());
    }

    @Test
    void storesDigitalPricesAndPrivateKeyOnOrdinaryEdition() throws Exception {
        when(formats.classifyIsbn(ISBN)).thenReturn("EBOOK");
        when(storage.isConfigured()).thenReturn(true);
        when(editions.saveAndFlush(any(BookEdition.class))).thenAnswer(call -> call.getArgument(0));
        when(authors.resolveAuthors(List.of())).thenReturn(Set.of());
        var file = new MockMultipartFile("epub", "book.epub", "application/epub+zip", epub());

        TransactionSynchronizationManager.initSynchronization();
        try {
            BookEdition saved = service.addDigital(metadata(), file, null);
            assertThat(saved.getBookType()).isEqualTo("EBOOK");
            assertThat(saved.getUrl()).startsWith("ebooks/").endsWith(".epub");
            assertThat(saved.getPrice()).isEqualByComparingTo("12.00");
            verify(storage).uploadPrivateBytes(anyString(), any(), anyString());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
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
