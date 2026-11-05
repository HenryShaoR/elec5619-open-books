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
    elec5619_lab07_group02.bookStore.sell.SellerPaymentProcessor sellerPayments = mock(elec5619_lab07_group02.bookStore.sell.SellerPaymentProcessor.class);
    elec5619_lab07_group02.bookStore.sell.SellerConnectService connect = mock(elec5619_lab07_group02.bookStore.sell.SellerConnectService.class);
    MockMvc mvc;
    @BeforeEach void setup() {
        mvc = MockMvcBuilders.standaloneSetup(new TicketController(tickets), new AdminTicketController(tickets,access,sellerPayments), new SellController(sell), new elec5619_lab07_group02.bookStore.sell.SellerConnectController(connect))
            .setControllerAdvice(new AuthExceptionHandler(),new TicketExceptionHandler(),new elec5619_lab07_group02.bookStore.sell.SellExceptionHandler()).build();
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
    @Test void signedInUsersCanListReadEditSubmitAndCancelTheirOwnTickets() throws Exception {
        mvc.perform(get("/api/tickets").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE,7L)).andExpect(status().isOk());
        mvc.perform(get("/api/tickets/11").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE,7L)).andExpect(status().isOk());
        mvc.perform(put("/api/tickets/11").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE,7L)
            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":2,\"subject\":\"Updated\"}"))
            .andExpect(status().isOk());
        mvc.perform(post("/api/tickets/11/submit").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE,7L)
            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":2}"))
            .andExpect(status().isOk());
        mvc.perform(post("/api/tickets/11/cancel").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE,7L)
            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":2}"))
            .andExpect(status().isOk());
        verify(tickets).mine(7L);
        verify(tickets).get(7L,11L);
        verify(tickets).edit(eq(7L),eq(11L),argThat(body -> body.version()==2 && body.subject().equals("Updated")));
        verify(tickets).submit(7L,11L,2L);
        verify(tickets).cancel(7L,11L,2L);
    }
    @Test void adminsCanListReadPreviewAndResolveWithoutStartingSellerPayments() throws Exception {
        var admin = mock(User.class);
        when(access.require(any())).thenReturn(admin);
        var resolved = mock(TicketResponse.class);
        when(resolved.type()).thenReturn(Ticket.Type.GENERAL);
        when(tickets.resolve(eq(11L),eq(admin),any())).thenReturn(resolved);
        mvc.perform(get("/api/admin/tickets?type=GENERAL&state=OPEN")).andExpect(status().isOk());
        mvc.perform(get("/api/admin/tickets/11")).andExpect(status().isOk());
        mvc.perform(post("/api/admin/tickets/11/preview")).andExpect(status().isOk());
        mvc.perform(post("/api/admin/tickets/11/resolve").contentType(MediaType.APPLICATION_JSON)
            .content("{\"version\":2,\"resolution\":\"RESOLVED\"}"))
            .andExpect(status().isOk());
        verify(tickets).adminList(Ticket.Type.GENERAL,Ticket.State.OPEN);
        verify(tickets).adminGet(11L);
        verify(tickets).preview(11L);
        verifyNoInteractions(sellerPayments);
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
    @Test void sellerTransferIsStartedImmediatelyAfterSuccessfulApproval() throws Exception {
        var admin = mock(User.class);
        var result = mock(TicketResponse.class);
        when(access.require(any())).thenReturn(admin);
        when(result.type()).thenReturn(Ticket.Type.SELL);
        when(result.resolution()).thenReturn(Ticket.Resolution.APPROVED);
        when(tickets.resolve(eq(1L),eq(admin),any())).thenReturn(result);
        when(tickets.adminGet(1)).thenReturn(result);
        mvc.perform(post("/api/admin/tickets/1/resolve").contentType(MediaType.APPLICATION_JSON)
            .content("{\"version\":1,\"resolution\":\"APPROVED\",\"copy\":{\"isNew\":false,\"buyPrice\":25,\"rentPrice\":3,\"amount\":1}}"))
            .andExpect(status().isOk());
        var ordered = inOrder(tickets,sellerPayments);
        ordered.verify(tickets).resolve(eq(1L),eq(admin),any());
        ordered.verify(sellerPayments).payNow(1);
        ordered.verify(tickets).adminGet(1);
    }
    @Test void sellerAccountSetupRequiresSessionAndCannotAcceptAnotherAccountId() throws Exception {
        mvc.perform(get("/api/sell/payout-account")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/sell/payout-account/onboarding")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/sell/payout-account/onboarding").requestAttr(SessionInterceptor.USER_ID_ATTRIBUTE,7L)
            .contentType(MediaType.APPLICATION_JSON).content("{\"userId\":99,\"accountId\":\"acct_other\"}"))
            .andExpect(status().isOk());
        verify(connect).onboarding(7);
        verifyNoMoreInteractions(connect);
    }

}
