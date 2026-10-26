package elec5619_lab07_group02.bookStore.ticket;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.*;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import elec5619_lab07_group02.bookStore.controller.AuthExceptionHandler;
import elec5619_lab07_group02.bookStore.exception.LoginException;
import elec5619_lab07_group02.bookStore.model.User;
import elec5619_lab07_group02.bookStore.security.AdminAccess;
import elec5619_lab07_group02.bookStore.security.SessionInterceptor;
import elec5619_lab07_group02.bookStore.sell.SellController;
import elec5619_lab07_group02.bookStore.sell.SellService;

class TicketControllerTest {
    TicketService tickets = mock(TicketService.class);
    AdminAccess access = mock(AdminAccess.class);
    SellService sell = mock(SellService.class);
    MockMvc mvc;
    @BeforeEach void setup() {
        mvc = MockMvcBuilders.standaloneSetup(new TicketController(tickets), new AdminTicketController(tickets,access), new SellController(sell))
            .setControllerAdvice(new AuthExceptionHandler(),new TicketExceptionHandler()).build();
    }
    @Test void signedOutUsersCannotReadOrSubmitTickets() throws Exception {
        mvc.perform(get("/api/tickets")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/tickets/1")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/tickets").contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"GENERAL\",\"subject\":\"Help\",\"description\":\"Question\"}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/tickets/1/submit").contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}"))
            .andExpect(status().isUnauthorized());
        verifyNoInteractions(tickets);
    }
    @Test void requesterIsTakenFromSessionAndNeverFromPayload() throws Exception {
        mvc.perform(post("/api/tickets").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE,7L)
            .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"GENERAL\",\"subject\":\"Help\",\"description\":\"Question\",\"requesterId\":99}"))
            .andExpect(status().isCreated());
        verify(tickets).create(eq(7L),any());
    }
    @Test void everyAdminRouteRequiresAnActiveAdmin() throws Exception {
        when(access.require(any())).thenThrow(LoginException.adminOnly());
        mvc.perform(get("/api/admin/tickets?type=RETURN&state=OPEN")).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/tickets/1")).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/tickets/1/preview")).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/tickets/1/resolve").contentType(MediaType.APPLICATION_JSON)
            .content("{\"version\":1,\"resolution\":\"APPROVED\",\"refundAmount\":10}"))
            .andExpect(status().isForbidden());
        verifyNoInteractions(tickets);
    }
    @Test void versionAndTypeAreRequiredAndFieldLimitsAreValidated() throws Exception {
        mvc.perform(post("/api/tickets").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE,1L).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
        mvc.perform(put("/api/tickets/1").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE,1L).contentType(MediaType.APPLICATION_JSON).content("{\"subject\":\"Help\"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/tickets").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE,1L).contentType(MediaType.APPLICATION_JSON)
            .content("{\"type\":\"GENERAL\",\"subject\":\"" + "x".repeat(201) + "\"}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(tickets);
    }
    @Test void staleDecisionReturnsAnActionableConflict() throws Exception {
        var admin = mock(User.class);
        when(access.require(any())).thenReturn(admin);
        when(tickets.resolve(eq(1L),eq(admin),any())).thenThrow(TicketErrors.conflict("This ticket has changed. Refresh it before continuing."));
        mvc.perform(post("/api/admin/tickets/1/resolve").contentType(MediaType.APPLICATION_JSON).content("{\"version\":1,\"resolution\":\"APPROVED\",\"refundAmount\":10}"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("This ticket has changed. Refresh it before continuing."));
    }
    @Test void removedEndpointsCannotBypassTicketApproval() throws Exception {
        mvc.perform(post("/api/sell/listings").contentType(MediaType.APPLICATION_JSON).content("{\"isbn\":\"9780441172719\",\"price\":10}"))
            .andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/api/admin/orders/1/returns").contentType(MediaType.APPLICATION_JSON).content("{\"bookCopyIds\":[1]}"))
            .andExpect(status().isNotFound());
        verifyNoInteractions(sell,tickets);
    }
}
