package vn.edu.center.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@EnabledIfSystemProperty(named = "room.test.port", matches = "[0-9]+")
class RoomSchedulingMySqlTest {
    private final LocalDate first = LocalDate.now().plusMonths(3).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    private final LocalTime start = LocalTime.of(9, 0);
    private final LocalTime end = LocalTime.of(10, 0);

    @Test
    void checksEveryFutureMeetingAndSerializesCompetingBookings() throws Exception {
        String server = "jdbc:mysql://127.0.0.1:" + System.getProperty("room.test.port") + "/";
        String schema = "room_test_" + UUID.randomUUID().toString().replace("-", "");
        var control = new JdbcTemplate(new DriverManagerDataSource(server, "root", System.getenv().getOrDefault("LOCAL_QA_MYSQL_PASSWORD", "")));
        control.execute("CREATE DATABASE " + schema);
        try {
            var source = new DriverManagerDataSource(server + schema, "root", System.getenv().getOrDefault("LOCAL_QA_MYSQL_PASSWORD", ""));
            var sql = new JdbcTemplate(source);
            sql.execute("CREATE TABLE khoa_hoc(id VARCHAR(36) PRIMARY KEY,status VARCHAR(20))");
            sql.execute("CREATE TABLE hoc_phan(id VARCHAR(36) PRIMARY KEY,course_id VARCHAR(36))");
            sql.execute("CREATE TABLE nhan_vien(id VARCHAR(36) PRIMARY KEY)");
            sql.execute("CREATE TABLE phong_hoc(id VARCHAR(36) PRIMARY KEY,name VARCHAR(100),capacity INT,status VARCHAR(20))");
            sql.execute("""
                    CREATE TABLE lop_hoc(id VARCHAR(36) PRIMARY KEY,module_id VARCHAR(36),teacher_id VARCHAR(36),
                    max_students INT,start_date DATE,end_date DATE,status VARCHAR(20),finalized_at DATETIME)
                    """);
            sql.execute("""
                    CREATE TABLE lich_hoc(id VARCHAR(36) PRIMARY KEY,class_id VARCHAR(36),room_id VARCHAR(36),
                    lesson_date DATE,start_time TIME,end_time TIME,booked_by VARCHAR(36),status VARCHAR(20) DEFAULT 'SCHEDULED')
                    """);
            sql.execute("CREATE TABLE lich_thi(class_id VARCHAR(36),exam_format VARCHAR(20),room VARCHAR(100),starts_at DATETIME,ends_at DATETIME)");
            sql.update("INSERT INTO khoa_hoc VALUES ('course1','ACTIVE'),('course2','ACTIVE')");
            sql.update("INSERT INTO hoc_phan VALUES ('module1','course1'),('module2','course2')");
            sql.update("INSERT INTO nhan_vien VALUES ('teacher1'),('teacher2')");
            sql.update("INSERT INTO phong_hoc VALUES ('room','A018',20,'AVAILABLE'),('small','A019',19,'AVAILABLE'),('maintenance','A020',20,'MAINTENANCE')");
            sql.update("INSERT INTO lop_hoc VALUES ('class1','module1','teacher1',20,?,?,'OPEN',NULL), ('class2','module2','teacher2',20,?,?,'OPEN',NULL)",
                    first, first.plusWeeks(4), first, first.plusWeeks(4));

            sql.execute("CREATE TABLE demo_member(entity_type VARCHAR(16),entity_id VARCHAR(36),dataset_id VARCHAR(36))");
            sql.execute("CREATE VIEW class_business_time AS SELECT id AS class_id,UTC_TIMESTAMP()+INTERVAL 7 HOUR AS business_now FROM lop_hoc");
            var service = new RoomSchedulingService(sql, event -> {});
            var tx = new TransactionTemplate(new DataSourceTransactionManager(source));
            tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
            tx.executeWithoutResult(status -> service.schedule("class1", "room", first.plusWeeks(1),
                    RoomSchedulingService.Shift.MORNING, "teacher1"));

            assertThat(service.vacantRooms(first, first.plusWeeks(2), start, end, Set.of(DayOfWeek.MONDAY), 20)).isEmpty();
            assertThat(service.vacantRooms(first, first.plusWeeks(2), RoomSchedulingService.Shift.MORNING.end(), LocalTime.NOON, Set.of(DayOfWeek.MONDAY), 20)).hasSize(1);
            assertThat(service.vacantRooms(first, first.plusWeeks(2), start, end, Set.of(DayOfWeek.TUESDAY), 20)).hasSize(1);
            assertThat(service.vacantRooms(first.plusWeeks(2), first.plusWeeks(3), start, end, Set.of(DayOfWeek.MONDAY), 20)).hasSize(1);
            assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(status ->
                    service.schedule("class2", "room", first.plusWeeks(1), start, end, "teacher2")));

            assertThat((java.util.List<?>) service.sessionOptions("class1", 2, Set.of(DayOfWeek.MONDAY),
                    RoomSchedulingService.Shift.MORNING).get("rooms")).hasSize(1);

            LocalDate examDate = first.plusWeeks(2);
            sql.update("INSERT INTO lich_thi VALUES ('class1','ONSITE',' A018 ',?,?)",
                    examDate.atTime(start), examDate.atTime(end));
            assertThat(service.vacantRooms(examDate, examDate.plusDays(1), start, end, Set.of(DayOfWeek.MONDAY), 20)).isEmpty();
            assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(status ->
                    service.schedule("class2", "room", examDate, start, end, "teacher2")));

            var booked = new CountDownLatch(1);
            var competitorStarted = new CountDownLatch(1);
            var commit = new CountDownLatch(1);
            try (var workers = Executors.newFixedThreadPool(2)) {
                var firstBooking = workers.submit(() -> tx.executeWithoutResult(status -> {
                    service.schedule("class1", "room", first, start, end, "teacher1");
                    booked.countDown();
                    await(commit);
                }));
                try {
                    await(booked);
                    var secondBooking = workers.submit(() -> {
                        competitorStarted.countDown();
                        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(status ->
                                service.schedule("class2", "room", first, start, end, "teacher2")));
                    });
                    await(competitorStarted);
                    commit.countDown();
                    firstBooking.get(10, TimeUnit.SECONDS);
                    secondBooking.get(10, TimeUnit.SECONDS);
                } finally {
                    commit.countDown();
                }
            }
            assertThat(sql.queryForObject("SELECT COUNT(*) FROM lich_hoc WHERE lesson_date=?", Integer.class, first)).isEqualTo(1);
        } finally {
            control.execute("DROP DATABASE " + schema);
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError(interrupted);
        }
    }
}
