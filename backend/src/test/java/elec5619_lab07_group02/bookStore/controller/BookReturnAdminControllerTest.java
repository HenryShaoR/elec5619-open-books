package elec5619_lab07_group02.bookStore.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import elec5619_lab07_group02.bookStore.dto.response.BookReturnResponse;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.security.AdminAccess;
import elec5619_lab07_group02.bookStore.service.BookReturnService;

class BookReturnAdminControllerTest {
    private final BookReturnService returns = mock(BookReturnService.class);
    private final AdminAccess access = mock(AdminAccess.class);
    private MockMvc mvc;

    @BeforeEach void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new BookReturnAdminController(returns, access))
                .setControllerAdvice(new AuthExceptionHandler()).build();
    }

    @Test void signedOutCallerCannotPreviewOrConfirmOrReadReturns() throws Exception {
        when(access.require(any())).thenThrow(LoginException.notSignedIn());
        mvc.perform(post("/api/admin/orders/1/returns/preview").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookCopyIds\":[10]}")) .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/orders/1/returns").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookCopyIds\":[10],\"expectedRefundAmount\":22}")) .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/orders/1/returns")).andExpect(status().isUnauthorized());
        verifyNoInteractions(returns);
    }

    @Test void nonAdminCannotIssueRefunds() throws Exception {
        when(access.require(any())).thenThrow(LoginException.adminOnly());
        mvc.perform(post("/api/admin/orders/1/returns").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookCopyIds\":[10],\"expectedRefundAmount\":22}")) .andExpect(status().isForbidden());
        verifyNoInteractions(returns);
    }

    @Test void confirmationUsesSignedInAdministratorAndReturnsQueueState() throws Exception {
        var admin = new User("admin@test.com", "hash", "salt", "Admin");
        ReflectionTestUtils.setField(admin, "id", 3L);
        when(access.require(any())).thenReturn(admin);
        when(returns.confirm(eq(1L), eq(3L), any())).thenReturn(
                new BookReturnResponse(1, Instant.now(), new BigDecimal("22.00"), List.of()));
        mvc.perform(post("/api/admin/orders/1/returns").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookCopyIds\":[10],\"expectedRefundAmount\":22}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalRefundAmount").value(22));
        verify(returns).confirm(eq(1L), eq(3L), any());
    }

    @Test void staleQuoteReturnsUsefulConflictMessage() throws Exception {
        var admin = new User("admin@test.com", "hash", "salt", "Admin");
        ReflectionTestUtils.setField(admin, "id", 3L);
        when(access.require(any())).thenReturn(admin);
        when(returns.confirm(eq(1L), eq(3L), any())).thenThrow(new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "The refund amount has changed."));
        mvc.perform(post("/api/admin/orders/1/returns").contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookCopyIds\":[10],\"expectedRefundAmount\":22}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("The refund amount has changed."));
    }
}
