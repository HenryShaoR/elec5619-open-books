package elec5619_lab07_group02.bookStore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.dto.request.ReadingProgressRequest;
import elec5619_lab07_group02.bookStore.dto.response.ReadingProgressResponse;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.model.UserDigitalLicense;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;
import elec5619_lab07_group02.bookStore.repository.UserDigitalLicenseRepository;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import elec5619_lab07_group02.bookStore.service.S3StorageService;

class DigitalBookControllerTest {

    private UserDigitalLicenseRepository licenseRepo;
    private BookEditionRepository editionRepo;
    private S3StorageService s3StorageService;
    private DigitalBookController controller;

    @BeforeEach
    void setUp() {
        licenseRepo = mock(UserDigitalLicenseRepository.class);
        editionRepo = mock(BookEditionRepository.class);
        s3StorageService = mock(S3StorageService.class);
        controller = new DigitalBookController(licenseRepo, editionRepo, s3StorageService);
    }

    @Test
    void listEntitlementsReturnsUnauthorizedWhenNotLoggedIn() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        ResponseEntity<List<Long>> response = controller.listEntitlements(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void listEntitlementsReturnsOwnedEditionIds() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 10L);

        User user = new User("reader@example.com", "hash", "salt", "reader");
        BookEdition ed1 = new BookEdition("EBook 1");
        ReflectionTestUtils.setField(ed1, "id", 101L);
        BookEdition ed2 = new BookEdition("EBook 2");
        ReflectionTestUtils.setField(ed2, "id", 102L);

        UserDigitalLicense lic1 = new UserDigitalLicense(user, ed1, 1L, "EBOOK");
        UserDigitalLicense lic2 = new UserDigitalLicense(user, ed2, 2L, "EBOOK");

        when(licenseRepo.findByUserIdAndStatus(10L, UserDigitalLicense.STATUS_ACTIVE))
                .thenReturn(List.of(lic1, lic2));

        ResponseEntity<List<Long>> response = controller.listEntitlements(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(101L, 102L);
    }

    @Test
    void checkEntitlementReturnsFalseWhenAnonymous() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        ResponseEntity<Map<String, Boolean>> response = controller.checkEntitlement(101L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("owned", false);
    }

    @Test
    void checkEntitlementReturnsTrueWhenUserOwnsActiveLicense() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 10L);

        when(licenseRepo.existsByUserIdAndEditionIdAndStatus(10L, 101L, UserDigitalLicense.STATUS_ACTIVE))
                .thenReturn(true);

        ResponseEntity<Map<String, Boolean>> response = controller.checkEntitlement(101L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("owned", true);
    }

    @Test
    void checkEntitlementReturnsFalseWhenUserDoesNotOwnLicense() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 10L);

        when(licenseRepo.existsByUserIdAndEditionIdAndStatus(10L, 101L, UserDigitalLicense.STATUS_ACTIVE))
                .thenReturn(false);

        ResponseEntity<Map<String, Boolean>> response = controller.checkEntitlement(101L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("owned", false);
    }

    @Test
    void getEbookContentReturnsForbiddenWhenNotOwned() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 10L);

        when(licenseRepo.existsByUserIdAndEditionIdAndStatus(10L, 101L, UserDigitalLicense.STATUS_ACTIVE))
                .thenReturn(false);

        ResponseEntity<Map<String, String>> response = controller.getEbookContent(101L, request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void getEbookContentReturnsPresignedUrlWhenAuthorized() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 10L);

        when(licenseRepo.existsByUserIdAndEditionIdAndStatus(10L, 101L, UserDigitalLicense.STATUS_ACTIVE))
                .thenReturn(true);

        BookEdition edition = new BookEdition("Test eBook");
        edition.setBookType("EBOOK");
        edition.setUrl("ebooks/test.epub");
        when(editionRepo.findById(101L)).thenReturn(Optional.of(edition));

        when(s3StorageService.generatePresignedGetUrl("ebooks/test.epub", java.time.Duration.ofMinutes(15), "book.epub"))
                .thenReturn(Optional.of("https://s3.example.com/ebooks/test.epub?sig=xyz"));

        ResponseEntity<Map<String, String>> response = controller.getEbookContent(101L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("url", "https://s3.example.com/ebooks/test.epub?sig=xyz");
        assertThat(response.getHeaders().getCacheControl()).contains("private");
    }

    @Test
    void getAudiobookContentReturnsPresignedUrlWithExtendedDurationWhenAuthorized() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 10L);

        when(licenseRepo.existsByUserIdAndEditionIdAndStatus(10L, 202L, UserDigitalLicense.STATUS_ACTIVE))
                .thenReturn(true);

        BookEdition edition = new BookEdition("Test Audiobook");
        edition.setBookType("AUDIOBOOK");
        edition.setUrl("audiobooks/audio.mp3");
        when(editionRepo.findById(202L)).thenReturn(Optional.of(edition));

        when(s3StorageService.generatePresignedGetUrl("audiobooks/audio.mp3", java.time.Duration.ofHours(4), "audiobook.mp3"))
                .thenReturn(Optional.of("https://s3.example.com/audiobooks/audio.mp3?sig=stream123"));

        ResponseEntity<Map<String, String>> response = controller.getContent(202L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("url", "https://s3.example.com/audiobooks/audio.mp3?sig=stream123");
        assertThat(response.getHeaders().getCacheControl()).contains("private");
    }

    @Test
    void getAudiobookContentPreservesM4bExtension() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 10L);

        when(licenseRepo.existsByUserIdAndEditionIdAndStatus(10L, 203L, UserDigitalLicense.STATUS_ACTIVE))
                .thenReturn(true);

        BookEdition edition = new BookEdition("Test M4B Audiobook");
        edition.setBookType("AUDIOBOOK");
        edition.setUrl("audiobooks/audio.m4b");
        when(editionRepo.findById(203L)).thenReturn(Optional.of(edition));

        when(s3StorageService.generatePresignedGetUrl("audiobooks/audio.m4b", java.time.Duration.ofHours(4), "audiobook.m4b"))
                .thenReturn(Optional.of("https://s3.example.com/audiobooks/audio.m4b?sig=stream456"));

        ResponseEntity<Map<String, String>> response = controller.getContent(203L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("url", "https://s3.example.com/audiobooks/audio.m4b?sig=stream456");
    }

    @Test
    void getProgressReturnsSavedLocation() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 10L);

        User user = new User("reader@example.com", "hash", "salt", "reader");
        BookEdition edition = new BookEdition("Test eBook");
        UserDigitalLicense license = new UserDigitalLicense(user, edition, 1L, "EBOOK");
        license.setLastLocation("epubcfi(/6/4[chap01]!/4/2)");
        license.setLastReadAt(Instant.now());

        when(licenseRepo.findByUserIdAndEditionIdAndStatus(10L, 101L, UserDigitalLicense.STATUS_ACTIVE))
                .thenReturn(Optional.of(license));

        ResponseEntity<ReadingProgressResponse> response = controller.getProgress(101L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().location()).isEqualTo("epubcfi(/6/4[chap01]!/4/2)");
    }

    @Test
    void updateProgressSavesLocation() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 10L);

        User user = new User("reader@example.com", "hash", "salt", "reader");
        BookEdition edition = new BookEdition("Test eBook");
        UserDigitalLicense license = new UserDigitalLicense(user, edition, 1L, "EBOOK");

        when(licenseRepo.findByUserIdAndEditionIdAndStatus(10L, 101L, UserDigitalLicense.STATUS_ACTIVE))
                .thenReturn(Optional.of(license));

        ResponseEntity<Void> response = controller.updateProgress(
                101L,
                new ReadingProgressRequest("epubcfi(/6/6[chap02]!/4/2)"),
                request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(license.getLastLocation()).isEqualTo("epubcfi(/6/6[chap02]!/4/2)");
        assertThat(license.getLastReadAt()).isNotNull();
        verify(licenseRepo).save(license);
    }
}
