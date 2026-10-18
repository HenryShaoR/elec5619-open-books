package elec5619_lab07_group02.bookStore.ebook;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EbookAssetRepository extends JpaRepository<EbookAsset, Long> {
    List<EbookAsset> findByAvailableTrue();
    Optional<EbookAsset> findByEditionIdAndAvailableTrue(Long editionId);
}
