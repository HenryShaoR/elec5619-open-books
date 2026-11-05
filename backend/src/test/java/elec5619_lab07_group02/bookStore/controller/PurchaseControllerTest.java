package elec5619_lab07_group02.bookStore.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import elec5619_lab07_group02.bookStore.dto.response.PurchaseOrderResponse;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import elec5619_lab07_group02.bookStore.service.PurchaseService;

class PurchaseControllerTest {
    @Test
    void signedOutUserCannotReadPurchaseHistory() {
        PurchaseService purchases = mock(PurchaseService.class);
        var response = new PurchaseController(purchases).getPurchaseHistory(new MockHttpServletRequest());
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNull();
        verifyNoInteractions(purchases);
    }

    @Test
    void historyUsesSessionIdentityAndPreservesOrderDetails() {
        PurchaseService purchases = mock(PurchaseService.class);
        var order = new PurchaseOrderResponse(41L, Instant.parse("2026-01-01T00:00:00Z"), BigDecimal.TEN, "PAID", true, List.of());
        when(purchases.getPurchaseOrders(7L)).thenReturn(List.of(order));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(SessionInterceptor.USER_ID_ATTRIBUTE, 7L);
        request.setParameter("userId", "99");
        var response = new PurchaseController(purchases).getPurchaseHistory(request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(order);
        verify(purchases).getPurchaseOrders(7L);
    }
}
