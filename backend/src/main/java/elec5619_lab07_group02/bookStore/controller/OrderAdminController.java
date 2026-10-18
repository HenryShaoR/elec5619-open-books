package elec5619_lab07_group02.bookStore.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.dto.response.PurchaseOrderResponse;
import elec5619_lab07_group02.bookStore.security.AdminAccess;
import elec5619_lab07_group02.bookStore.service.PurchaseService;
import jakarta.servlet.http.HttpServletRequest;

/** Read-only order lookup for admin return and refund workflows. */
@RestController
@RequestMapping("/api/admin/orders")
public class OrderAdminController {
    private final PurchaseService purchases;
    private final AdminAccess adminAccess;

    public OrderAdminController(PurchaseService purchases, AdminAccess adminAccess) {
        this.purchases = purchases;
        this.adminAccess = adminAccess;
    }

    @GetMapping("/{id}")
    public ResponseEntity<PurchaseOrderResponse> findById(
            @PathVariable long id, HttpServletRequest request) {
        adminAccess.require(request);
        if (id <= 0) return ResponseEntity.badRequest().build();
        return purchases.findOrderById(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
