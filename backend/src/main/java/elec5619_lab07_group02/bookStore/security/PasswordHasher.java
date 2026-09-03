package elec5619_lab07_group02.bookStore.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

import org.springframework.stereotype.Component;

/**
 * Salted SHA-256 password hashing.
 *
 * <p><strong>Note on the algorithm.</strong> SHA-256 is a fast hash. The salt
 * defeats rainbow tables and stops two identical passwords sharing a digest,
 * but it does nothing to slow an attacker who has the dump and a GPU. A
 * password-specific KDF (BCrypt, Argon2, scrypt) is the right tool because it
 * is deliberately slow. Every call site goes through this class, so swapping
 * the algorithm later means editing this file and re-hashing stored rows —
 * nothing else has to change.
 */
@Component
public class PasswordHasher {

	private static final SecureRandom RANDOM = new SecureRandom();
	private static final HexFormat HEX = HexFormat.of();
	private static final int SALT_BYTES = 16;

	/** A freshly hashed password: 64 hex chars of digest, 32 of salt. */
	public record Hashed(String hash, String salt) {
	}

	/** Hashes {@code rawPassword} under a newly generated random salt. */
	public Hashed hash(String rawPassword) {
		byte[] saltBytes = new byte[SALT_BYTES];
		RANDOM.nextBytes(saltBytes);
		String salt = HEX.formatHex(saltBytes);
		return new Hashed(digest(salt, rawPassword), salt);
	}

	/**
	 * Checks a candidate password against a stored hash and salt.
	 *
	 * <p>Comparison is constant-time: {@code String.equals} short-circuits on
	 * the first differing character, which leaks how much of the digest an
	 * attacker has guessed correctly.
	 */
	public boolean matches(String rawPassword, String storedHash, String storedSalt) {
		if (rawPassword == null || storedHash == null || storedSalt == null) {
			return false;
		}
		return MessageDigest.isEqual(
				digest(storedSalt, rawPassword).getBytes(StandardCharsets.UTF_8),
				storedHash.getBytes(StandardCharsets.UTF_8));
	}

	private static String digest(String salt, String rawPassword) {
		try {
			MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
			return HEX.formatHex(sha256.digest((salt + rawPassword).getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 is required by every JVM", e);
		}
	}
}
