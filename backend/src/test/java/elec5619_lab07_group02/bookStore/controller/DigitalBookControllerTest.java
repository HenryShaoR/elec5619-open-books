package elec5619_lab07_group02.bookStore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.model.UserDigitalLicense;
import elec5619_lab07_group02.bookStore.repository.UserDigitalLicenseRepository;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;

class DigitalBookControllerTest {

    private UserDigitalLicenseRepository licenseRepo;
    private DigitalBookController controller;

    @BeforeEach
    void setUp() {
        licenseRepo = mock(UserDigitalLicenseRepository.class);
        controller = new DigitalBookController(licenseRepo);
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
}
