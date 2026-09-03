package elec5619_lab07_group02.bookStore.dto.response;

import java.time.Instant;

import elec5619_lab07_group02.bookStore.model.User;

/**
 * The account as returned to the client.
 *
 * <p>Deliberately omits password_hash and password_salt: the entity must never
 * be serialised straight onto the wire.
 */
public record UserResponse(
		Long id, String email, String username, String role, String status, Instant createdAt) {

	public static UserResponse from(User user) {
		return new UserResponse(
				user.getId(),
				user.getEmail(),
				user.getUsername(),
				user.getRole().name(),
				user.getStatus().name(),
				user.getCreatedAt());
	}
}
