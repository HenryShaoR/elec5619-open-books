package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import dev.samstevens.totp.code.CodeGenerator;
import dev.samstevens.totp.secret.SecretGenerator;
import dev.samstevens.totp.time.TimeProvider;
import elec5619_lab07_group02.bookStore.dto.request.TotpDisableRequest;
import elec5619_lab07_group02.bookStore.dto.response.TotpSetupResponse;
import elec5619_lab07_group02.bookStore.dto.response.TotpStatusResponse;
import elec5619_lab07_group02.bookStore.exception.TotpException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.model.UserTotp;
import elec5619_lab07_group02.bookStore.repository.UserRepository;
import elec5619_lab07_group02.bookStore.repository.UserTotpRepository;
import elec5619_lab07_group02.bookStore.security.PasswordHasher;

@ExtendWith(MockitoExtension.class)
class TotpServiceTest {

	private final PasswordHasher passwordHasher = new PasswordHasher();

	@Mock
	private UserRepository users;

	@Mock
	private UserTotpRepository userTotps;

	@Mock
	private SecretGenerator secretGenerator;

	@Mock
	private CodeGenerator codeGenerator;

	private long testTime = 1700000000L;
	private final TimeProvider timeProvider = () -> testTime;

	private TotpService service;

	@BeforeEach
	void setUp() {
		service = new TotpService(users, userTotps, passwordHasher, secretGenerator, codeGenerator, timeProvider);
	}

	private static User account() {
		User user = new User("alice@example.test", "hash", "salt", "Alice");
		ReflectionTestUtils.setField(user, "id", 7L);
		return user;
	}

	private UserTotp createTotp(User user, String secret, String recoveryKey) {
		PasswordHasher.Hashed hashed = passwordHasher.hash(recoveryKey.replace("-", "").toUpperCase());
		return new UserTotp(user, secret, hashed.hash(), hashed.salt());
	}

	@Test
	void returnsDisabledStatusWhenNoTotpRecordExists() {
		when(userTotps.findByUserId(7L)).thenReturn(Optional.empty());

		TotpStatusResponse status = service.getStatus(7L);

		assertThat(status.enabled()).isFalse();
		assertThat(status.updatedAt()).isNull();
	}

	@Test
	void setupGeneratesSecretQrUrlAndHashedRecoveryKey() {
		User user = account();
		when(users.findById(7L)).thenReturn(Optional.of(user));
		when(userTotps.findByUserId(7L)).thenReturn(Optional.empty());
		when(secretGenerator.generate()).thenReturn("JBSWY3DPEHPK3PXP");

		TotpSetupResponse setup = service.setup(7L);

		assertThat(setup.secret()).isEqualTo("JBSWY3DPEHPK3PXP");
		assertThat(setup.otpauthUrl())
				.startsWith("otpauth://totp/")
				.contains("secret=JBSWY3DPEHPK3PXP")
				.contains("issuer=OpenBooks");
		assertThat(setup.recoveryKey()).hasSize(19);
		verify(userTotps).save(any(UserTotp.class));
	}

	@Test
	void setupRejectsWhenAlreadyEnabled() {
		User user = account();
		UserTotp totp = createTotp(user, "JBSWY3DPEHPK3PXP", "ABCD-EFGH-JKLM-NPQR");
		totp.enable(100L);

		when(users.findById(7L)).thenReturn(Optional.of(user));
		when(userTotps.findByUserId(7L)).thenReturn(Optional.of(totp));

		assertThatThrownBy(() -> service.setup(7L))
				.isInstanceOf(TotpException.class)
				.extracting(e -> ((TotpException) e).getStatus())
				.isEqualTo(HttpStatus.CONFLICT);
	}

	@Test
	void verifyAndEnableActivatesTotpWhenCodeMatchesAndUpdatesStep() throws Exception {
		User user = account();
		UserTotp totp = createTotp(user, "JBSWY3DPEHPK3PXP", "ABCD-EFGH-JKLM-NPQR");
		when(userTotps.findByUserId(7L)).thenReturn(Optional.of(totp));

		long currentBucket = Math.floorDiv(testTime, 30L);
		when(codeGenerator.generate("JBSWY3DPEHPK3PXP", currentBucket)).thenReturn("123456");

		TotpStatusResponse status = service.verifyAndEnable(7L, " 123456 ");

		assertThat(status.enabled()).isTrue();
		assertThat(totp.isEnabled()).isTrue();
		assertThat(totp.getLastVerifiedStep()).isEqualTo(currentBucket);
	}

	@Test
	void verifyAndEnableRejectsReplayedCode() throws Exception {
		User user = account();
		UserTotp totp = createTotp(user, "JBSWY3DPEHPK3PXP", "ABCD-EFGH-JKLM-NPQR");
		long currentBucket = Math.floorDiv(testTime, 30L);
		totp.enable(currentBucket); // already verified for this bucket

		when(userTotps.findByUserId(7L)).thenReturn(Optional.of(totp));
		when(codeGenerator.generate("JBSWY3DPEHPK3PXP", currentBucket)).thenReturn("123456");

		assertThatThrownBy(() -> service.verifyAndEnable(7L, "123456"))
				.isInstanceOf(TotpException.class)
				.extracting(e -> ((TotpException) e).getStatus())
				.isEqualTo(HttpStatus.BAD_REQUEST);
	}

	@Test
	void verifyAndEnableRejectsInvalidCode() throws Exception {
		User user = account();
		UserTotp totp = createTotp(user, "JBSWY3DPEHPK3PXP", "ABCD-EFGH-JKLM-NPQR");
		when(userTotps.findByUserId(7L)).thenReturn(Optional.of(totp));

		long currentBucket = Math.floorDiv(testTime, 30L);
		when(codeGenerator.generate("JBSWY3DPEHPK3PXP", currentBucket)).thenReturn("999999");
		when(codeGenerator.generate("JBSWY3DPEHPK3PXP", currentBucket - 1)).thenReturn("888888");
		when(codeGenerator.generate("JBSWY3DPEHPK3PXP", currentBucket + 1)).thenReturn("777777");

		assertThatThrownBy(() -> service.verifyAndEnable(7L, "000000"))
				.isInstanceOf(TotpException.class)
				.extracting(e -> ((TotpException) e).getStatus())
				.isEqualTo(HttpStatus.BAD_REQUEST);
	}

	@Test
	void disableWithRecoveryKeyDeactivatesTotp() {
		User user = account();
		UserTotp totp = createTotp(user, "JBSWY3DPEHPK3PXP", "ABCD-EFGH-JKLM-NPQR");
		totp.enable(100L);
		when(userTotps.findByUserId(7L)).thenReturn(Optional.of(totp));

		TotpStatusResponse status = service.disable(7L, new TotpDisableRequest("abcd-efgh-jklm-npqr", null));

		assertThat(status.enabled()).isFalse();
		assertThat(totp.isEnabled()).isFalse();
	}

	@Test
	void disableWithValidCodeDeactivatesTotp() throws Exception {
		User user = account();
		UserTotp totp = createTotp(user, "JBSWY3DPEHPK3PXP", "ABCD-EFGH-JKLM-NPQR");
		totp.enable(100L);
		when(userTotps.findByUserId(7L)).thenReturn(Optional.of(totp));

		long currentBucket = Math.floorDiv(testTime, 30L);
		when(codeGenerator.generate("JBSWY3DPEHPK3PXP", currentBucket)).thenReturn("654321");

		TotpStatusResponse status = service.disable(7L, new TotpDisableRequest(null, "654321"));

		assertThat(status.enabled()).isFalse();
		assertThat(totp.isEnabled()).isFalse();
	}

	@Test
	void disableRejectsWrongRecoveryKey() {
		User user = account();
		UserTotp totp = createTotp(user, "JBSWY3DPEHPK3PXP", "ABCD-EFGH-JKLM-NPQR");
		totp.enable(100L);
		when(userTotps.findByUserId(7L)).thenReturn(Optional.of(totp));

		assertThatThrownBy(() -> service.disable(7L, new TotpDisableRequest("WRONG-KEY", null)))
				.isInstanceOf(TotpException.class)
				.extracting(e -> ((TotpException) e).getStatus())
				.isEqualTo(HttpStatus.BAD_REQUEST);
	}
}

