package elec5619_lab07_group02.bookStore.dto.response;

import elec5619_lab07_group02.bookStore.model.Comment;

public record CommentResponse(Long id, String userName, Integer rating, String text, String createdAt) {
    public static CommentResponse from(Comment comment) {
        return new CommentResponse(
            comment.getId(),
            comment.getUser().getUsername(),
            comment.getRating(),
            comment.getCommentText(),
            comment.getCreatedAt() != null ? comment.getCreatedAt().toString() : null
        );
    }
}
