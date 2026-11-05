package elec5619_lab07_group02.bookStore.sell;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.core.MethodParameter;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;
import elec5619_lab07_group02.bookStore.exception.BookAdminException;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.model.BookCopy;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;

class SellControllersTest {
    private MockHttpServletRequest session() {
        var request = new MockHttpServletRequest();
        request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 7L);
        return request;
    }

    @Test
    void sellerRoutesUseSessionIdentity() {
        SellService service = mock(SellService.class);
        SellController controller = new SellController(service);
        when(service.mine(7L)).thenReturn(List.of());
        assertThat(controller.mine(session())).isEmpty();
        controller.lookup("9780441172719", session());
        assertThat(controller.withdraw(11L, session()).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(service).lookup(7L, "9780441172719");
        verify(service).mine(7L);
        verify(service).withdraw(7L, 11L);
    }

    @Test
    void sellerRoutesRejectMissingSession() {
        SellService service = mock(SellService.class);
        var controller = new SellController(service);
        assertThatThrownBy(() -> controller.mine(new MockHttpServletRequest())).isInstanceOf(LoginException.class);
        assertThatThrownBy(() -> controller.lookup("isbn", new MockHttpServletRequest())).isInstanceOf(LoginException.class);
        assertThatThrownBy(() -> controller.withdraw(11L, new MockHttpServletRequest())).isInstanceOf(LoginException.class);
        verifyNoInteractions(service);
    }

    @Test
    void publicCatalogueMapsAvailableCopiesWithoutSellerAccountData() {
        var listings = mock(SellListingRepository.class);
        var edition = new BookEdition("Dune");
        var copy = new BookCopy(edition, null, false, BigDecimal.TEN, null);
        when(listings.findAvailableByEditionId(11L)).thenReturn(List.of(copy));
        var controller = new SellCatalogueController(listings);
        assertThat(controller.listings(11L)).containsExactly(SellListingResponse.from(copy));
        when(listings.findAvailableByEditionId(12L)).thenReturn(List.of());
        assertThat(controller.listings(12L)).isEmpty();
    }

    @Test
    void payoutStatusUsesSignedInSeller() {
        var connect = mock(SellerConnectService.class);
        var expected = new SellerConnectService.Status(true, true, false);
        when(connect.status(7L)).thenReturn(expected);
        assertThat(new SellerConnectController(connect).status(session())).isEqualTo(expected);
        verify(connect).status(7L);
    }

    @Test
    void domainErrorsKeepTheirStatusesAndMessages() {
        var handler = new SellExceptionHandler();
        var missingBook = SellException.bookNotFound();
        assertThat(handler.handleSell(missingBook).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(handler.handleSell(missingBook).getBody()).containsEntry("message", missingBook.getMessage());
        assertThat(handler.handleSell(SellException.listingNotFound()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        var catalogue = BookAdminException.notFound();
        assertThat(handler.handleCatalogue(catalogue).getStatusCode()).isEqualTo(catalogue.getStatus());
        var login = LoginException.notSignedIn();
        assertThat(handler.handleLogin(login).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(handler.handleStatus(new ResponseStatusException(HttpStatus.BAD_GATEWAY)).getBody())
                .containsEntry("message", "Seller operation failed.");
        assertThat(handler.handleStatus(new ResponseStatusException(HttpStatus.CONFLICT, "Already withdrawn")).getBody())
                .containsEntry("message", "Already withdrawn");
    }

    @Test
    void validationErrorsShowFirstFieldOrFallbackMessage() {
        var handler = new SellExceptionHandler();
        var binding = new BeanPropertyBindingResult(new Object(), "listing");
        var parameter = mock(MethodParameter.class);
        var failure = new MethodArgumentNotValidException(parameter, binding);
        assertThat(handler.handleInvalidBody(failure).getBody()).containsEntry("message", "Please check the listing details.");
        binding.addError(new FieldError("listing", "price", "must be positive"));
        assertThat(handler.handleInvalidBody(failure).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(handler.handleInvalidBody(failure).getBody()).containsEntry("message", "price: must be positive");
    }
}
