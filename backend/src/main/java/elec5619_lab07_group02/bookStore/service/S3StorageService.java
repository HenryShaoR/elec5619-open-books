package elec5619_lab07_group02.bookStore.service;

import java.net.URI;
import java.time.Duration;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * Service for storing and retrieving book cover images to/from Cloudflare R2 / AWS S3.
 */
@Service
public class S3StorageService {

	private static final Logger log = LoggerFactory.getLogger(S3StorageService.class);

	private final String bucketName;
	private final String publicUrlBase;
	private final S3Client s3Client;
	private final RestClient httpClient;

	public S3StorageService(
			@Value("${app.s3.access-key-id:}") String accessKeyId,
			@Value("${app.s3.secret-access-key:}") String secretAccessKey,
			@Value("${app.s3.region:auto}") String region,
			@Value("${app.s3.bucket-name:open-book}") String bucketName,
			@Value("${app.s3.endpoint-url:}") String endpointUrl,
			@Value("${app.s3.public-url-base:}") String publicUrlBase) {
		this.bucketName = bucketName;
		this.publicUrlBase = (publicUrlBase != null && !publicUrlBase.isBlank())
				? publicUrlBase.replaceAll("/+$", "")
				: null;

		if (accessKeyId != null && !accessKeyId.isBlank()
				&& secretAccessKey != null && !secretAccessKey.isBlank()
				&& endpointUrl != null && !endpointUrl.isBlank()) {
			try {
				Region s3Region = "auto".equalsIgnoreCase(region) ? Region.of("auto") : Region.of(region);
				S3ClientBuilder builder = S3Client.builder()
						.credentialsProvider(StaticCredentialsProvider.create(
								AwsBasicCredentials.create(accessKeyId, secretAccessKey)))
						.region(s3Region)
						.endpointOverride(URI.create(endpointUrl))
						.serviceConfiguration(S3Configuration.builder()
								.pathStyleAccessEnabled(true)
								.build());

				this.s3Client = builder.build();
				log.info("Initialized S3/R2 storage client for bucket '{}' at endpoint '{}'", bucketName, endpointUrl);
			} catch (Exception e) {
				log.error("Failed to initialize S3 client: {}", e.getMessage(), e);
				throw new IllegalStateException("Could not configure S3 storage client", e);
			}
		} else {
			this.s3Client = null;
			log.warn("S3 credentials not fully configured; cloud image storage is disabled.");
		}

		java.net.http.HttpClient jdkClient = java.net.http.HttpClient.newBuilder()
				.followRedirects(java.net.http.HttpClient.Redirect.ALWAYS)
				.connectTimeout(Duration.ofSeconds(15))
				.build();

		this.httpClient = RestClient.builder()
				.requestFactory(new org.springframework.http.client.JdkClientHttpRequestFactory(jdkClient))
				.defaultHeader("User-Agent", "OpenBooks-Store/1.0 (s3-uploader)")
				.build();
	}

	public boolean isConfigured() {
		return s3Client != null && bucketName != null && !bucketName.isBlank();
	}

	/**
	 * Downloads an image from an external URL (such as OpenLibrary) and uploads it
	 * to the S3 bucket under the 'covers/' key prefix.
	 *
	 * @param sourceUrl the external image URL
	 * @param identifier an identifier to name the file (e.g. ISBN or edition ID)
	 * @return the public access URL (or relative proxy URL) for the stored image,
	 *         or the original URL if S3 is not configured or upload fails
	 */
	public String uploadImageFromUrl(String sourceUrl, String identifier) {
		if (sourceUrl == null || sourceUrl.isBlank()) {
			return null;
		}

		if (!isConfigured()) {
			return sourceUrl;
		}

		// Don't re-upload if it's already an S3/internal URL
		if (sourceUrl.startsWith("/api/books/covers/")
				|| (publicUrlBase != null && sourceUrl.startsWith(publicUrlBase))) {
			return sourceUrl;
		}

		try {
			log.info("Downloading book cover from {} for S3 storage...", sourceUrl);
			byte[] imageBytes = httpClient.get()
					.uri(URI.create(sourceUrl))
					.retrieve()
					.body(byte[].class);

			if (imageBytes == null || imageBytes.length < 200) {
				log.warn("Downloaded invalid or empty image ({} bytes) from {}",
						imageBytes != null ? imageBytes.length : 0, sourceUrl);
				return sourceUrl;
			}

			String cleanId = identifier != null && !identifier.isBlank()
					? identifier.replaceAll("[^a-zA-Z0-9_-]", "")
					: "cover_" + System.currentTimeMillis();

			String key = "covers/" + cleanId + ".jpg";
			return uploadBytes(key, imageBytes, "image/jpeg");
		} catch (Exception e) {
			log.error("Failed to download and store cover from {} to S3: {}", sourceUrl, e.getMessage());
			return sourceUrl;
		}
	}

	/**
	 * Checks if an object exists in S3 and contains valid image data (> 200 bytes).
	 */
	public boolean hasValidCover(String key) {
		if (!isConfigured() || key == null || key.isBlank()) {
			return false;
		}
		return getObject(key)
				.map(obj -> obj.bytes() != null && obj.bytes().length > 200)
				.orElse(false);
	}

	/**
	 * Uploads byte content directly to S3 under the specified key.
	 */
	public String uploadBytes(String key, byte[] content, String contentType) {
		if (!isConfigured()) {
			throw new IllegalStateException("S3 storage is not configured");
		}

		PutObjectRequest request = PutObjectRequest.builder()
				.bucket(bucketName)
				.key(key)
				.contentType(contentType != null ? contentType : "image/jpeg")
				.build();

		s3Client.putObject(request, RequestBody.fromBytes(content));
		log.info("Successfully uploaded image to S3 bucket '{}' with key '{}' ({} bytes)", bucketName, key, content.length);

		if (publicUrlBase != null && !publicUrlBase.isBlank()) {
			return publicUrlBase + "/" + key;
		}

		// Default to proxy endpoint (/api/books/covers/<filename>)
		String cleanFilename = key.startsWith("covers/") ? key.substring("covers/".length()) : key;
		return "/api/books/covers/" + cleanFilename;
	}

	/** Stores a private object and returns only its key, never a public URL. */
	public String uploadPrivateBytes(String key, byte[] content, String contentType) {
		if (!isConfigured()) throw new IllegalStateException("S3 storage is not configured");
		s3Client.putObject(PutObjectRequest.builder().bucket(bucketName).key(key)
				.contentType(contentType).build(), RequestBody.fromBytes(content));
		return key;
	}

	/** Removes a private object after a failed catalogue update. */
	public void deletePrivateObject(String key) {
		if (isConfigured() && key != null) {
			s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucketName).key(key).build());
		}
	}

	/**
	 * Retrieves object bytes and content type from S3 for streaming proxying.
	 */
	public Optional<StoredObject> getObject(String key) {
		if (!isConfigured() || key == null || key.isBlank()) {
			return Optional.empty();
		}

		String targetKey = (key.startsWith("covers/") || key.startsWith("ebooks/")) ? key : "covers/" + key;
		try {
			GetObjectRequest request = GetObjectRequest.builder()
					.bucket(bucketName)
					.key(targetKey)
					.build();

			ResponseBytes<GetObjectResponse> responseBytes = s3Client.getObjectAsBytes(request);
			String contentType = responseBytes.response().contentType();
			if (contentType == null || contentType.isBlank()) {
				contentType = "image/jpeg";
			}

			return Optional.of(new StoredObject(responseBytes.asByteArray(), contentType));
		} catch (Exception e) {
			log.warn("Failed to fetch object from S3 for key '{}': {}", key, e.getMessage());
			return Optional.empty();
		}
	}

	public record StoredObject(byte[] bytes, String contentType) {}
}
