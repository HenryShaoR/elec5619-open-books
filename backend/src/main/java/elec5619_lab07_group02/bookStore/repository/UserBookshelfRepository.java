package elec5619_lab07_group02.bookStore.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import elec5619_lab07_group02.bookStore.model.UserBookshelf;
import elec5619_lab07_group02.bookStore.model.UserBookshelfId;

@Repository
public interface UserBookshelfRepository extends JpaRepository<UserBookshelf, UserBookshelfId> {

    boolean existsById_UserIdAndId_EditionId(Long userId, Long editionId);

    default boolean existsByUserIdAndEditionId(Long userId, Long editionId) {
        return existsById_UserIdAndId_EditionId(userId, editionId);
    }

    @Query("SELECT b.id.editionId FROM UserBookshelf b WHERE b.id.userId = :userId AND b.id.editionId IN :editionIds")
    List<Long> findEditionIdsByUserIdAndEditionIdIn(
            @Param("userId") Long userId,
            @Param("editionIds") Collection<Long> editionIds);

    List<UserBookshelf> findById_UserId(Long userId);
}
