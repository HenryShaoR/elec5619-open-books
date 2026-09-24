package elec5619_lab07_group02.bookStore.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.dto.request.CommentRequest;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.Comment;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.repository.CommentRepository;
import elec5619_lab07_group02.bookStore.repository.UserRepository;

@Service
public class CommentService {
    private final CommentRepository commentRepository;
    private final BookEditionRepository bookEditionRepository;
    private final UserRepository userRepository;

    public CommentService(CommentRepository commentRepository, BookEditionRepository bookEditionRepository, UserRepository userRepository) {
        this.commentRepository = commentRepository;
        this.bookEditionRepository = bookEditionRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<Comment> getCommentsByEdition(Long editionId) {
        return commentRepository.findByEditionIdOrderByCreatedAtDesc(editionId);
    }

    @Transactional
    public Comment addOrUpdateComment(Long editionId, Long userId, CommentRequest request) {
        BookEdition edition = bookEditionRepository.findById(editionId)
                .orElseThrow(() -> new IllegalArgumentException("Book not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        Comment comment = commentRepository.findByEditionIdAndUserId(editionId, userId)
                .orElse(new Comment(edition, user, request.rating(), request.text()));
        
        comment.setRating(request.rating());
        comment.setCommentText(request.text());

        return commentRepository.save(comment);
    }
}
