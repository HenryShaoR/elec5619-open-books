package elec5619_lab07_group02.bookStore.service;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.request.CommentRequest;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.Comment;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.repository.CommentRepository;
import elec5619_lab07_group02.bookStore.repository.UserBookshelfRepository;
import elec5619_lab07_group02.bookStore.repository.UserRepository;

@Service
public class CommentService {
    private final CommentRepository commentRepository;
    private final BookEditionRepository bookEditionRepository;
    private final UserRepository userRepository;
    private final UserBookshelfRepository userBookshelfRepository;

    public CommentService(
            CommentRepository commentRepository,
            BookEditionRepository bookEditionRepository,
            UserRepository userRepository) {
        this(commentRepository, bookEditionRepository, userRepository, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public CommentService(
            CommentRepository commentRepository,
            BookEditionRepository bookEditionRepository,
            UserRepository userRepository,
            UserBookshelfRepository userBookshelfRepository) {
        this.commentRepository = commentRepository;
        this.bookEditionRepository = bookEditionRepository;
        this.userRepository = userRepository;
        this.userBookshelfRepository = userBookshelfRepository;
    }

    @Transactional(readOnly = true)
    public List<Comment> getCommentsByEdition(Long editionId) {
        return commentRepository.findByEditionIdOrderByCreatedAtDesc(editionId);
    }

    @Transactional(readOnly = true)
    public Page<Comment> getCommentsByEdition(Long editionId, Pageable pageable) {
        return commentRepository.findByEditionId(editionId, pageable);
    }

    @Transactional
    public Comment addOrUpdateComment(Long editionId, Long userId, CommentRequest request) {
        BookEdition edition = bookEditionRepository.findById(editionId)
                .orElseThrow(() -> new IllegalArgumentException("Book not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (userBookshelfRepository != null && !userBookshelfRepository.existsByUserIdAndEditionId(userId, editionId)) {
            throw new SecurityException("You can only review books you have purchased or borrowed");
        }

        Comment comment = commentRepository.findByEditionIdAndUserId(editionId, userId)
                .orElse(new Comment(edition, user, request.rating(), request.text()));
        
        comment.setRating(request.rating());
        comment.setCommentText(request.text());

        Comment saved = commentRepository.save(comment);
        updateBookRating(editionId);
        return saved;
    }

    @Transactional
    public void deleteComment(Long commentId, Long userId) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new IllegalArgumentException("Comment not found"));
        if (!comment.getUser().getId().equals(userId)) {
            throw new SecurityException("You can only delete your own comment");
        }
        Long editionId = comment.getEdition().getId();
        commentRepository.delete(comment);
        commentRepository.flush();
        updateBookRating(editionId);
    }

    private void updateBookRating(Long editionId) {
        List<Comment> comments = commentRepository.findByEditionIdOrderByCreatedAtDesc(editionId);
        BookEdition edition = bookEditionRepository.findById(editionId).orElse(null);
        if (edition == null) return;

        if (comments.isEmpty()) {
            edition.setRating(null);
            edition.setRatingNumber(0);
        } else {
            double avg = comments.stream()
                    .mapToInt(Comment::getRating)
                    .average()
                    .orElse(0.0);
            java.math.BigDecimal rounded = java.math.BigDecimal.valueOf(avg).setScale(1, java.math.RoundingMode.HALF_UP);
            edition.setRating(rounded);
            edition.setRatingNumber(comments.size());
        }
        bookEditionRepository.save(edition);
    }
}
