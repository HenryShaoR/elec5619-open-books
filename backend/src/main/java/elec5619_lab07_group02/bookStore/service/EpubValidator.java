package elec5619_lab07_group02.bookStore.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Checks the required EPUB archive entries before an upload reaches S3. */
public final class EpubValidator {
    private EpubValidator() {}

    public static boolean isEpub(byte[] bytes) {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry first = zip.getNextEntry();
            if (first == null || !"mimetype".equals(first.getName())
                    || first.getMethod() != ZipEntry.STORED
                    || !"application/epub+zip".equals(new String(zip.readNBytes(64), StandardCharsets.US_ASCII))) {
                return false;
            }
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if ("META-INF/container.xml".equals(entry.getName())) return true;
            }
            return false;
        } catch (IOException error) {
            return false;
        }
    }
}
