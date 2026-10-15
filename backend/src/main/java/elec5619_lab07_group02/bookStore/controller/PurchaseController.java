package elec5619_lab07_group02.bookStore.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.dto.response.PurchaseOrderResponse;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import elec5619_lab07_group02.bookStore.service.PurchaseService;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/purchases")
public class PurchaseController {

    private final PurchaseService purchaseService;

    public PurchaseController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    @GetMapping("/history")
    public ResponseEntity<List<PurchaseOrderResponse>> getPurchaseHistory(
            HttpServletRequest httpRequest) {

        Long userId = (Long) httpRequest.getAttribute(
                SessionInterceptor.USER_ID_ATTRIBUTE);

        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        List<PurchaseOrderResponse> history =
                purchaseService.getPurchaseOrders(userId);

        return ResponseEntity.ok(history);
    }
}
