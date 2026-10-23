package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;

class BookFormatServiceTest {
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
