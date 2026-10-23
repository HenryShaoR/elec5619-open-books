package elec5619_lab07_group02.bookStore.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import elec5619_lab07_group02.bookStore.model.UserTotp;

public interface UserTotpRepository extends JpaRepository<UserTotp, Long> {

	Optional<UserTotp> findByUserId(Long userId);
}


