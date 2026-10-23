package elec5619_lab07_group02.bookStore.model;

import java.time.Instant;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * TOTP two-factor authentication record for a user, mapped to {@code user_totp}.
 */
@Entity
@Table(name = "user_totp")
public class UserTotp {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id", nullable = false, unique = true)
	private User user;

	@Column(nullable = false, length = 128)
	private String secret;

	@Column(name = "recovery_key_hash", nullable = false, length = 128)
	private String recoveryKeyHash;

	@Column(name = "recovery_key_salt", nullable = false, length = 64)
	private String recoveryKeySalt;

	@Column(name = "last_verified_step", nullable = false)
	private long lastVerifiedStep = 0L;

	@Column(nullable = false)
	private boolean enabled = false;

	@Generated(event = EventType.INSERT)
	@Column(name = "created_at", insertable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt = Instant.now();

	protected UserTotp() {
		// required by JPA
	}

	public UserTotp(User user, String secret, String recoveryKeyHash, String recoveryKeySalt) {
		this.user = user;
		this.secret = secret;
		this.recoveryKeyHash = recoveryKeyHash;
		this.recoveryKeySalt = recoveryKeySalt;
		this.enabled = false;
		this.lastVerifiedStep = 0L;
		this.updatedAt = Instant.now();
	}

	public Long getId() {
		return id;
	}

	public User getUser() {
		return user;
	}

	public String getSecret() {
		return secret;
	}

	public String getRecoveryKeyHash() {
		return recoveryKeyHash;
	}

	public String getRecoveryKeySalt() {
		return recoveryKeySalt;
	}

	public long getLastVerifiedStep() {
		return lastVerifiedStep;
	}

	public void setLastVerifiedStep(long lastVerifiedStep) {
		this.lastVerifiedStep = lastVerifiedStep;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void updateSetup(String secret, String recoveryKeyHash, String recoveryKeySalt) {
		this.secret = secret;
		this.recoveryKeyHash = recoveryKeyHash;
		this.recoveryKeySalt = recoveryKeySalt;
		this.enabled = false;
		this.lastVerifiedStep = 0L;
		this.updatedAt = Instant.now();
	}

	public void enable(long step) {
		this.enabled = true;
		this.lastVerifiedStep = step;
		this.updatedAt = Instant.now();
	}

	public void disable() {
		this.enabled = false;
		this.updatedAt = Instant.now();
	}
}

