package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

class S3StorageServiceTest {

	private S3StorageService unconfiguredService;
	private S3StorageService serviceWithPublicBase;
	private S3StorageService configuredService;
	private S3Client mockS3Client;
	private S3Presigner mockS3Presigner;

	@BeforeEach
	void setUp() {
		unconfiguredService = new S3StorageService("", "", "auto", "open-book", "", "");
		serviceWithPublicBase = new S3StorageService("", "", "auto", "open-book", "", "https://cdn.example.com/books/");
		
		configuredService = new S3StorageService("", "", "us-east-1", "open-book", "", null);
		mockS3Client = mock(S3Client.class);
		mockS3Presigner = mock(S3Presigner.class);
		ReflectionTestUtils.setField(configuredService, "s3Client", mockS3Client);
		ReflectionTestUtils.setField(configuredService, "s3Presigner", mockS3Presigner);
	}

	@Test
	void unconfiguredServiceReportsNotConfigured() {
		assertThat(unconfiguredService.isConfigured()).isFalse();
		String result = unconfiguredService.uploadImageFromUrl("https://example.com/cover.jpg", "9781234567890");
		assertThat(result).isEqualTo("https://example.com/cover.jpg");
	}

	@Test
	void nullOrEmptyCoverUrlReturnsNull() {
		assertThat(unconfiguredService.uploadImageFromUrl(null, "123")).isNull();
		assertThat(unconfiguredService.uploadImageFromUrl("  ", "123")).isNull();
	}

	@Test
	void uploadImageFromUrlDoesNotReuploadInternalProxyUrl() {
		String proxyUrl = "/api/books/covers/9780132350884.jpg";
		assertThat(unconfiguredService.uploadImageFromUrl(proxyUrl, "9780132350884")).isEqualTo(proxyUrl);
	}

	@Test
	void uploadImageFromUrlDoesNotReuploadPublicBaseUrl() {
		String cdnUrl = "https://cdn.example.com/books/covers/9780132350884.jpg";
		assertThat(serviceWithPublicBase.uploadImageFromUrl(cdnUrl, "9780132350884")).isEqualTo(cdnUrl);
	}

	@Test
	void hasValidCoverReturnsFalseWhenUnconfigured() {
		assertThat(unconfiguredService.hasValidCover("covers/test.jpg")).isFalse();
	}

	@Test
	void hasValidCoverReturnsFalseWhenKeyNullOrBlank() {
		assertThat(unconfiguredService.hasValidCover(null)).isFalse();
		assertThat(unconfiguredService.hasValidCover("   ")).isFalse();
	}

	@Test
	void getObjectReturnsEmptyWhenUnconfiguredOrKeyBlank() {
		assertThat(unconfiguredService.getObject(null)).isEmpty();
		assertThat(unconfiguredService.getObject("")).isEmpty();
		assertThat(unconfiguredService.getObject("covers/test.jpg")).isEmpty();
	}

	@Test
	void uploadBytesThrowsWhenUnconfigured() {
		assertThatThrownBy(() -> unconfiguredService.uploadBytes("test.jpg", new byte[] { 1, 2, 3 }, "image/jpeg"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("S3 storage is not configured");
	}

	@Test
	void uploadBytesReturnsProxyUrlWhenNoPublicUrlBase() {
		when(mockS3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
				.thenReturn(PutObjectResponse.builder().build());

		String result = configuredService.uploadBytes("covers/dune.jpg", new byte[] { 1, 2, 3 }, null);

		assertThat(result).isEqualTo("/api/books/covers/dune.jpg");
		verify(mockS3Client).putObject(any(PutObjectRequest.class), any(RequestBody.class));
	}

	@Test
	void uploadBytesReturnsCdnUrlWhenPublicUrlBaseConfigured() {
		ReflectionTestUtils.setField(serviceWithPublicBase, "s3Client", mockS3Client);
		when(mockS3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
				.thenReturn(PutObjectResponse.builder().build());

		String result = serviceWithPublicBase.uploadBytes("covers/clean_code.jpg", new byte[] { 1, 2, 3 }, "image/png");

		assertThat(result).isEqualTo("https://cdn.example.com/books/covers/clean_code.jpg");
	}

	@Test
	void uploadBytesHandlesFilenameWithoutCoversPrefix() {
		when(mockS3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
				.thenReturn(PutObjectResponse.builder().build());

		String result = configuredService.uploadBytes("dune.jpg", new byte[] { 1, 2, 3 }, "image/jpeg");

		assertThat(result).isEqualTo("/api/books/covers/dune.jpg");
	}

	@Test
	void getObjectReturnsBytesAndContentTypeWhenFound() {
		GetObjectResponse response = GetObjectResponse.builder().contentType("image/png").build();
		ResponseBytes<GetObjectResponse> responseBytes = ResponseBytes.fromByteArray(response, new byte[] { 10, 20, 30 });
		when(mockS3Client.getObjectAsBytes(any(GetObjectRequest.class))).thenReturn(responseBytes);

		Optional<S3StorageService.StoredObject> obj = configuredService.getObject("test.jpg");

		assertThat(obj).isPresent();
		assertThat(obj.get().contentType()).isEqualTo("image/png");
		assertThat(obj.get().bytes()).containsExactly(10, 20, 30);
	}

	@Test
	void getObjectFallsBackToJpegWhenContentTypeIsBlank() {
		GetObjectResponse response = GetObjectResponse.builder().contentType("  ").build();
		ResponseBytes<GetObjectResponse> responseBytes = ResponseBytes.fromByteArray(response, new byte[] { 10, 20 });
		when(mockS3Client.getObjectAsBytes(any(GetObjectRequest.class))).thenReturn(responseBytes);

		Optional<S3StorageService.StoredObject> obj = configuredService.getObject("covers/test.jpg");

		assertThat(obj).isPresent();
		assertThat(obj.get().contentType()).isEqualTo("image/jpeg");
	}

	@Test
	void getObjectReturnsEmptyWhenS3ThrowsException() {
		when(mockS3Client.getObjectAsBytes(any(GetObjectRequest.class)))
				.thenThrow(NoSuchKeyException.builder().message("Key not found").build());

		Optional<S3StorageService.StoredObject> obj = configuredService.getObject("missing.jpg");

		assertThat(obj).isEmpty();
	}

	@Test
	void hasValidCoverReturnsTrueWhenBytesExceedThreshold() {
		byte[] largeBytes = new byte[205];
		GetObjectResponse response = GetObjectResponse.builder().contentType("image/jpeg").build();
		when(mockS3Client.getObjectAsBytes(any(GetObjectRequest.class)))
				.thenReturn(ResponseBytes.fromByteArray(response, largeBytes));

		assertThat(configuredService.hasValidCover("covers/valid.jpg")).isTrue();
	}

	@Test
	void hasValidCoverReturnsFalseWhenBytesBelowThreshold() {
		byte[] smallBytes = new byte[150];
		GetObjectResponse response = GetObjectResponse.builder().contentType("image/jpeg").build();
		when(mockS3Client.getObjectAsBytes(any(GetObjectRequest.class)))
				.thenReturn(ResponseBytes.fromByteArray(response, smallBytes));

		assertThat(configuredService.hasValidCover("covers/tiny.jpg")).isFalse();
	}

	@Test
	void uploadImageFromUrlReturnsOriginalWhenDownloadFails() {
		String result = configuredService.uploadImageFromUrl("http://invalid-non-existent-domain-xyz123.com/img.jpg", "abc-123");
		assertThat(result).isEqualTo("http://invalid-non-existent-domain-xyz123.com/img.jpg");
	}

	@Test
	void constructorThrowsWhenInvalidEndpointUrl() {
		assertThatThrownBy(() -> new S3StorageService("key", "secret", "auto", "bucket", ":::invalid-url:::", ""))
				.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void doesObjectExistReturnsTrueWhenPresent() {
		when(mockS3Client.headObject(any(HeadObjectRequest.class)))
				.thenReturn(HeadObjectResponse.builder().build());

		assertThat(configuredService.doesObjectExist("ebooks/test.epub")).isTrue();
	}

	@Test
	void doesObjectExistReturnsFalseWhenNoSuchKey() {
		when(mockS3Client.headObject(any(HeadObjectRequest.class)))
				.thenThrow(NoSuchKeyException.builder().message("not found").build());

		assertThat(configuredService.doesObjectExist("ebooks/missing.epub")).isFalse();
	}

	@Test
	void doesObjectExistReturnsFalseWhenUnconfigured() {
		assertThat(unconfiguredService.doesObjectExist("ebooks/test.epub")).isFalse();
	}

	@Test
	void generatePresignedGetUrlReturnsUrlWhenConfigured() throws Exception {
		PresignedGetObjectRequest presigned = mock(PresignedGetObjectRequest.class);
		when(presigned.url()).thenReturn(URI.create("https://s3.example.com/bucket/covers/test.jpg?sig=abc").toURL());
		when(mockS3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(presigned);

		Optional<String> result = configuredService.generatePresignedGetUrl("covers/test.jpg", Duration.ofMinutes(15), "test.jpg");

		assertThat(result).contains("https://s3.example.com/bucket/covers/test.jpg?sig=abc");
	}

	@Test
	void generatePresignedGetUrlReturnsEmptyWhenUnconfigured() {
		Optional<String> result = unconfiguredService.generatePresignedGetUrl("covers/test.jpg", Duration.ofMinutes(15), null);
		assertThat(result).isEmpty();
	}

	@Test
	void generatePresignedPutUrlReturnsUrlWhenConfigured() throws Exception {
		PresignedPutObjectRequest presigned = mock(PresignedPutObjectRequest.class);
		when(presigned.url()).thenReturn(URI.create("https://s3.example.com/bucket/ebooks/new.epub?sig=xyz").toURL());
		when(mockS3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(presigned);

		Optional<String> result = configuredService.generatePresignedPutUrl("ebooks/new.epub", "application/epub+zip", Duration.ofMinutes(15));

		assertThat(result).contains("https://s3.example.com/bucket/ebooks/new.epub?sig=xyz");
	}

	@Test
	void generatePresignedPutUrlReturnsEmptyWhenUnconfigured() {
		Optional<String> result = unconfiguredService.generatePresignedPutUrl("ebooks/new.epub", "application/epub+zip", Duration.ofMinutes(15));
		assertThat(result).isEmpty();
	}
}
