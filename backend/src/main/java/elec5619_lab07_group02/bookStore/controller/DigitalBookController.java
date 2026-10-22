package elec5619_lab07_group02.bookStore.controller;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import elec5619_lab07_group02.bookStore.dto.request.ReadingProgressRequest;
import elec5619_lab07_group02.bookStore.dto.response.ReadingProgressResponse;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.UserDigitalLicense;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.repository.UserDigitalLicenseRepository;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import elec5619_lab07_group02.bookStore.service.S3StorageService;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/ebooks")
public class DigitalBookController {

    private final UserDigitalLicenseRepository licenses;
    private final BookEditionRepository editions;
    private final S3StorageService s3StorageService;

    public DigitalBookController(
            UserDigitalLicenseRepository licenses,
            BookEditionRepository editions,
            S3StorageService s3StorageService) {
        this.licenses = licenses;
        this.editions = editions;
        this.s3StorageService = s3StorageService;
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

    @GetMapping("/{editionId}/content")
    public ResponseEntity<byte[]> getEbookContent(
            @PathVariable Long editionId,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        boolean owned = licenses.existsByUserIdAndEditionIdAndStatus(
                userId, editionId, UserDigitalLicense.STATUS_ACTIVE);
        if (!owned) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        Optional<BookEdition> editionOpt = editions.findById(editionId);
        if (editionOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        BookEdition edition = editionOpt.get();
        if (!"EBOOK".equalsIgnoreCase(edition.getBookType()) || edition.getUrl() == null || edition.getUrl().isBlank()) {
            return ResponseEntity.notFound().build();
        }

        Optional<S3StorageService.StoredObject> stored = s3StorageService.getObject(edition.getUrl());
        if (stored.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        byte[] bytes = stored.get().bytes();
        String contentType = stored.get().contentType();
        if (contentType == null || contentType.isBlank() || "image/jpeg".equalsIgnoreCase(contentType)) {
            contentType = "application/epub+zip";
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"book.epub\"")
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=3600")
                .body(bytes);
    }

    @GetMapping("/{editionId}/progress")
    public ResponseEntity<ReadingProgressResponse> getProgress(
            @PathVariable Long editionId,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        Optional<UserDigitalLicense> licenseOpt = licenses.findByUserIdAndEditionIdAndStatus(
                userId, editionId, UserDigitalLicense.STATUS_ACTIVE);
        if (licenseOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        UserDigitalLicense license = licenseOpt.get();
        return ResponseEntity.ok(new ReadingProgressResponse(license.getLastLocation(), license.getLastReadAt()));
    }

    @PutMapping("/{editionId}/progress")
    public ResponseEntity<Void> updateProgress(
            @PathVariable Long editionId,
            @RequestBody ReadingProgressRequest body,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(SessionInterceptor.USER_ID_ATTRIBUTE);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        Optional<UserDigitalLicense> licenseOpt = licenses.findByUserIdAndEditionIdAndStatus(
                userId, editionId, UserDigitalLicense.STATUS_ACTIVE);
        if (licenseOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        UserDigitalLicense license = licenseOpt.get();
        license.setLastLocation(body != null ? body.location() : null);
        license.setLastReadAt(Instant.now());
        licenses.save(license);

        return ResponseEntity.noContent().build();
    }
}
