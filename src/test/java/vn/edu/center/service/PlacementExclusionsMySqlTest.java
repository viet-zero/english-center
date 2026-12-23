package vn.edu.center.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@EnabledIfSystemProperty(named="room.test.port",matches="[0-9]+")
class PlacementExclusionsMySqlTest {
    private JdbcTemplate control,sql;
    private String schema;
    private StaffEnrollmentService service;
    private TransactionTemplate tx;
    private final LocalDate first=LocalDate.now().plusMonths(2).with(TemporalAdjusters.next(DayOfWeek.MONDAY));

    @BeforeEach void prepare() {
        String server="jdbc:mysql://127.0.0.1:"+System.getProperty("room.test.port")+"/";
        control=new JdbcTemplate(new DriverManagerDataSource(server,"root",System.getenv().getOrDefault("LOCAL_QA_MYSQL_PASSWORD","")));
        schema="placement_exclusion_"+UUID.randomUUID().toString().replace("-","");control.execute("CREATE DATABASE "+schema);
        var source=new DriverManagerDataSource(server+schema,"root",System.getenv().getOrDefault("LOCAL_QA_MYSQL_PASSWORD",""));
        sql=new JdbcTemplate(source);tx=new TransactionTemplate(new DataSourceTransactionManager(source));
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        sql.execute("CREATE TABLE khoa_hoc(id VARCHAR(36) PRIMARY KEY,name VARCHAR(80),status VARCHAR(20),entry_score DECIMAL(8,2),grading_model VARCHAR(20))");
        sql.execute("CREATE TABLE nguoi_dung(id VARCHAR(36) PRIMARY KEY,full_name VARCHAR(80))");
        sql.execute("CREATE TABLE nhan_vien(id VARCHAR(36) PRIMARY KEY,user_id VARCHAR(36))");
        sql.execute("CREATE TABLE tai_khoan(user_id VARCHAR(36),status VARCHAR(20))");
        sql.execute("CREATE TABLE hoc_vien(id VARCHAR(36) PRIMARY KEY,user_id VARCHAR(36),student_code VARCHAR(20),status VARCHAR(20),entrance_score DECIMAL(8,2),entrance_grading_model VARCHAR(20))");
        sql.execute("CREATE TABLE lop_hoc(id VARCHAR(36) PRIMARY KEY,course_id VARCHAR(36),teacher_id VARCHAR(36),class_code VARCHAR(60),max_students INT,start_date DATE,end_date DATE,status VARCHAR(20),finalized_at DATETIME)");
        sql.execute("CREATE TABLE phong_hoc(id VARCHAR(36) PRIMARY KEY,name VARCHAR(50))");
        sql.execute("CREATE TABLE lich_hoc(id VARCHAR(36) PRIMARY KEY,class_id VARCHAR(36),room_id VARCHAR(36),lesson_date DATE,start_time TIME,end_time TIME,status VARCHAR(20))");
        sql.execute("CREATE TABLE dang_ky_hoc(id VARCHAR(36) PRIMARY KEY,student_id VARCHAR(36),course_id VARCHAR(36),class_id VARCHAR(36),status VARCHAR(30),preferred_shift VARCHAR(20),preferred_days VARCHAR(20),preferred_sessions INT,preference_note VARCHAR(200),registered_at DATETIME DEFAULT CURRENT_TIMESTAMP)");
        sql.execute("CREATE TABLE hoa_don(id VARCHAR(36) PRIMARY KEY,enrollment_id VARCHAR(36),status VARCHAR(20),total_paid DECIMAL(15,2))");
        sql.execute("CREATE TABLE don_thanh_toan(invoice_id VARCHAR(36),class_id VARCHAR(36),auto_place BOOLEAN,status VARCHAR(30))");
        sql.execute("CREATE TABLE diem_danh(enrollment_id VARCHAR(36))");sql.execute("CREATE TABLE diem_thi(enrollment_id VARCHAR(36))");
        sql.execute("CREATE TABLE yeu_cau_hoc_vien(id VARCHAR(36),enrollment_id VARCHAR(36),status VARCHAR(20))");
        sql.execute("CREATE TABLE lich_su_xep_lop(enrollment_id VARCHAR(36),from_class_id VARCHAR(36),to_class_id VARCHAR(36),employee_id VARCHAR(36),action VARCHAR(20))");
        sql.execute("CREATE VIEW class_business_time AS SELECT id AS class_id,UTC_TIMESTAMP()+INTERVAL 7 HOUR AS business_now FROM lop_hoc");
        sql.update("INSERT INTO khoa_hoc VALUES('course','Course','ACTIVE',2,'GENERAL_10'),('other-course','Other course','ACTIVE',0,'GENERAL_10')");
        sql.update("INSERT INTO nguoi_dung VALUES('person','Student'),('teacher-person','Teacher')");
        sql.update("INSERT INTO nhan_vien VALUES('teacher','teacher-person')");sql.update("INSERT INTO tai_khoan VALUES('person','ACTIVE')");
        sql.update("INSERT INTO hoc_vien VALUES('student','person','HV-TEST','ACTIVE',NULL,'GENERAL_10')");
        sql.update("INSERT INTO phong_hoc VALUES('room','Room 1')");
        sql.update("INSERT INTO lop_hoc VALUES('old','other-course','teacher','OLD-CLASS',20,?,?,'OPEN',NULL),('busy','course','teacher','TARGET-BUSY',20,?,?,'OPEN',NULL),('free','course','teacher','TARGET-FREE',20,?,?,'OPEN',NULL)",first,first.plusDays(7),first.plusDays(7),first.plusDays(7),first.plusDays(14),first.plusDays(14));
        sql.update("INSERT INTO lich_hoc VALUES('old-lesson','old','room',?,'08:30','11:30','SCHEDULED'),('busy-lesson','busy','room',?,'08:30','11:30','SCHEDULED'),('free-lesson','free','room',?,'08:30','11:30','SCHEDULED')",first.plusDays(7),first.plusDays(7),first.plusDays(14));
        sql.update("INSERT INTO dang_ky_hoc(id,student_id,course_id,class_id,status,preferred_shift,preferred_days) VALUES('existing','student','other-course','old','CONFIRMED','MORNING','2,4,6'),('waiting','student','course',NULL,'PAID_PENDING_ASSIGNMENT','MORNING','2,4,6')");
        sql.update("INSERT INTO hoa_don VALUES('old-invoice','existing','PAID',2000),('invoice','waiting','PAID',2000)");
        service=new StaffEnrollmentService(sql,mock(NotificationService.class,withSettings().mockMaker("mock-maker-subclass")),mock(EnrollmentService.class,withSettings().mockMaker("mock-maker-subclass")));
    }
    @AfterEach void cleanup(){if(control!=null&&schema!=null)control.execute("DROP DATABASE "+schema);}

    @Test void explainsBothMissingEntranceScoreAndSpecificScheduleConflict() {
        assertTrue(service.placementQueue("course","busy").isEmpty());
        var excluded=service.placementExclusions("course","busy");assertEquals(1,excluded.size());
        assertEquals("Hồ sơ học viên chưa có điểm đầu vào.",excluded.getFirst().get("reason"));
        assertEquals("GENERAL_10",excluded.getFirst().get("courseGradingModel"));
        assertTrue(excluded.getFirst().get("scheduleConflict").toString().contains("OLD-CLASS"));
        assertTrue(excluded.getFirst().get("scheduleConflict").toString().contains("08:30–11:30"));
        assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(status -> service.place("waiting",null,"busy","staff")));
        assertNull(sql.queryForObject("SELECT class_id FROM dang_ky_hoc WHERE id='waiting'",String.class));
    }

    @Test void enteringAValidScoreDoesNotBypassAnOverlappingClass() {
        sql.update("UPDATE hoc_vien SET entrance_score=3");
        assertTrue(service.placementQueue("course","busy").isEmpty());
        assertEquals("Trùng lịch học ở lớp khác.",service.placementExclusions("course","busy").getFirst().get("reason"));
        var failure=assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(status -> service.place("waiting",null,"busy","staff")));
        assertTrue(failure.getMessage().contains("trùng lịch"));
        assertEquals("PAID_PENDING_ASSIGNMENT",sql.queryForObject("SELECT status FROM dang_ky_hoc WHERE id='waiting'",String.class));
    }

    @Test void validStudentAndNonOverlappingClassStillAllowAssignment() {
        sql.update("UPDATE hoc_vien SET entrance_score=3");
        assertEquals(1,service.placementQueue("course","free").size());
        assertTrue(service.placementExclusions("course","free").isEmpty());
        tx.executeWithoutResult(status -> service.place("waiting",null,"free","staff"));
        assertEquals("CONFIRMED",sql.queryForObject("SELECT status FROM dang_ky_hoc WHERE id='waiting'",String.class));
        assertEquals("free",sql.queryForObject("SELECT class_id FROM dang_ky_hoc WHERE id='waiting'",String.class));
        assertEquals(1,sql.queryForObject("SELECT COUNT(*) FROM lich_su_xep_lop",Integer.class));
    }

    @Test void explainsMissingOrDifferentScoringModelsWithoutMakingStudentEligible() {
        sql.update("UPDATE hoc_vien SET entrance_score=3,entrance_grading_model=NULL");
        assertTrue(service.placementQueue("course","free").isEmpty());
        assertEquals("Thang điểm đầu vào của học viên không khớp khóa học.",service.placementExclusions("course","free").getFirst().get("reason"));
        sql.update("UPDATE hoc_vien SET entrance_grading_model='IELTS'");
        assertTrue(service.placementQueue("course","free").isEmpty());
        assertEquals("Thang điểm đầu vào của học viên không khớp khóa học.",service.placementExclusions("course","free").getFirst().get("reason"));
    }

    @Test void preferenceScoreUpdatePreservesPaidInvoiceOrdersAndEnrollmentStatus() {
        sql.update("INSERT INTO don_thanh_toan VALUES('invoice',NULL,FALSE,'PAID_PENDING_ASSIGNMENT')");
        var invoice=sql.queryForList("SELECT * FROM hoa_don ORDER BY id");
        var orders=sql.queryForList("SELECT * FROM don_thanh_toan");
        tx.executeWithoutResult(status -> service.updatePlacementPreference("waiting","MORNING",Set.of(2,4,6),new java.math.BigDecimal("3")));
        assertEquals(new java.math.BigDecimal("3.00"),sql.queryForObject("SELECT entrance_score FROM hoc_vien",java.math.BigDecimal.class));
        assertEquals(1,service.placementQueue("course","free").size());
        assertTrue(service.placementQueue("course","busy").isEmpty());
        assertEquals(invoice,sql.queryForList("SELECT * FROM hoa_don ORDER BY id"));
        assertEquals(orders,sql.queryForList("SELECT * FROM don_thanh_toan"));
        assertEquals("PAID_PENDING_ASSIGNMENT",sql.queryForObject("SELECT status FROM dang_ky_hoc WHERE id='waiting'",String.class));
        assertNull(sql.queryForObject("SELECT class_id FROM dang_ky_hoc WHERE id='waiting'",String.class));
    }

    @Test void recordsBelowThresholdScoreWithoutMakingStudentEligibleAndBlankDoesNotEraseIt() {
        tx.executeWithoutResult(status -> service.updatePlacementPreference("waiting","MORNING",Set.of(2,4,6),java.math.BigDecimal.ONE));
        assertTrue(service.placementQueue("course","free").isEmpty());
        tx.executeWithoutResult(status -> service.updatePlacementPreference("waiting","AFTERNOON",Set.of(3,5,7)));
        assertEquals(new java.math.BigDecimal("1.00"),sql.queryForObject("SELECT entrance_score FROM hoc_vien",java.math.BigDecimal.class));
        assertEquals("3,5,7",sql.queryForObject("SELECT preferred_days FROM dang_ky_hoc WHERE id='waiting'",String.class));
    }

    @Test void scoreEditsUseCourseScaleAndRejectInvalidRangesAndStepsAtomically() {
        for (var model : List.of("GENERAL_10","IELTS","TOEIC_LR")) {
            sql.update("UPDATE khoa_hoc SET grading_model=? WHERE id='course'",model);
            var invalid=model.equals("TOEIC_LR")?List.of("-5","0","995","503"):model.equals("IELTS")?List.of("-1","9.5","6.3"):List.of("-1","11","2.001");
            for(String score:invalid) {
                assertThrows(IllegalArgumentException.class,()->tx.executeWithoutResult(status -> service.updatePlacementPreference("waiting","EVENING",Set.of(3),new java.math.BigDecimal(score))));
                assertNull(sql.queryForObject("SELECT entrance_score FROM hoc_vien",java.math.BigDecimal.class));
                assertEquals("MORNING",sql.queryForObject("SELECT preferred_shift FROM dang_ky_hoc WHERE id='waiting'",String.class));
            }
        }
        sql.update("UPDATE khoa_hoc SET grading_model='IELTS' WHERE id='course'");
        tx.executeWithoutResult(status -> service.updatePlacementPreference("waiting","MORNING",Set.of(2,4,6),new java.math.BigDecimal("6.5")));
        assertEquals("IELTS",sql.queryForObject("SELECT entrance_grading_model FROM hoc_vien",String.class));
    }

    @Test void cannotChangeScoreAfterAssignmentOrBeforeInvoiceIsPaid() {
        for(String status:List.of("UNPAID","PAID")) {
            sql.update("UPDATE hoa_don SET status=? WHERE id='invoice'",status);
            if(status.equals("PAID"))sql.update("UPDATE dang_ky_hoc SET status='CONFIRMED' WHERE id='waiting'");
            assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(txStatus -> service.updatePlacementPreference("waiting","MORNING",Set.of(2),new java.math.BigDecimal("8"))));
            assertNull(sql.queryForObject("SELECT entrance_score FROM hoc_vien",java.math.BigDecimal.class));
        }
    }
}
