package elec5619_lab07_group02.bookStore.model;

/**
 * Supported digital asset types for storage and direct-to-S3 uploads/downloads.
 * Reusable across eBooks, future audiobooks, and other digital formats.
 */
public enum DigitalAssetType {
	EBOOK("ebooks/", "application/epub+zip", ".epub"),
	AUDIOBOOK("audiobooks/", "audio/mpeg", ".mp3"),
	COVER("covers/", "image/jpeg", ".jpg");

	private final String prefix;
	private final String defaultContentType;
	private final String defaultExtension;

	DigitalAssetType(String prefix, String defaultContentType, String defaultExtension) {
		this.prefix = prefix;
		this.defaultContentType = defaultContentType;
		this.defaultExtension = defaultExtension;
	}

	public String getPrefix() {
		return prefix;
	}

	public String getDefaultContentType() {
		return defaultContentType;
	}

	public String getDefaultExtension() {
		return defaultExtension;
	}
}
