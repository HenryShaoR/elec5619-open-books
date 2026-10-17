package elec5619_lab07_group02.bookStore.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import elec5619_lab07_group02.bookStore.dto.response.PurchaseHistoryResponse;
import elec5619_lab07_group02.bookStore.dto.response.PurchaseOrderResponse;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.security.AdminAccess;
import elec5619_lab07_group02.bookStore.service.PurchaseService;

class OrderAdminControllerTest {
    private PurchaseService purchases;
    private AdminAccess adminAccess;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        purchases = mock(PurchaseService.class);
        adminAccess = mock(AdminAccess.class);
        mvc = MockMvcBuilders.standaloneSetup(new OrderAdminController(purchases, adminAccess))
                .setControllerAdvice(new AuthExceptionHandler()).build();
    }

    @Test
    void lookupReturnsHistoryCompatibleDetailsForAnyBuyersOrder() throws Exception {
        var date = Instant.parse("2026-10-16T12:00:00Z");
        var book = new PurchaseHistoryResponse("Dune", null, "9780441172719", date,
                new BigDecimal("20.00"), "PAID", "borrow", new BigDecimal("5.00"), 10L, null);
        when(purchases.findOrderById(50L)).thenReturn(Optional.of(new PurchaseOrderResponse(
                50L, date, new BigDecimal("48.19"), "PAID", true, List.of(book, book))));

        mvc.perform(get("/api/admin/orders/50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(50))
                .andExpect(jsonPath("$.totalAmount").value(48.19))
                .andExpect(jsonPath("$.books.length()").value(2))
                .andExpect(jsonPath("$.books[0].isbn13").value("9780441172719"))
                .andExpect(jsonPath("$.books[0].transactionMode").value("borrow"))
                .andExpect(jsonPath("$.books[0].rentPrice").value(5.00));

        verify(adminAccess).require(any());
    }

    @Test
    void missingOrderReturnsNotFound() throws Exception {
        when(purchases.findOrderById(999L)).thenReturn(Optional.empty());

        mvc.perform(get("/api/admin/orders/999")).andExpect(status().isNotFound());
    }

    @Test
    void nonPositiveOrderIdIsRejected() throws Exception {
        mvc.perform(get("/api/admin/orders/0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/orders/-1")).andExpect(status().isBadRequest());

        verifyNoInteractions(purchases);
    }

    @Test
    void signedOutRequestCannotReadOrders() throws Exception {
        when(adminAccess.require(any())).thenThrow(LoginException.notSignedIn());

        mvc.perform(get("/api/admin/orders/50"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("You are not signed in."));

        verifyNoInteractions(purchases);
    }

    @Test
    void nonAdminRequestCannotReadOrders() throws Exception {
        when(adminAccess.require(any())).thenThrow(LoginException.adminOnly());

        mvc.perform(get("/api/admin/orders/50"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(purchases);
    }
}
