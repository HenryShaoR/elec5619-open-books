package elec5619_lab07_group02.bookStore.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.dto.response.UserResponse;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.security.AdminAccess;
import elec5619_lab07_group02.bookStore.service.UserAdminService;
import jakarta.servlet.http.HttpServletRequest;

/** Admin console: the accounts screen. */
@RestController
@RequestMapping("/api/admin/users")
public class UserAdminController {

	private final UserAdminService userAdminService;
	private final AdminAccess adminAccess;

	public UserAdminController(UserAdminService userAdminService, AdminAccess adminAccess) {
		this.userAdminService = userAdminService;
		this.adminAccess = adminAccess;
	}

	@GetMapping
	public ResponseEntity<List<UserResponse>> list(HttpServletRequest request) {
		adminAccess.require(request);

		return ResponseEntity.ok(userAdminService.list().stream().map(UserResponse::from).toList());
	}

	@PostMapping("/{id}/suspend")
	public ResponseEntity<UserResponse> suspend(@PathVariable long id, HttpServletRequest request) {
		User admin = adminAccess.require(request);

		return ResponseEntity.ok(UserResponse.from(userAdminService.suspend(id, admin)));
	}

	@PostMapping("/{id}/activate")
	public ResponseEntity<UserResponse> activate(@PathVariable long id, HttpServletRequest request) {
		User admin = adminAccess.require(request);

		return ResponseEntity.ok(UserResponse.from(userAdminService.activate(id, admin)));
	}
}
