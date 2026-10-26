package elec5619_lab07_group02.bookStore.dto.response;

public record PresignedUploadResponse(
		String uploadUrl,
		String storageKey,
		String publicUrl,
		long expiresInSeconds) {

	public PresignedUploadResponse(String uploadUrl, String storageKey, long expiresInSeconds) {
		this(uploadUrl, storageKey, null, expiresInSeconds);
	}
}
