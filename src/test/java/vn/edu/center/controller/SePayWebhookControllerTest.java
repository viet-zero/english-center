package vn.edu.center.controller;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.center.exception.GlobalExceptionHandler;
import vn.edu.center.service.SePayClient;
import vn.edu.center.service.SePayWebhookService;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class SePayWebhookControllerTest {
    private static final String WEBHOOK = "/api/payments/sepay/webhook";
    private static final String TEST_KEY = "Apikey local-test";
    private final SePayWebhookService webhooks =
            mock(SePayWebhookService.class, withSettings().mockMaker("mock-maker-subclass"));
    private final MockMvc mvc = standaloneSetup(
            new EnrollmentController(null, null, new SePayClient("local-test", "123456789", "Sacombank", false), webhooks))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void acknowledgesAuthenticatedSampleWithoutRecordingIt() throws Exception {
        mvc.perform(post(WEBHOOK).header("Authorization", TEST_KEY).contentType("application/json")
                .content(payload(0)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.success").value(true));
        verifyNoInteractions(webhooks);
    }

    @Test
    void stillRequiresAuthenticationAndRejectsNegativeIds() throws Exception {
        mvc.perform(post(WEBHOOK).contentType("application/json").content(payload(0)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(WEBHOOK).header("Authorization", TEST_KEY).contentType("application/json")
                .content(payload(-1))).andExpect(status().isBadRequest());
        verifyNoInteractions(webhooks);
    }

    @Test
    void passesPositiveTransactionIdsToPaymentProcessing() throws Exception {
        mvc.perform(post(WEBHOOK).header("Authorization", TEST_KEY).contentType("application/json")
                .content(payload(123))).andExpect(status().isCreated());
        verify(webhooks).accept(argThat(event -> event.id() == 123));
    }

    private String payload(long id) {
        return """
                {"id":%d,"accountNumber":"123456789","transferType":"in","transferAmount":10000}
                """.formatted(id);
    }
}
