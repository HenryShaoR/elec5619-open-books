package elec5619_lab07_group02.bookStore.model;

import java.time.Instant;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** An account row. Mapped to the {@code users} table in V1__auth_schema.sql. */
@Entity
@Table(name = "users")
public class User {

	public enum Role {
		USER, ADMIN
	}

	public enum Status {
		ACTIVE, SUSPENDED, DELETED
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 320)
	private String email;

	/** sha256(salt || password), 64 hex chars. Null for OAuth-only accounts. */
	@Column(name = "password_hash", length = 64)
	private String passwordHash;

	/** 16 random bytes as 32 hex chars. Null for OAuth-only accounts. */
	@Column(name = "password_salt", length = 32)
	private String passwordSalt;

	@Column(nullable = false, length = 100)
	private String username;

	@Column(name = "avatar_url", length = 500)
	private String avatarUrl;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private Role role = Role.USER;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private Status status = Status.ACTIVE;

	@Column(name = "last_login_at")
	private Instant lastLoginAt;

	/** Filled by the column DEFAULT, then read back so responses carry it. */
	@Generated(event = EventType.INSERT)
	@Column(name = "created_at", insertable = false, updatable = false)
	private Instant createdAt;

	protected User() {
		// required by JPA
	}

	public User(String email, String passwordHash, String passwordSalt, String username) {
		this.email = email;
		this.passwordHash = passwordHash;
		this.passwordSalt = passwordSalt;
		this.username = username;
	}

	public Long getId() {
		return id;
	}

	public String getEmail() {
		return email;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public String getPasswordSalt() {
		return passwordSalt;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getAvatarUrl() {
		return avatarUrl;
	}

	public Role getRole() {
		return role;
	}

	public Status getStatus() {
		return status;
	}

	public Instant getLastLoginAt() {
		return lastLoginAt;
	}

	/**
	 * Replaces the stored password.
	 *
	 * <p>Hash and salt move together on purpose: a salt left over from the
	 * previous password would make the new hash unverifiable, so there is no
	 * setter for either one on its own.
	 */
	public void changePassword(String passwordHash, String passwordSalt) {
		this.passwordHash = passwordHash;
		this.passwordSalt = passwordSalt;
	}

	/** Stamped by LoginService once credentials check out. */
	public void markLoggedInAt(Instant instant) {
		this.lastLoginAt = instant;
	}

	public void suspend() {
		this.status = Status.SUSPENDED;
	}

	public void activate() {
		this.status = Status.ACTIVE;
	}

	public void delete() {
		this.status = Status.DELETED;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
