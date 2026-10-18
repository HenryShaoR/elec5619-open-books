package elec5619_lab07_group02.bookStore.ebook;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.util.zip.CRC32;

import org.junit.jupiter.api.Test;


class EbookFormatTest {
    @Test
    void classifiesKnownOpenLibraryFormatsWithoutGuessingMissingMetadata() {
        assertThat(EbookFormatService.classifyFormat("Paperback")).isEqualTo("PAPER");
        assertThat(EbookFormatService.classifyFormat("Hardcover")).isEqualTo("PAPER");
        assertThat(EbookFormatService.classifyFormat("eBook")).isEqualTo("EBOOK");
        assertThat(EbookFormatService.classifyFormat(null)).isEqualTo("UNKNOWN");
    }

    @Test
    void acceptsEpubMimetypeAndRejectsOrdinaryZip() throws Exception {
        assertThat(EbookStorageService.isEpub(archive("application/epub+zip", true))).isTrue();
        assertThat(EbookStorageService.isEpub(archive("application/zip", true))).isFalse();
        assertThat(EbookStorageService.isEpub(archive("application/epub+zip", false))).isFalse();
        assertThat(EbookStorageService.isEpub(new byte[]{1, 2, 3})).isFalse();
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
