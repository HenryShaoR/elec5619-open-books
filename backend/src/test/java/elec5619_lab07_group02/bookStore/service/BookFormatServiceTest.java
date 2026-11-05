package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

class BookFormatServiceTest {
    @ParameterizedTest
    @CsvSource({
            "Spoken word,AUDIOBOOK", "MP3,AUDIOBOOK", "CD,AUDIOBOOK", "Cassette,AUDIOBOOK",
            "E-book,EBOOK", "Electronic resource,EBOOK", "Digital edition,EBOOK",
            "EPUB,EBOOK", "Kindle edition,EBOOK", "Hardback,PAPER", "Softcover,PAPER", "Print,PAPER",
            "Digital audio,AUDIOBOOK"
    })
    void classifiesFormatAliasesAndPrioritizesAudio(String metadata, String expected) {
        assertThat(BookFormatService.classifyFormat(metadata)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "Unknown", "Library binding"})
    void leavesUnrecognizedFormatsUnknown(String metadata) {
        assertThat(BookFormatService.classifyFormat(metadata)).isEqualTo("UNKNOWN");
    }

    @ParameterizedTest
    @CsvSource({"audiobook,AUDIOBOOK", "ebook,EBOOK", "PAPER,PAPER", "OTHER,PAPER"})
    void usesLocalCatalogueBeforeRequestingExternalMetadata(String localType, String expected) {
        BookEditionRepository editions = mock(BookEditionRepository.class);
        BookEdition edition = new BookEdition("Local book");
        edition.setBookType(localType);
        when(editions.findByIsbnAny("9780441172719")).thenReturn(Optional.of(edition));
        BookFormatService service = new BookFormatService(editions);
        RestClient.Builder client = RestClient.builder().baseUrl("https://openlibrary.org");
        MockRestServiceServer server = MockRestServiceServer.bindTo(client).build();
        ReflectionTestUtils.setField(service, "openLibrary", client.build());

        assertThat(service.classifyIsbn("9780441172719")).isEqualTo(expected);

        verify(editions).findByIsbnAny("9780441172719");
        server.verify(); // No external request is expected for a local edition.
    }

    @ParameterizedTest
    @CsvSource({
            "'{\"physical_format\":\"EPUB\"}',EBOOK",
            "'{\"physical_format\":\"Hardback\"}',PAPER",
            "'{\"physical_format\":\"MP3\"}',AUDIOBOOK",
            "'{\"title\":\"No format\"}',UNKNOWN",
            "'{\"physical_format\":null}',UNKNOWN",
            "'',UNKNOWN",
            "'invalid json',UNKNOWN"
    })
    void classifiesExternalMetadataAndHandlesMissingOrMalformedResponses(String body, String expected) {
        BookEditionRepository editions = mock(BookEditionRepository.class);
        BookFormatService service = new BookFormatService(editions);
        RestClient.Builder client = RestClient.builder().baseUrl("https://openlibrary.org");
        MockRestServiceServer server = MockRestServiceServer.bindTo(client).build();
        ReflectionTestUtils.setField(service, "openLibrary", client.build());
        server.expect(requestTo("https://openlibrary.org/isbn/9780441172719.json"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThat(service.classifyIsbn("9780441172719")).isEqualTo(expected);

        server.verify();
    }

    @ParameterizedTest
    @ValueSource(ints = {404, 429, 503})
    void returnsUnknownWhenMetadataProviderFails(int status) {
        BookFormatService service = new BookFormatService(mock(BookEditionRepository.class));
        RestClient.Builder client = RestClient.builder().baseUrl("https://openlibrary.org");
        MockRestServiceServer server = MockRestServiceServer.bindTo(client).build();
        ReflectionTestUtils.setField(service, "openLibrary", client.build());
        server.expect(requestTo("https://openlibrary.org/isbn/missing.json"))
                .andRespond(withStatus(HttpStatus.valueOf(status)));

        assertThat(service.classifyIsbn("missing")).isEqualTo("UNKNOWN");

        server.verify();
    }

    @Test
    void classifiesExplicitFormatsWithoutGuessingUnknownMetadata() {
        assertThat(BookFormatService.classifyFormat("Paperback")).isEqualTo("PAPER");
        assertThat(BookFormatService.classifyFormat("Hardcover")).isEqualTo("PAPER");
        assertThat(BookFormatService.classifyFormat("eBook")).isEqualTo("EBOOK");
        assertThat(BookFormatService.classifyFormat("Audiobook")).isEqualTo("AUDIOBOOK");
        assertThat(BookFormatService.classifyFormat("Audio CD")).isEqualTo("AUDIOBOOK");
        assertThat(BookFormatService.classifyFormat("Sound Recording")).isEqualTo("AUDIOBOOK");
        assertThat(BookFormatService.classifyFormat("Audio Cassette")).isEqualTo("AUDIOBOOK");
        assertThat(BookFormatService.classifyFormat(null)).isEqualTo("UNKNOWN");
    }

    @Test
    void acceptsEpubMimetypeAndRejectsOrdinaryZip() throws Exception {
        assertThat(EpubValidator.isEpub(archive("application/epub+zip", true))).isTrue();
        assertThat(EpubValidator.isEpub(archive("application/zip", true))).isFalse();
        assertThat(EpubValidator.isEpub(archive("application/epub+zip", false))).isFalse();
        assertThat(EpubValidator.isEpub(new byte[]{1, 2, 3})).isFalse();
    }

    private static byte[] archive(String type, boolean withContainer) throws Exception {
        byte[] contents = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(contents);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            ZipEntry entry = new ZipEntry("mimetype");
            entry.setMethod(ZipEntry.STORED);
            entry.setSize(contents.length);
            entry.setCompressedSize(contents.length);
            entry.setCrc(crc.getValue());
            zip.putNextEntry(entry);
            zip.write(contents);
            zip.closeEntry();
            if (withContainer) {
                zip.putNextEntry(new ZipEntry("META-INF/container.xml"));
                zip.write("<container/>".getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return output.toByteArray();
    }
}
