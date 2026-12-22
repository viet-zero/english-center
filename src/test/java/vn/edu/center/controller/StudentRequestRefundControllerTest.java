package vn.edu.center.controller;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.edu.center.service.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
class StudentRequestRefundControllerTest {
    StudentRequestService requests;
    CurrentUserService users;
    MockMvc web;
    @BeforeEach void setup(){
        requests=mock(StudentRequestService.class,withSettings().mockMaker("mock-maker-subclass"));
        users=mock(CurrentUserService.class,withSettings().mockMaker("mock-maker-subclass"));
        when(users.employeeId(any())).thenReturn("accountant");
        web=MockMvcBuilders.standaloneSetup(new StudentRequestController(requests,users)).build();
    }
    @Test void missingPaidAcknowledgementCannotRecordRefund() throws Exception {
        web.perform(post("/api/payments/student-refunds/request").principal(()->"accountant")
            .contentType("application/json").content("{\"note\":\"BANK-1\",\"method\":\"BANK_TRANSFER\"}"))
            .andExpect(status().isBadRequest());verifyNoInteractions(requests);
    }
    @Test void falsePaidAcknowledgementCannotRecordRefund() throws Exception {
        web.perform(post("/api/payments/student-refunds/request").principal(()->"accountant")
            .contentType("application/json").content("{\"confirmedPaid\":false,\"note\":\"BANK-1\",\"method\":\"BANK_TRANSFER\"}"))
            .andExpect(status().isBadRequest());verifyNoInteractions(requests);
    }
    @Test void confirmedPaidRefundIsRecordedWithItsEvidence() throws Exception {
        web.perform(post("/api/payments/student-refunds/request").principal(()->"accountant")
            .contentType("application/json").content("{\"confirmedPaid\":true,\"note\":\"BANK-1\",\"method\":\"BANK_TRANSFER\"}"))
            .andExpect(status().isNoContent());verify(requests).refund("request","accountant","BANK-1","BANK_TRANSFER");
    }
}
