package elec5619_lab07_group02.bookStore.dto.request;

import elec5619_lab07_group02.bookStore.model.DigitalAssetType;
import jakarta.validation.constraints.NotNull;

public record PresignedUploadRequest(
		@NotNull(message = "assetType is required") DigitalAssetType assetType,
		String filename,
		String contentType) {
}
