package vn.edu.center.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class CompletionTestModeService {
    private final JdbcTemplate sql;

    public CompletionTestModeService(JdbcTemplate sql) { this.sql = sql; }

    @org.springframework.beans.factory.annotation.Value("${spring.datasource.url:}")
    private String datasourceUrl;
    @org.springframework.beans.factory.annotation.Value("${spring.profiles.active:}")
    private String activeProfiles;

    public boolean localEnvironment() {
        return java.util.Arrays.asList(activeProfiles.split(",")).contains("local-qa")
            && datasourceUrl.matches("jdbc:mysql://127\\.0\\.0\\.1:(3306/red_english_test|33317/assessment_qa|33318/assessment_qa)(\\?.*)?");
    }

    @org.springframework.beans.factory.annotation.Value("${app.demonstration.enabled:false}")
    private boolean demonstrationEnabled;

    public boolean available() { return localEnvironment() || demonstrationEnabled; }

    public boolean enabled() {
        if (!available()) return false;
        if (sql.queryForObject("SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='completion_test_mode'",Long.class)==0) return false;
        return Boolean.TRUE.equals(sql.queryForObject("SELECT enabled FROM completion_test_mode WHERE id=1", Boolean.class));
    }

    public void setEnabled(boolean enabled, String employee) {
        if (!available()) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
        sql.update("UPDATE completion_test_mode SET enabled=?,updated_by=? WHERE id=1", enabled, employee);
    }
}
