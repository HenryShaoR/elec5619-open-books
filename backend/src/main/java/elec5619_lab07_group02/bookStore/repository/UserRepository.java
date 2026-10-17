package elec5619_lab07_group02.bookStore.repository;

import java.util.Optional;

import elec5619_lab07_group02.bookStore.model.User;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {
	@org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT u FROM User u WHERE u.id = :id")
	Optional<User> findByIdForUpdate(@Param("id") Long id);

	/**
	 * Case-insensitive lookup, matching the ux_users_email_lower index.
	 *
	 * <p>Written as lower(email) rather than a derived findByEmail so the
	 * functional index is actually used and Alice@x.com resolves the same
	 * account as alice@x.com.
	 */
	@Query("SELECT u FROM User u WHERE lower(u.email) = lower(:email)")
	Optional<User> findByEmailIgnoringCase(@Param("email") String email);

	@Query("SELECT count(u) > 0 FROM User u WHERE lower(u.email) = lower(:email)")
	boolean existsByEmailIgnoringCase(@Param("email") String email);

	Optional<User> findFirstByRole(User.Role role);
}
