package elec5619_lab07_group02.bookStore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.dto.response.UserResponse;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.security.AdminAccess;
import elec5619_lab07_group02.bookStore.service.UserAdminService;
import jakarta.servlet.http.HttpServletRequest;

class UserAdminControllerTest {

	private UserAdminService userAdminService;
	private AdminAccess adminAccess;
	private UserAdminController controller;
	private HttpServletRequest request;
	private User admin;

	@BeforeEach
	void setUp() {
		userAdminService = mock(UserAdminService.class);
		adminAccess = mock(AdminAccess.class);
		request = mock(HttpServletRequest.class);
		controller = new UserAdminController(userAdminService, adminAccess);

		admin = new User("admin@test.com", "hash", "salt", "Admin");
		ReflectionTestUtils.setField(admin, "id", 1L);
		ReflectionTestUtils.setField(admin, "role", User.Role.ADMIN);
		when(adminAccess.require(request)).thenReturn(admin);
	}

	@Test
	void listReturnsMappedUsers() {
		User user1 = new User("user1@test.com", "hash", "salt", "User1");
		ReflectionTestUtils.setField(user1, "id", 2L);
		when(userAdminService.list()).thenReturn(List.of(user1));

		ResponseEntity<List<UserResponse>> response = controller.list(request);

		verify(adminAccess).require(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody()).hasSize(1);
		assertThat(response.getBody().get(0).email()).isEqualTo("user1@test.com");
	}

	@Test
	void suspendDelegatesToService() {
		User suspendedUser = new User("user2@test.com", "hash", "salt", "User2");
		ReflectionTestUtils.setField(suspendedUser, "id", 3L);
		ReflectionTestUtils.setField(suspendedUser, "status", User.Status.SUSPENDED);
		when(userAdminService.suspend(3L, admin)).thenReturn(suspendedUser);

		ResponseEntity<UserResponse> response = controller.suspend(3L, request);

		verify(adminAccess).require(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody().status()).isEqualTo("SUSPENDED");
	}

	@Test
	void activateDelegatesToService() {
		User activeUser = new User("user3@test.com", "hash", "salt", "User3");
		ReflectionTestUtils.setField(activeUser, "id", 4L);
		ReflectionTestUtils.setField(activeUser, "status", User.Status.ACTIVE);
		when(userAdminService.activate(4L, admin)).thenReturn(activeUser);

		ResponseEntity<UserResponse> response = controller.activate(4L, request);

		verify(adminAccess).require(request);
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody().status()).isEqualTo("ACTIVE");
	}
}
