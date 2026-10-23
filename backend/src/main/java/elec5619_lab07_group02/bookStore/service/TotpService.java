package elec5619_lab07_group02.bookStore.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.OptionalLong;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.samstevens.totp.code.CodeGenerator;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.secret.SecretGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import dev.samstevens.totp.time.TimeProvider;
import elec5619_lab07_group02.bookStore.dto.request.TotpDisableRequest;
import elec5619_lab07_group02.bookStore.dto.response.TotpSetupResponse;
import elec5619_lab07_group02.bookStore.dto.response.TotpStatusResponse;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.exception.TotpException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.model.UserTotp;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import elec5619_lab07_group02.bookStore.repository.UserTotpRepository;
import elec5619_lab07_group02.bookStore.security.PasswordHasher;

/**
 * Manages TOTP two-factor authentication setup, verification, and recovery/disable
 * using {@code dev.samstevens.totp}.
 */
@Service
public class TotpService {

	private static final String ISSUER = "OpenBooks";
	private static final String RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
	private static final SecureRandom RANDOM = new SecureRandom();

	private final UserRepository users;
	private final UserTotpRepository userTotps;
	private final PasswordHasher passwordHasher;
	private final SecretGenerator secretGenerator;
	private final CodeGenerator codeGenerator;
	private final TimeProvider timeProvider;

	@Autowired
	public TotpService(UserRepository users, UserTotpRepository userTotps, PasswordHasher passwordHasher) {
		this(
				users,
				userTotps,
				passwordHasher,
				new DefaultSecretGenerator(),
				new DefaultCodeGenerator(HashingAlgorithm.SHA1, 6),
				new SystemTimeProvider());
	}

	public TotpService(
			UserRepository users,
			UserTotpRepository userTotps,
			PasswordHasher passwordHasher,
			SecretGenerator secretGenerator,
			CodeGenerator codeGenerator,
			TimeProvider timeProvider) {
		this.users = users;
		this.userTotps = userTotps;
		this.passwordHasher = passwordHasher;
		this.secretGenerator = secretGenerator;
		this.codeGenerator = codeGenerator;
		this.timeProvider = timeProvider;
	}

	@Transactional(readOnly = true)
	public TotpStatusResponse getStatus(long userId) {
		return userTotps.findByUserId(userId)
				.map(totp -> new TotpStatusResponse(totp.isEnabled(), totp.getUpdatedAt()))
				.orElseGet(() -> new TotpStatusResponse(false, null));
	}

	@Transactional
	public TotpSetupResponse setup(long userId) {
		User user = users.findById(userId).orElseThrow(LoginException::notSignedIn);

		UserTotp existing = userTotps.findByUserId(userId).orElse(null);
		if (existing != null && existing.isEnabled()) {
			throw TotpException.alreadyEnabled();
		}

		String secret = secretGenerator.generate();
		String rawRecoveryKey = generateRecoveryKey();
		PasswordHasher.Hashed hashed = passwordHasher.hash(normalizeRecoveryKey(rawRecoveryKey));

		QrData qrData = new QrData.Builder()
				.label(user.getEmail())
				.secret(secret)
				.issuer(ISSUER)
				.algorithm(HashingAlgorithm.SHA1)
				.digits(6)
				.period(30)
				.build();

		if (existing != null) {
			existing.updateSetup(secret, hashed.hash(), hashed.salt());
		} else {
			userTotps.save(new UserTotp(user, secret, hashed.hash(), hashed.salt()));
		}

		return new TotpSetupResponse(secret, qrData.getUri(), rawRecoveryKey);
	}

	@Transactional
	public TotpStatusResponse verifyAndEnable(long userId, String code) {
		UserTotp totp = userTotps.findByUserId(userId).orElseThrow(TotpException::notSetup);

		OptionalLong step = verifyCode(totp.getSecret(), code, totp.getLastVerifiedStep());
		if (step.isEmpty()) {
			throw TotpException.invalidCode();
		}

		totp.enable(step.getAsLong());
		return new TotpStatusResponse(true, totp.getUpdatedAt());
	}

	@Transactional
	public TotpStatusResponse disable(long userId, TotpDisableRequest request) {
		UserTotp totp = userTotps.findByUserId(userId).orElseThrow(TotpException::notSetup);

		boolean authorized = false;
		if (request != null) {
			if (request.recoveryKey() != null && !request.recoveryKey().isBlank()) {
				authorized = matchesRecoveryKey(
						totp.getRecoveryKeyHash(), totp.getRecoveryKeySalt(), request.recoveryKey());
			} else if (request.code() != null && !request.code().isBlank()) {
				OptionalLong step = verifyCode(totp.getSecret(), request.code(), totp.getLastVerifiedStep());
				authorized = step.isPresent();
			}
		}

		if (!authorized) {
			throw TotpException.invalidRecoveryOrCode();
		}

		totp.disable();
		return new TotpStatusResponse(false, totp.getUpdatedAt());
	}

	/**
	 * Validates a 6-digit TOTP code against the secret and enforces anti-replay:
	 * the matching time step must be strictly greater than {@code lastVerifiedStep}.
	 */
	public OptionalLong verifyCode(String secret, String code, long lastVerifiedStep) {
		if (secret == null || code == null) {
			return OptionalLong.empty();
		}
		String trimmed = code.trim();
		if (trimmed.isEmpty()) {
			return OptionalLong.empty();
		}
		long currentBucket = Math.floorDiv(timeProvider.getTime(), 30L);
		for (int offset = -1; offset <= 1; offset++) {
			long bucket = currentBucket + offset;
			try {
				String generated = codeGenerator.generate(secret, bucket);
				if (MessageDigest.isEqual(
						trimmed.getBytes(StandardCharsets.UTF_8),
						generated.getBytes(StandardCharsets.UTF_8))) {
					if (bucket > lastVerifiedStep) {
						return OptionalLong.of(bucket);
					}
					// Found matching code, but it was already used in this or a later window (replay).
					return OptionalLong.empty();
				}
			} catch (Exception e) {
				// ignore and try other offsets
			}
		}
		return OptionalLong.empty();
	}

	public boolean isValidCode(String secret, String code) {
		return verifyCode(secret, code, Long.MIN_VALUE).isPresent();
	}

	public boolean matchesRecoveryKey(String storedHash, String storedSalt, String providedRawKey) {
		if (storedHash == null || storedSalt == null || providedRawKey == null) {
			return false;
		}
		String normalized = normalizeRecoveryKey(providedRawKey);
		if (normalized.isEmpty()) {
			return false;
		}
		return passwordHasher.matches(normalized, storedHash, storedSalt);
	}

	private static String normalizeRecoveryKey(String key) {
		return key.replace("-", "").replace(" ", "").trim().toUpperCase();
	}

	private static String generateRecoveryKey() {
		StringBuilder sb = new StringBuilder(19);
		for (int group = 0; group < 4; group++) {
			if (group > 0) {
				sb.append('-');
			}
			for (int i = 0; i < 4; i++) {
				int idx = RANDOM.nextInt(RECOVERY_ALPHABET.length());
				sb.append(RECOVERY_ALPHABET.charAt(idx));
			}
		}
		return sb.toString();
	}
}


