package elec5619_lab07_group02.bookStore.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import elec5619_lab07_group02.bookStore.model.UserDigitalLicense;

public interface UserDigitalLicenseRepository extends JpaRepository<UserDigitalLicense, Long> {

    boolean existsByUserIdAndEditionIdAndStatus(Long userId, Long editionId, String status);

    List<UserDigitalLicense> findByUserIdAndStatus(Long userId, String status);

    Optional<UserDigitalLicense> findByUserIdAndEditionId(Long userId, Long editionId);

    Optional<UserDigitalLicense> findByUserIdAndEditionIdAndStatus(Long userId, Long editionId, String status);

    List<UserDigitalLicense> findByOrderId(Long orderId);
}
