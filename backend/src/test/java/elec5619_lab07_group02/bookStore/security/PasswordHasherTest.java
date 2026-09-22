package elec5619_lab07_group02.bookStore.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordHasherTest {

	private final PasswordHasher hasher = new PasswordHasher();

	@Test
	void producesSha256SizedHashAndSalt() {
		PasswordHasher.Hashed hashed = hasher.hash("correct horse battery staple");

		assertThat(hashed.hash()).hasSize(64).matches("[0-9a-f]+");
		assertThat(hashed.salt()).hasSize(32).matches("[0-9a-f]+");
	}

	@Test
	void saltsEachPasswordSeparately() {
		// Without a per-password salt these would be identical, and one
		// cracked password would expose every account sharing it.
		PasswordHasher.Hashed first = hasher.hash("same-password");
		PasswordHasher.Hashed second = hasher.hash("same-password");

		assertThat(first.salt()).isNotEqualTo(second.salt());
		assertThat(first.hash()).isNotEqualTo(second.hash());
	}

	@Test
	void acceptsTheOriginalPassword() {
		PasswordHasher.Hashed hashed = hasher.hash("s3cret-passphrase");

		assertThat(hasher.matches("s3cret-passphrase", hashed.hash(), hashed.salt())).isTrue();
	}

	@Test
	void rejectsWrongPasswordAndTamperedSalt() {
		PasswordHasher.Hashed hashed = hasher.hash("s3cret-passphrase");

		assertThat(hasher.matches("wrong-passphrase", hashed.hash(), hashed.salt())).isFalse();
		assertThat(hasher.matches("s3cret-passphrase", hashed.hash(), "00".repeat(16))).isFalse();
	}

	@Test
	void treatsMissingCredentialsAsNoMatch() {
		// OAuth-only accounts have null hash and salt; those columns are
		// nullable, so this must not throw.
		assertThat(hasher.matches("anything", null, null)).isFalse();
		assertThat(hasher.matches(null, "abc", "def")).isFalse();
		assertThat(hasher.matches("anything", "abc", null)).isFalse();
	}
}
