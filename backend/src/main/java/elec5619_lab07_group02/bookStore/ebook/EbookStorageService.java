package elec5619_lab07_group02.bookStore.ebook;

import java.net.URI;
import java.util.UUID;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

/** EPUBs go to a separate, private S3-compatible bucket. No public URL is issued. */
@Service
public class EbookStorageService {
    private final String bucket;
    private final S3Client client;
    private final boolean autoCreateBucket;

    public EbookStorageService(
            @Value("${EBOOK_S3_ACCESS_KEY_ID:}") String accessKey,
            @Value("${EBOOK_S3_SECRET_ACCESS_KEY:}") String secretKey,
            @Value("${EBOOK_S3_REGION:us-east-1}") String region,
            @Value("${EBOOK_S3_BUCKET_NAME:}") String bucket,
            @Value("${EBOOK_S3_ENDPOINT_URL:}") String endpoint,
            @Value("${EBOOK_S3_AUTO_CREATE_BUCKET:false}") boolean autoCreateBucket) {
        this.bucket = bucket;
        this.autoCreateBucket = autoCreateBucket;
        this.client = accessKey.isBlank() || secretKey.isBlank() || bucket.isBlank() || endpoint.isBlank()
                ? null
                : S3Client.builder()
                    .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                    .region(Region.of(region))
                    .endpointOverride(URI.create(endpoint))
                    .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                    .build();
    }

    public String put(MultipartFile file) {
        if (client == null) throw new IllegalStateException("Private eBook S3 storage is not configured.");
        String key = "ebooks/" + UUID.randomUUID() + ".epub";
        try {
            byte[] bytes = file.getBytes();
            if (!isEpub(bytes)) {
                throw new IllegalArgumentException("The uploaded file is not a valid EPUB archive.");
            }
            if (autoCreateBucket) {
                try {
                    client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
                } catch (S3Exception error) {
                    if (error.statusCode() != 404) throw error;
                    client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
                }
            }
            client.putObject(PutObjectRequest.builder().bucket(bucket).key(key)
                    .contentType("application/epub+zip").build(), RequestBody.fromBytes(bytes));
            return key;
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Could not read the EPUB file.", e);
        }
    }

    static boolean isEpub(byte[] bytes) {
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
        } catch (java.io.IOException error) {
            return false;
        }
    }

    public void delete(String key) {
        if (client != null && key != null) {
            client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
        }
    }
}
