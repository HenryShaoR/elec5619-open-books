package elec5619_lab07_group02.bookStore.ebook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.service.BookAdminService;

@ExtendWith(MockitoExtension.class)
class EbookServiceTest {
    @Mock BookAdminService admin;
    @Mock BookEditionRepository editions;
    @Mock EbookAssetRepository assets;
    @Mock EbookStorageService storage;
    @Mock EbookLookupService lookup;
    @InjectMocks EbookService service;

    private static final String ISBN = "9780593135204";

    private static EbookUploadRequest request() {
        return new EbookUploadRequest("Digital Book", List.of("Writer"), ISBN, "", 200,
                "Description", "", "2024", "Publisher", new BigDecimal("12.00"),
                new BigDecimal("3.00"));
    }

    private static EbookLookupResponse candidate(String format) {
        return new EbookLookupResponse("Digital Book", List.of("Writer"), ISBN, "", 200,
                null, null, "2024", "Publisher", "OpenLibrary", format);
    }

    @Test
    void rejectsPaperIsbnBeforeStoringFile() {
        when(lookup.lookup(ISBN)).thenReturn(candidate("PAPER"));

        assertThatThrownBy(() -> service.upload(request(), null, null))
                .isInstanceOf(EbookException.class)
                .hasMessageContaining("paper book");
        verify(storage, never()).put(any());
    }

    @Test
    void createsDigitalOfferWithoutPhysicalCopies() {
        var file = new MockMultipartFile("epub", "book.epub", "application/epub+zip", new byte[]{1});
        BookEdition edition = new BookEdition("Digital Book");
        when(lookup.lookup(ISBN)).thenReturn(candidate("EBOOK"));
        when(storage.put(file)).thenReturn("ebooks/private.epub");
        when(admin.add(any(), isNull())).thenReturn(edition);
        when(assets.saveAndFlush(any(EbookAsset.class))).thenAnswer(call -> call.getArgument(0));

        var response = service.upload(request(), file, null);

        assertThat(response.buyPrice()).isEqualByComparingTo("12.00");
        assertThat(response.rentPrice()).isEqualByComparingTo("3.00");
        assertThat(response.title()).isEqualTo("Digital Book");
    }

    @Test
    void rejectsOversizedEpubBeforeStoringIt() {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getSize()).thenReturn(25L * 1024 * 1024 + 1);
        when(lookup.lookup(ISBN)).thenReturn(candidate("EBOOK"));

        assertThatThrownBy(() -> service.upload(request(), file, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("25 MB");
        verify(storage, never()).put(any());
    }

    @Test
    void requiresAtLeastOnePurchaseOptionBeforeStoringFile() {
        var noPrice = new EbookUploadRequest("Digital Book", List.of("Writer"), ISBN, "", 200,
                "Description", "", "2024", "Publisher", null, null);
        var file = new MockMultipartFile("epub", "book.epub", "application/epub+zip", new byte[]{1});
        when(lookup.lookup(ISBN)).thenReturn(candidate("EBOOK"));

        assertThatThrownBy(() -> service.upload(noPrice, file, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("buy price");
        verify(storage, never()).put(any());
    }

    @Test
    void removesUploadedObjectWhenCatalogueCreationFails() {
        var file = new MockMultipartFile("epub", "book.epub", "application/epub+zip", new byte[]{1});
        when(lookup.lookup(ISBN)).thenReturn(candidate("EBOOK"));
        when(storage.put(file)).thenReturn("ebooks/private.epub");
        when(admin.add(any(), isNull())).thenThrow(new IllegalStateException("Catalogue unavailable"));

        assertThatThrownBy(() -> service.upload(request(), file, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Catalogue unavailable");
        verify(storage).delete("ebooks/private.epub");
    }
}
