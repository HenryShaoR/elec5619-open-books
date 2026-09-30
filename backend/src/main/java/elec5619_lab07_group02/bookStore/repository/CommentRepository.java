package elec5619_lab07_group02.bookStore.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import elec5619_lab07_group02.bookStore.model.Comment;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    @EntityGraph(attributePaths = {"user"})
    List<Comment> findByEditionIdOrderByCreatedAtDesc(Long editionId);
    Optional<Comment> findByEditionIdAndUserId(Long editionId, Long userId);
}
