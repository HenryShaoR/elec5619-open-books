package elec5619_lab07_group02.bookStore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.dto.request.CommentRequest;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.Comment;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.repository.CommentRepository;
import elec5619_lab07_group02.bookStore.repository.UserBookshelfRepository;
import elec5619_lab07_group02.bookStore.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

	@Mock
	private CommentRepository commentRepository;

	@Mock
	private BookEditionRepository bookEditionRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private UserBookshelfRepository userBookshelfRepository;

	private CommentService commentService;

	private BookEdition edition;
	private User user;

	@BeforeEach
	void setUp() {
		commentService = new CommentService(commentRepository, bookEditionRepository, userRepository, userBookshelfRepository);

		edition = new BookEdition("Effective Java");
		ReflectionTestUtils.setField(edition, "id", 100L);

		user = new User("reader@example.com", "hash", "salt", "reader");
		ReflectionTestUtils.setField(user, "id", 1L);

		org.mockito.Mockito.lenient().when(userBookshelfRepository.existsByUserIdAndEditionId(any(), any())).thenReturn(true);
	}

	@Test
	void getCommentsByEditionReturnsRepositoryResults() {
		Comment c1 = new Comment(edition, user, 5, "Great!");
		when(commentRepository.findByEditionIdOrderByCreatedAtDesc(100L)).thenReturn(List.of(c1));

		List<Comment> results = commentService.getCommentsByEdition(100L);

		assertThat(results).containsExactly(c1);
		verify(commentRepository).findByEditionIdOrderByCreatedAtDesc(100L);
	}

	@Test
	void addOrUpdateCommentCreatesNewCommentWhenNoneExists() {
		CommentRequest request = new CommentRequest(5, "Loved it!");
		when(bookEditionRepository.findById(100L)).thenReturn(Optional.of(edition));
		when(userRepository.findById(1L)).thenReturn(Optional.of(user));
		when(commentRepository.findByEditionIdAndUserId(100L, 1L)).thenReturn(Optional.empty());
		when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> inv.getArgument(0));

		Comment saved = new Comment(edition, user, 5, "Loved it!");
		when(commentRepository.findByEditionIdOrderByCreatedAtDesc(100L)).thenReturn(List.of(saved));

		Comment result = commentService.addOrUpdateComment(100L, 1L, request);

		assertThat(result.getRating()).isEqualTo(5);
		assertThat(result.getCommentText()).isEqualTo("Loved it!");
		assertThat(edition.getRating()).isEqualByComparingTo("5.0");
		assertThat(edition.getRatingNumber()).isEqualTo(1);
		verify(bookEditionRepository).save(edition);
	}

	@Test
	void addOrUpdateCommentUpdatesExistingComment() {
		Comment existing = new Comment(edition, user, 3, "Okay");
		CommentRequest request = new CommentRequest(4, "Better upon re-reading");

		when(bookEditionRepository.findById(100L)).thenReturn(Optional.of(edition));
		when(userRepository.findById(1L)).thenReturn(Optional.of(user));
		when(commentRepository.findByEditionIdAndUserId(100L, 1L)).thenReturn(Optional.of(existing));
		when(commentRepository.save(existing)).thenReturn(existing);

		when(commentRepository.findByEditionIdOrderByCreatedAtDesc(100L)).thenReturn(List.of(existing));

		Comment result = commentService.addOrUpdateComment(100L, 1L, request);

		assertThat(result.getRating()).isEqualTo(4);
		assertThat(result.getCommentText()).isEqualTo("Better upon re-reading");
		assertThat(edition.getRating()).isEqualByComparingTo("4.0");
		assertThat(edition.getRatingNumber()).isEqualTo(1);
		verify(bookEditionRepository).save(edition);
	}

	@Test
	void addOrUpdateCommentThrowsWhenEditionNotFound() {
		CommentRequest request = new CommentRequest(5, "Nice");
		when(bookEditionRepository.findById(999L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> commentService.addOrUpdateComment(999L, 1L, request))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Book not found");

		verify(commentRepository, never()).save(any());
	}

	@Test
	void addOrUpdateCommentThrowsWhenUserNotFound() {
		CommentRequest request = new CommentRequest(5, "Nice");
		when(bookEditionRepository.findById(100L)).thenReturn(Optional.of(edition));
		when(userRepository.findById(999L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> commentService.addOrUpdateComment(100L, 999L, request))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("User not found");

		verify(commentRepository, never()).save(any());
	}

	@Test
	void addOrUpdateCommentThrowsWhenNotOrdered() {
		CommentRequest request = new CommentRequest(5, "Nice");
		when(bookEditionRepository.findById(100L)).thenReturn(Optional.of(edition));
		when(userRepository.findById(1L)).thenReturn(Optional.of(user));
		when(userBookshelfRepository.existsByUserIdAndEditionId(1L, 100L)).thenReturn(false);

		assertThatThrownBy(() -> commentService.addOrUpdateComment(100L, 1L, request))
				.isInstanceOf(SecurityException.class)
				.hasMessage("You can only review books you have purchased or borrowed");

		verify(commentRepository, never()).save(any());
	}

	@Test
	void deleteCommentSucceedsWhenUserIsOwner() {
		Comment comment = new Comment(edition, user, 5, "My comment");
		ReflectionTestUtils.setField(comment, "id", 50L);

		when(commentRepository.findById(50L)).thenReturn(Optional.of(comment));
		when(bookEditionRepository.findById(100L)).thenReturn(Optional.of(edition));
		when(commentRepository.findByEditionIdOrderByCreatedAtDesc(100L)).thenReturn(List.of());

		commentService.deleteComment(50L, 1L);

		verify(commentRepository).delete(comment);
		verify(commentRepository).flush();
		assertThat(edition.getRating()).isNull();
		assertThat(edition.getRatingNumber()).isEqualTo(0);
		verify(bookEditionRepository).save(edition);
	}

	@Test
	void deleteCommentThrowsSecurityExceptionWhenUserIsNotOwner() {
		Comment comment = new Comment(edition, user, 5, "My comment");
		ReflectionTestUtils.setField(comment, "id", 50L);

		when(commentRepository.findById(50L)).thenReturn(Optional.of(comment));

		assertThatThrownBy(() -> commentService.deleteComment(50L, 999L))
				.isInstanceOf(SecurityException.class)
				.hasMessage("You can only delete your own comment");

		verify(commentRepository, never()).delete(any());
	}

	@Test
	void deleteCommentThrowsWhenCommentNotFound() {
		when(commentRepository.findById(999L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> commentService.deleteComment(999L, 1L))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Comment not found");

		verify(commentRepository, never()).delete(any());
	}
}
