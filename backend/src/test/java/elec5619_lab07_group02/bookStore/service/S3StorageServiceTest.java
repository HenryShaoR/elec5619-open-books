package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class S3StorageServiceTest {

	private S3StorageService unconfiguredService;
	private S3StorageService serviceWithPublicBase;

	@BeforeEach
	void setUp() {
		unconfiguredService = new S3StorageService("", "", "auto", "open-book", "", "");
		serviceWithPublicBase = new S3StorageService("", "", "auto", "open-book", "", "https://cdn.example.com/books");
	}

	@Test
	void unconfiguredServiceReportsNotConfigured() {
		assertThat(unconfiguredService.isConfigured()).isFalse();
		// Unconfigured upload should gracefully fall back to returning original source URL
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
}
