package elec5619_lab07_group02.bookStore.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import elec5619_lab07_group02.bookStore.dto.request.CheckoutRequest;
import elec5619_lab07_group02.bookStore.dto.response.CheckoutResponse;
import elec5619_lab07_group02.bookStore.payments.PaymentService;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;

import static org.assertj.core.api.Assertions.assertThat;

class CheckoutControllerTest {
    private static final String CART = """
            {"items":[{"editionId":11,"isNew":true,"quantity":2,"mode":"BUY","unitPrice":12.50}],"buyerId":99}
            """;
    private PaymentService payments;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        payments = mock(PaymentService.class);
        mvc = MockMvcBuilders.standaloneSetup(new CheckoutController(payments)).build();
    }

    @Test
    void checkoutUsesSessionBuyerAndForwardsCartAndIdempotencyKey() throws Exception {
        when(payments.checkout(eq(7L), any(), eq("cart-123"))).thenReturn(response());

        mvc.perform(post("/api/checkout").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE, 7L)
                .header("Idempotency-Key", "cart-123").contentType(MediaType.APPLICATION_JSON).content(CART))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(41))
                .andExpect(jsonPath("$.checkoutUrl").value("https://checkout.example/session"));

        ArgumentCaptor<CheckoutRequest> request = ArgumentCaptor.forClass(CheckoutRequest.class);
        verify(payments).checkout(eq(7L), request.capture(), eq("cart-123"));
        assertThat(request.getValue().items()).containsExactly(
                new CheckoutRequest.CheckoutItem(11L, true, 2, "BUY", new BigDecimal("12.50")));
    }

    @Test
    void checkoutAllowsAnOmittedIdempotencyKey() throws Exception {
        when(payments.checkout(eq(7L), any(), isNull())).thenReturn(response());

        mvc.perform(post("/api/checkout").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE, 7L)
                .contentType(MediaType.APPLICATION_JSON).content(CART)).andExpect(status().isOk());

        verify(payments).checkout(eq(7L), any(), isNull());
    }

    @ParameterizedTest
    @CsvSource({"POST,/api/checkout", "POST,/api/orders/41/checkout",
            "POST,/api/orders/41/cancel", "GET,/api/orders/41/payment"})
    void signedOutRequestsAreRejectedBeforeCallingPayments(String method, String path) throws Exception {
        var request = "GET".equals(method) ? get(path) : post(path);

        mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(CART))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Sign in to checkout"));

        verifyNoInteractions(payments);
    }

    @Test
    void resumeForwardsSessionBuyerAndOrderId() throws Exception {
        when(payments.resume(7L, 41L)).thenReturn(response());

        mvc.perform(post("/api/orders/41/checkout").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE, 7L))
                .andExpect(status().isOk()).andExpect(jsonPath("$.orderId").value(41));

        verify(payments).resume(7L, 41L);
    }

    @Test
    void cancelForwardsSessionBuyerAndOrderId() throws Exception {
        when(payments.cancel(7L, 41L)).thenReturn(response());

        mvc.perform(post("/api/orders/41/cancel").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE, 7L))
                .andExpect(status().isOk()).andExpect(jsonPath("$.orderId").value(41));

        verify(payments).cancel(7L, 41L);
    }

    @Test
    void statusForwardsSessionBuyerAndReturnsPaymentDetails() throws Exception {
        when(payments.status(7L, 41L)).thenReturn(response());

        mvc.perform(get("/api/orders/41/payment").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE, 7L))
                .andExpect(status().isOk()).andExpect(jsonPath("$.paymentStatus").value("PENDING"))
                .andExpect(jsonPath("$.totalCents").value(2500))
                .andExpect(jsonPath("$.currency").value("aud"));

        verify(payments).status(7L, 41L);
    }

    @ParameterizedTest
    @ValueSource(ints = {403, 404, 409, 503})
    void preservesServiceErrorStatusAndMessage(int code) throws Exception {
        when(payments.resume(7L, 41L))
                .thenThrow(new ResponseStatusException(HttpStatus.valueOf(code), "Cannot resume this order"));

        mvc.perform(post("/api/orders/41/checkout").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE, 7L))
                .andExpect(status().is(code))
                .andExpect(jsonPath("$.message").value("Cannot resume this order"));
    }

    @Test
    void missingServiceErrorReasonUsesDefaultMessage() throws Exception {
        when(payments.status(7L, 41L)).thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY));

        mvc.perform(get("/api/orders/41/payment").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE, 7L))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("Payment request failed"));
    }

    @Test
    void invalidCartReturnsBadRequestWithServiceMessage() throws Exception {
        when(payments.checkout(eq(7L), any(), isNull())).thenThrow(new IllegalArgumentException("Cart is empty"));

        mvc.perform(post("/api/checkout").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE, 7L)
                .contentType(MediaType.APPLICATION_JSON).content("{\"items\":[]}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Cart is empty"));
    }

    @Test
    void malformedJsonIsRejectedBeforeCallingPayments() throws Exception {
        mvc.perform(post("/api/checkout").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE, 7L)
                .contentType(MediaType.APPLICATION_JSON).content("{invalid"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(payments);
    }

    private static CheckoutResponse response() {
        return new CheckoutResponse(41L, new BigDecimal("25.00"), "PENDING", "PENDING",
                "https://checkout.example/session", "aud", 2500, 0, 2500, null, List.of());
    }
}
