package elec5619_lab07_group02.bookStore.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import elec5619_lab07_group02.bookStore.config.AppProperties;
import elec5619_lab07_group02.bookStore.model.CodePurpose;
import elec5619_lab07_group02.bookStore.util.FakeExpiringStore;

/**
 * Runs against {@link FakeExpiringStore} rather than a Redis on localhost, so
 * the suite needs nothing installed and passes the same everywhere.
 *
 * <p>The TTL is still under test — the fake's clock is what makes "five
 * minutes later" something a test can state exactly.
 */
class VerificationCodeStoreTest {

	private static final Duration TTL = Duration.ofMinutes(5);
	private static final String EMAIL = "alice@example.test";
	private static final CodePurpose PURPOSE = CodePurpose.REGISTRATION;

	private FakeExpiringStore redis;
	private VerificationCodeStore store;

	@BeforeEach
	void setUp() {
		redis = new FakeExpiringStore();
		store = new VerificationCodeStore(
				redis, new AppProperties(null, null, new AppProperties.Verification(TTL, 6), null));
	}

	@Test
	void issuesACodeOfTheConfiguredLength() {
		assertThat(store.issue(PURPOSE, EMAIL)).hasSize(6).containsOnlyDigits();
	}

	@Test
	void acceptsTheIssuedCode() {
		String code = store.issue(PURPOSE, EMAIL);

		assertThat(store.verifyAndConsume(PURPOSE, EMAIL, code)).isTrue();
	}

	@Test
	void rejectsAWrongCode() {
		String code = store.issue(PURPOSE, EMAIL);
		String wrong = code.equals("000000") ? "111111" : "000000";

		assertThat(store.verifyAndConsume(PURPOSE, EMAIL, wrong)).isFalse();
	}

	@Test
	void rejectsAnyCodeWhenNoneWasIssued() {
		assertThat(store.verifyAndConsume(PURPOSE, EMAIL, "123456")).isFalse();
	}

	@Test
	void acceptsACodeOnlyOnce() {
		String code = store.issue(PURPOSE, EMAIL);

		assertThat(store.verifyAndConsume(PURPOSE, EMAIL, code)).isTrue();
		// A code lifted from the inbox must not work a second time.
		assertThat(store.verifyAndConsume(PURPOSE, EMAIL, code)).isFalse();
	}

	@Test
	void leavesNothingBehindOnceConsumed() {
		String code = store.issue(PURPOSE, EMAIL);

		store.verifyAndConsume(PURPOSE, EMAIL, code);

		assertThat(redis.liveKeys()).isEmpty();
	}

	@Test
	void appliesTheConfiguredExpiry() {
		store.issue(PURPOSE, EMAIL);

		assertThat(redis.timeToLive("register:code:" + EMAIL)).hasValue(TTL);
	}

	@Test
	void refusesACodeOlderThanTheTtl() {
		String code = store.issue(PURPOSE, EMAIL);

		redis.advance(TTL.plusSeconds(1));

		assertThat(store.verifyAndConsume(PURPOSE, EMAIL, code)).isFalse();
	}

	@Test
	void stillAcceptsACodeAMomentBeforeItExpires() {
		String code = store.issue(PURPOSE, EMAIL);

		redis.advance(TTL.minusSeconds(1));

		assertThat(store.verifyAndConsume(PURPOSE, EMAIL, code)).isTrue();
	}

	@Test
	void reissuingInvalidatesThePreviousCode() {
		String first = store.issue(PURPOSE, EMAIL);
		String second = store.issue(PURPOSE, EMAIL);

		if (!first.equals(second)) {
			assertThat(store.verifyAndConsume(PURPOSE, EMAIL, first)).isFalse();
		}
		assertThat(store.verifyAndConsume(PURPOSE, EMAIL, second)).isTrue();
	}

	@Test
	void treatsAddressCaseInsensitively() {
		String code = store.issue(PURPOSE, "Alice@Example.Test");

		// Same account, so the code issued for one spelling must verify the other.
		assertThat(store.verifyAndConsume(PURPOSE, "alice@example.test", code)).isTrue();
	}

	@Test
	void discardRemovesAnOutstandingCode() {
		String code = store.issue(PURPOSE, EMAIL);

		store.discard(PURPOSE, EMAIL);

		assertThat(store.verifyAndConsume(PURPOSE, EMAIL, code)).isFalse();
	}
}
