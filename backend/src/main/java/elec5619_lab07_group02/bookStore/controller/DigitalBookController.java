package elec5619_lab07_group02.bookStore.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.model.UserDigitalLicense;
import elec5619_lab07_group02.bookStore.repository.UserDigitalLicenseRepository;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/ebooks")
public class DigitalBookController {

    private final UserDigitalLicenseRepository licenses;

    public DigitalBookController(UserDigitalLicenseRepository licenses) {
        this.licenses = licenses;
    }

    @GetMapping("/entitlements")
    public ResponseEntity<List<Long>> listEntitlements(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        List<Long> editionIds = licenses.findByUserIdAndStatus(userId, UserDigitalLicense.STATUS_ACTIVE)
                .stream()
                .map(license -> license.getEdition().getId())
                .toList();

        return ResponseEntity.ok(editionIds);
    }

    @GetMapping("/{editionId}/entitlement")
    public ResponseEntity<Map<String, Boolean>> checkEntitlement(
            @PathVariable Long editionId,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
        if (userId == null) {
            return ResponseEntity.ok(Map.of("owned", false));
        }

        boolean owned = licenses.existsByUserIdAndEditionIdAndStatus(
                userId, editionId, UserDigitalLicense.STATUS_ACTIVE);

        return ResponseEntity.ok(Map.of("owned", owned));
    }
}
