package vn.edu.center.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;


class CompletionTestModeServiceTest {
    @Test void productionCannotEnableTestEvenWithLocalDatabase() {
        var sql=new JdbcTemplate();
        var mode=new CompletionTestModeService(sql);
        ReflectionTestUtils.setField(mode,"activeProfiles","production");
        ReflectionTestUtils.setField(mode,"datasourceUrl","jdbc:mysql://127.0.0.1:3306/red_english_test");
        assertFalse(mode.enabled());
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->mode.setEnabled(true,"staff"));

    }
    @Test void localProfileCannotUseExternalDatabaseForTest() {
        var sql=new JdbcTemplate();
        var mode=new CompletionTestModeService(sql);
        ReflectionTestUtils.setField(mode,"activeProfiles","production,local-qa");
        ReflectionTestUtils.setField(mode,"datasourceUrl","jdbc:mysql://external-db:3306/red_english_test");
        assertFalse(mode.enabled());

    }
    @Test void exactIsolatedQaDatabaseIsRecognized() {
        var mode=new CompletionTestModeService(new JdbcTemplate());
        ReflectionTestUtils.setField(mode,"activeProfiles","production,local-qa");
        ReflectionTestUtils.setField(mode,"datasourceUrl","jdbc:mysql://127.0.0.1:33317/assessment_qa?useSSL=false");
        assertTrue(mode.localEnvironment());
    }
}
