package vn.edu.center.config;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
@Component
public final class SchemaCompatibilityCheck implements ApplicationRunner {
    private final JdbcTemplate sql;
    public SchemaCompatibilityCheck(JdbcTemplate sql){this.sql=sql;}
    public void run(ApplicationArguments args) {
        int columns=sql.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE()
                AND table_name IN ('hoc_vien','sepay_su_kien') AND column_name='reporting_excluded'
                """,Integer.class);
        // Metadata-only compatibility check: no old table's rows are read or modified.
        int retired=sql.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
                AND table_name IN ('demo_member','demo_dataset','demo_class_clock','demo_payment_audit',
                  'demo_stage_audit','demo_email_outbox','completion_test_mode')
                """,Integer.class);
        int retiredPrograms=sql.queryForObject("""
                SELECT COUNT(*) FROM (
                  SELECT TRIGGER_NAME AS object_name FROM information_schema.triggers WHERE trigger_schema=DATABASE()
                    AND (TRIGGER_NAME LIKE 'demo_%' OR LOWER(ACTION_STATEMENT) REGEXP 'demo_member|demo_dataset|demo_class_clock|demo_payment_audit|demo_stage_audit|demo_email_outbox|completion_test_mode')
                  UNION ALL
                  SELECT ROUTINE_NAME FROM information_schema.routines WHERE routine_schema=DATABASE()
                    AND (ROUTINE_NAME LIKE 'demo_%' OR LOWER(ROUTINE_DEFINITION) REGEXP 'demo_member|demo_dataset|demo_class_clock|demo_payment_audit|demo_stage_audit|demo_email_outbox|completion_test_mode')
                  UNION ALL
                  SELECT EVENT_NAME FROM information_schema.events WHERE event_schema=DATABASE()
                    AND (EVENT_NAME LIKE 'demo_%' OR LOWER(EVENT_DEFINITION) REGEXP 'demo_member|demo_dataset|demo_class_clock|demo_payment_audit|demo_stage_audit|demo_email_outbox|completion_test_mode')
                ) retired_programs
                """,Integer.class);
        if(columns!=2 || retired!=0 || retiredPrograms!=0)throw new IllegalStateException("Schema chưa tương thích: còn thiếu dấu lịch sử hoặc còn bảng/trigger/routine cũ. Cần diễn tập bảo toàn dữ liệu tài chính và tài khoản lịch sử trước khi nâng cấp; không tự động sửa database.");
    }
}
