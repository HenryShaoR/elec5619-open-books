package elec5619_lab07_group02.bookStore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.dto.request.CommentRequest;
import elec5619_lab07_group02.bookStore.dto.response.CommentResponse;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.Comment;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import elec5619_lab07_group02.bookStore.service.CommentService;

class CommentControllerTest {

	private CommentService commentService;
	private CommentController controller;

	private BookEdition edition;
	private User user;

	@BeforeEach
	void setUp() {
		commentService = mock(CommentService.class);
		controller = new CommentController(commentService);

		edition = new BookEdition("Test Book");
		ReflectionTestUtils.setField(edition, "id", 10L);

		user = new User("user@test.com", "h", "s", "tester");
		ReflectionTestUtils.setField(user, "id", 1L);
	}

	@Test
	void getCommentsReturnsListOfResponses() {
		Comment comment = new Comment(edition, user, 5, "Awesome book!");
		ReflectionTestUtils.setField(comment, "id", 100L);
		ReflectionTestUtils.setField(comment, "createdAt", Instant.parse("2026-09-24T10:00:00Z"));

		when(commentService.getCommentsByEdition(10L)).thenReturn(List.of(comment));

		ResponseEntity<List<CommentResponse>> response = controller.getComments(10L);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).hasSize(1);
		CommentResponse dto = response.getBody().get(0);
		assertThat(dto.id()).isEqualTo(100L);
		assertThat(dto.userId()).isEqualTo(1L);
		assertThat(dto.userName()).isEqualTo("tester");
		assertThat(dto.rating()).isEqualTo(5);
		assertThat(dto.text()).isEqualTo("Awesome book!");
	}

	@Test
	void addCommentReturnsUnauthorizedWhenNoSession() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		CommentRequest body = new CommentRequest(5, "Great");

		ResponseEntity<CommentResponse> response = controller.addComment(10L, body, request);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void addCommentReturnsOkWhenAuthenticated() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 1L);

		Comment comment = new Comment(edition, user, 4, "Good read");
		ReflectionTestUtils.setField(comment, "id", 101L);

		CommentRequest body = new CommentRequest(4, "Good read");
		when(commentService.addOrUpdateComment(eq(10L), eq(1L), any(CommentRequest.class)))
				.thenReturn(comment);

		ResponseEntity<CommentResponse> response = controller.addComment(10L, body, request);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).isNotNull();
		assertThat(response.getBody().rating()).isEqualTo(4);
		assertThat(response.getBody().text()).isEqualTo("Good read");
	}

	@Test
	void addCommentReturnsForbiddenWhenUserHasNotOrdered() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 1L);

		CommentRequest body = new CommentRequest(4, "Good read");
		doThrow(new SecurityException("You can only review books you have purchased or borrowed"))
				.when(commentService).addOrUpdateComment(eq(10L), eq(1L), any(CommentRequest.class));

		ResponseEntity<CommentResponse> response = controller.addComment(10L, body, request);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
	}

	@Test
	void deleteCommentReturnsUnauthorizedWhenNoSession() {
		MockHttpServletRequest request = new MockHttpServletRequest();

		ResponseEntity<Void> response = controller.deleteComment(10L, 100L, request);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void deleteCommentReturnsNoContentWhenSuccessful() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 1L);

		ResponseEntity<Void> response = controller.deleteComment(10L, 100L, request);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
		verify(commentService).deleteComment(100L, 1L);
	}

	@Test
	void deleteCommentReturnsNotFoundWhenCommentDoesNotExist() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 1L);

		doThrow(new IllegalArgumentException("Comment not found"))
				.when(commentService).deleteComment(999L, 1L);

		ResponseEntity<Void> response = controller.deleteComment(10L, 999L, request);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
	}

	@Test
	void deleteCommentReturnsForbiddenWhenUserIsNotOwner() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 2L);

		doThrow(new SecurityException("You can only delete your own comment"))
				.when(commentService).deleteComment(100L, 2L);

		ResponseEntity<Void> response = controller.deleteComment(10L, 100L, request);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
	}
}
