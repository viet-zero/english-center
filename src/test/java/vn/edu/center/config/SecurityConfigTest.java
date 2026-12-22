package vn.edu.center.config;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.TestExecutionListeners.MergeMode;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.context.web.ServletTestExecutionListener;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import vn.edu.center.controller.AuthController;
import vn.edu.center.entity.Account;
import vn.edu.center.repository.AccountRepository;
import vn.edu.center.service.AccountDetailsService;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringJUnitWebConfig(classes = {SecurityConfig.class, AccountDetailsService.class,
        AuthController.class, vn.edu.center.controller.FrontendController.class,
        vn.edu.center.controller.StaffEnrollmentController.class, SecurityConfigTest.WebConfig.class})
@org.springframework.test.context.ActiveProfiles("production")
@TestExecutionListeners(listeners={ServletTestExecutionListener.class,DependencyInjectionTestExecutionListener.class},mergeMode=MergeMode.REPLACE_DEFAULTS)
class SecurityConfigTest {
    @Autowired private WebApplicationContext context;
    @Autowired private AccountRepository accounts;
    @Autowired private PasswordEncoder passwords;
    @Autowired private JdbcTemplate sql;
    @Autowired private vn.edu.center.service.StaffEnrollmentService staff;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(accounts, sql, staff, context.getBean(vn.edu.center.service.LoginAttemptService.class));
        when(context.getBean(vn.edu.center.service.LoginAttemptService.class).succeeded(any())).thenReturn(true);
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", jakarta.servlet.Filter.class))
                .build();
        stubAccount("student", "0900000001", "ACTIVE", "STUDENT");
        stubAccount("cashier", "0900000002", "ACTIVE", "ACCOUNTANT", "TEACHER");
        stubAccount("manager", "0900000004", "ACTIVE", "ADMIN");
        stubAccount("training", "0900000005", "ACTIVE", "TRAINING_STAFF");
        stubAccount("locked", "0900000003", "LOCKED", "STUDENT");
    }

    @Test
    void registrationSchedulePreviewRequiresTrainingRoleAndCsrf() throws Exception {
        String body="{\"studentId\":\"learner\",\"courseId\":\"course\",\"preferredShift\":\"MORNING\",\"preferredDays\":[2,4,6]}";
        when(staff.checkSchedule("learner","course","MORNING",java.util.Set.of(2,4,6)))
                .thenReturn(new vn.edu.center.service.EnrollmentService.ScheduleCheck(List.of(
                    new vn.edu.center.service.EnrollmentService.Conflict("other","Khóa đang học","LH-01",java.time.LocalDate.of(2027,7,6)))));
        for(String username:List.of("student","cashier","manager")) {
            var csrf=token(login(username,"fixture-password",204));
            mvc.perform(post("/api/training/registrations/schedule-check").session(csrf.session())
                    .header(csrf.header(),csrf.value()).contentType("application/json").content(body))
                    .andExpect(status().isForbidden());
        }
        var training=login("training","fixture-password",204);
        mvc.perform(post("/api/training/registrations/schedule-check").session(training)
                .contentType("application/json").content(body)).andExpect(status().isForbidden());
        var csrf=token(training);
        mvc.perform(post("/api/training/registrations/schedule-check").session(csrf.session())
                .header(csrf.header(),csrf.value()).contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.conflicts[0].classCode").value("LH-01"))
                .andExpect(jsonPath("$.conflicts[0].endsOn").value("2027-07-06"));
        verify(staff,times(1)).checkSchedule("learner","course","MORNING",java.util.Set.of(2,4,6));
    }

    @Test
    void registrationSchedulePreviewRejectsMissingDays() throws Exception {
        var csrf=token(login("training","fixture-password",204));
        mvc.perform(post("/api/training/registrations/schedule-check").session(csrf.session())
                .header(csrf.header(),csrf.value()).contentType("application/json")
                .content("{\"studentId\":\"learner\",\"courseId\":\"course\",\"preferredShift\":\"MORNING\",\"preferredDays\":[]}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(staff);
    }

    @Test
    void retiredAcademicDemoEndpointsRejectEvenAuthorizedRolesWithValidCsrf() throws Exception {
        var manager = login("manager", "fixture-password", 204);
        var adminCsrf = token(manager);
        for (String path : List.of("/api/admin/completion-test-mode", "/api/admin/demo", "/api/admin/demo/DATASET")) {
            mvc.perform(get(path).session(manager)).andExpect(status().isForbidden());
            mvc.perform(put(path).session(adminCsrf.session()).header(adminCsrf.header(),adminCsrf.value())
                    .contentType("application/json").content("{\"enabled\":true}"))
                    .andExpect(status().isForbidden());
            mvc.perform(post(path).session(adminCsrf.session()).header(adminCsrf.header(),adminCsrf.value())
                    .contentType("application/json").content("{}"))
                    .andExpect(status().isForbidden());
        }
        var training = login("training", "fixture-password", 204);
        var trainingCsrf = token(training);
        mvc.perform(post("/api/training/completion/classes/CLASS/finalize-test")
                .session(trainingCsrf.session()).header(trainingCsrf.header(),trainingCsrf.value())
                .contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void spaRoutesForwardWithoutExposingProtectedApis() throws Exception {
        mvc.perform(get("/dao-tao/registrations")).andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
        mvc.perform(get("/tai-khoan/lich-su-thanh-toan/da-thanh-toan")).andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
        mvc.perform(get("/api/training/registrations")).andExpect(status().isUnauthorized());
    }

    @Test
    void studentSessionCanReadInvoiceButCannotRecordPayment() throws Exception {
        var session = login("student", "fixture-password", 204);
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("student"))
                .andExpect(jsonPath("$.roles[0]").value("STUDENT"));
        mvc.perform(get("/api/invoices/INV01").session(session)).andExpect(status().isOk());
        var csrf = token(session);
        mvc.perform(post("/api/invoices/INV01/payments").session(csrf.session())
                .header(csrf.header(), csrf.value())).andExpect(status().isForbidden());
    }

    @Test
    void accountantNeedsCsrfAndCanLogOut() throws Exception {
        var session = login("cashier", "fixture-password", 204);
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(jsonPath("$.roles[0]").value("ACCOUNTANT"))
                .andExpect(jsonPath("$.roles[1]").value("TEACHER"));
        mvc.perform(post("/api/invoices/INV01/payments").session(session))
                .andExpect(status().isForbidden());
        var csrf = token(session);
        mvc.perform(post("/api/invoices/INV01/payments").session(csrf.session())
                .header(csrf.header(), csrf.value())).andExpect(status().isOk());
        mvc.perform(post("/api/auth/logout").session(csrf.session())
                .header(csrf.header(), csrf.value())).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        org.junit.jupiter.api.Assertions.assertTrue(session.isInvalid());
    }

    @Test
    void rejectsLockedAccountsAndIncorrectCredentials() throws Exception {
        login("locked", "fixture-password", 401);
        login("student", "incorrect", 401);
        login("0900000099", "fixture-password", 401);
        mvc.perform(get("/api/invoices/INV01")).andExpect(status().isUnauthorized());
    }

    @Test
    void managementCanConsultClassesAndRevenueButOnlyTrainingCanWriteCatalog() throws Exception {
        var manager = login("manager", "fixture-password", 204);
        var training = login("training", "fixture-password", 204);
        var managerCsrf = token(manager);
        var trainingCsrf = token(training);
        mvc.perform(get("/api/admin/catalog/courses/COURSE/classes").session(manager)).andExpect(status().isOk());
        mvc.perform(get("/api/accounting/revenue").session(manager)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/catalog/courses/COURSE/classes").session(training)).andExpect(status().isForbidden());
        for (String route : List.of("/api/training/courses", "/api/training/courses/COURSE/scheduled-classes")) {
            mvc.perform(post(route).session(manager).header(managerCsrf.header(),managerCsrf.value()))
                    .andExpect(status().isForbidden());
            mvc.perform(post(route).session(training).header(trainingCsrf.header(),trainingCsrf.value()))
                    .andExpect(status().isOk());
        }
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/training/classes/CLASS")
                .session(manager).header(managerCsrf.header(),managerCsrf.value())).andExpect(status().isForbidden());
        mvc.perform(post("/api/invoices/INV01/payments").session(manager).header(managerCsrf.header(),managerCsrf.value()))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyTrainingCanCreateCashHandoverAndOnlyAccountingCanConfirmReceipt() throws Exception {
        var accountant = login("cashier", "fixture-password", 204);
        var training = login("training", "fixture-password", 204);
        var accountantCsrf = token(accountant);
        var trainingCsrf = token(training);
        mvc.perform(post("/api/training/cash-handover/batches").session(trainingCsrf.session())
                .header(trainingCsrf.header(),trainingCsrf.value())).andExpect(status().isOk());
        mvc.perform(post("/api/training/cash-handover/batches").session(accountantCsrf.session())
                .header(accountantCsrf.header(),accountantCsrf.value())).andExpect(status().isForbidden());
        mvc.perform(post("/api/accounting/cash-handover/batches/1/confirm").session(accountantCsrf.session())
                .header(accountantCsrf.header(),accountantCsrf.value())).andExpect(status().isOk());
        mvc.perform(post("/api/accounting/cash-handover/batches/1/confirm").session(trainingCsrf.session())
                .header(trainingCsrf.header(),trainingCsrf.value())).andExpect(status().isForbidden());
    }

    @Test
    void retentionBalancesAreAccountantOnlyAndResumeRequestsAreStudentOnly() throws Exception {
        var accountant=login("cashier","fixture-password",204);
        var training=login("training","fixture-password",204);
        var student=login("student","fixture-password",204);
        mvc.perform(get("/api/accounting/retention-credits").session(accountant)).andExpect(status().isOk());
        mvc.perform(get("/api/accounting/retention-credits").session(training)).andExpect(status().isForbidden());
        mvc.perform(get("/api/accounting/retention-credits").session(student)).andExpect(status().isForbidden());
        var studentCsrf=token(student);
        var trainingCsrf=token(training);
        mvc.perform(post("/api/academics/student/resume-requests").session(studentCsrf.session())
                .header(studentCsrf.header(),studentCsrf.value()).contentType("application/json")
                .content("{\"retentionId\":\"hold\",\"courseId\":\"course\",\"reason\":\"resume\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/academics/student/resume-requests").session(trainingCsrf.session())
                .header(trainingCsrf.header(),trainingCsrf.value()).contentType("application/json")
                .content("{}" )).andExpect(status().isForbidden());
    }

    private void stubAccount(String username, String phone, String status, String... roles) {
        Account account = new Account();
        account.setId(username);
        account.setUsername(username);
        account.setStatus(status);
        account.setPasswordHash(passwords.encode("fixture-password"));
        when(accounts.findByUsername(username)).thenReturn(Optional.of(account));
        when(accounts.findRoleIds(username)).thenReturn(List.of(roles));
        when(sql.queryForMap(anyString(), eq(username))).thenReturn(Map.of("full_name", username, "phone", phone));
    }

    @Test void phoneDoesNotActAsAnAliasForASeparateUsername() throws Exception {
        login("0900000001", "fixture-password", 401);
        login(" student ", "fixture-password", 204);
    }

    private MockHttpSession login(String username, String password, int expected) throws Exception {
        var csrf = token(new MockHttpSession());
        var result = mvc.perform(post("/api/auth/login").session(csrf.session())
                .header(csrf.header(), csrf.value())
                .contentType("application/x-www-form-urlencoded")
                .param("username", username).param("password", password))
                .andExpect(status().is(expected)).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private Csrf token(MockHttpSession session) throws Exception {
        var result = mvc.perform(get("/api/auth/csrf").session(session))
                .andExpect(status().isOk()).andReturn();
        var json = new ObjectMapper().readTree(result.getResponse().getContentAsString());
        return new Csrf((MockHttpSession) result.getRequest().getSession(false),
                json.get("headerName").asText(), json.get("token").asText());
    }

    private record Csrf(MockHttpSession session, String header, String value) {}

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    static class WebConfig {
        @Bean
        vn.edu.center.service.StaffEnrollmentService staff() {
            return mock(vn.edu.center.service.StaffEnrollmentService.class,withSettings().mockMaker("mock-maker-subclass"));
        }

        @Bean
        vn.edu.center.service.PaymentService payments() {
            return mock(vn.edu.center.service.PaymentService.class,withSettings().mockMaker("mock-maker-subclass"));
        }

        @Bean
        JdbcTemplate sql() {
            return mock(JdbcTemplate.class,withSettings().mockMaker("mock-maker-subclass"));
        }

        @Bean
        AccountRepository accounts() {
            return mock(AccountRepository.class,withSettings().mockMaker("mock-maker-subclass"));
        }

        @Bean
        vn.edu.center.service.LoginAttemptService attempts() {
            return mock(vn.edu.center.service.LoginAttemptService.class,withSettings().mockMaker("mock-maker-subclass"));
        }


        @Bean
        vn.edu.center.service.CurrentUserService users() {
            return mock(vn.edu.center.service.CurrentUserService.class, withSettings().mockMaker("mock-maker-subclass"));
        }

        @Bean
        InvoiceEndpoints invoiceEndpoints() {
            return new InvoiceEndpoints();
        }
    }

    @RestController
    static class InvoiceEndpoints {
        @GetMapping({"/api/admin/catalog/courses/{id}/classes","/api/accounting/revenue"})
        String readManagementReport() { return "report"; }

        @GetMapping("/api/accounting/retention-credits")
        String readRetentionBalances() { return "restricted"; }

        @PostMapping({"/api/training/courses","/api/training/courses/{id}/scheduled-classes"})
        String writeCatalog() { return "created"; }

        @PostMapping("/api/training/cash-handover/batches")
        String createCashHandover() { return "created"; }

        @PostMapping("/api/accounting/cash-handover/batches/{batchId}/confirm")
        String confirmCashHandover() { return "confirmed"; }

        @GetMapping("/api/invoices/{id}")
        String invoice() {
            return "invoice";
        }

        @PostMapping("/api/invoices/{id}/payments")
        String recordPayment() {
            return "payment";
        }
    }
}
