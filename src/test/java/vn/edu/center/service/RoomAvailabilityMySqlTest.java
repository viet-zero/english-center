package vn.edu.center.service;

import static org.junit.jupiter.api.Assertions.*;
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
class RoomAvailabilityMySqlTest {
    private JdbcTemplate control,sql;
    private String schema;
    private RoomSchedulingService service;
    private TransactionTemplate tx;
    private final LocalDate first=LocalDate.now().plusMonths(2).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    private final LocalTime start=LocalTime.of(8,30),end=LocalTime.of(11,30);
    private final Set<DayOfWeek> days=Set.of(DayOfWeek.MONDAY,DayOfWeek.WEDNESDAY,DayOfWeek.FRIDAY);

    @BeforeEach void prepare() {
        String server="jdbc:mysql://127.0.0.1:"+System.getProperty("room.test.port")+"/";
        control=new JdbcTemplate(new DriverManagerDataSource(server,"root",System.getenv().getOrDefault("LOCAL_QA_MYSQL_PASSWORD","")));
        schema="room_availability_"+UUID.randomUUID().toString().replace("-","");
        control.execute("CREATE DATABASE "+schema);
        var source=new DriverManagerDataSource(server+schema,"root",System.getenv().getOrDefault("LOCAL_QA_MYSQL_PASSWORD",""));
        sql=new JdbcTemplate(source);
        tx=new TransactionTemplate(new DataSourceTransactionManager(source));
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        sql.execute("CREATE TABLE khoa_hoc(id VARCHAR(36) PRIMARY KEY,status VARCHAR(20))");
        sql.execute("CREATE TABLE nhan_vien(id VARCHAR(36) PRIMARY KEY)");
        sql.execute("CREATE TABLE phong_hoc(id VARCHAR(36) PRIMARY KEY,name VARCHAR(60),capacity INT,status VARCHAR(20))");
        sql.execute("CREATE TABLE lop_hoc(id VARCHAR(36) PRIMARY KEY,course_id VARCHAR(36),teacher_id VARCHAR(36),class_code VARCHAR(60),max_students INT,start_date DATE,end_date DATE,status VARCHAR(20),finalized_at DATETIME)");
        sql.execute("CREATE TABLE lich_hoc(id VARCHAR(36) PRIMARY KEY,class_id VARCHAR(36),room_id VARCHAR(36),lesson_date DATE,start_time TIME,end_time TIME,booked_by VARCHAR(36),status VARCHAR(20) DEFAULT 'SCHEDULED')");
        sql.execute("CREATE TABLE lich_thi(id VARCHAR(36) PRIMARY KEY,class_id VARCHAR(36),starts_at DATETIME,ends_at DATETIME,exam_format VARCHAR(20),room VARCHAR(60))");
        sql.update("INSERT INTO khoa_hoc VALUES('course','ACTIVE')");
        sql.update("INSERT INTO nhan_vien VALUES('teacher'),('other')");
        sql.update("INSERT INTO phong_hoc VALUES('busy','Room 1',20,'AVAILABLE'),('free','Room 2',20,'AVAILABLE'),('small','Small',10,'AVAILABLE'),('repair','Repair',20,'MAINTENANCE')");
        sql.update("INSERT INTO lop_hoc VALUES('class1','course','teacher','BUSY-01',20,?,?,'OPEN',NULL),('class2','course','other','NEW-01',20,?,?,'OPEN',NULL)",first,first.plusWeeks(4),first,first.plusWeeks(4));
        service=new RoomSchedulingService(sql,event -> {});
    }
    @AfterEach void cleanup() { if(control!=null&&schema!=null) control.execute("DROP DATABASE "+schema); }
    private List<RoomSchedulingService.RoomAvailability> preview() {
        return service.roomAvailability(first,first.plusWeeks(2),start,end,days,20);
    }
    private RoomSchedulingService.RoomAvailability busyRoom(List<RoomSchedulingService.RoomAvailability> rooms) {
        return rooms.stream().filter(room -> room.id().equals("busy")).findFirst().orElseThrow();
    }
    private void lesson(LocalDate day) {
        sql.update("INSERT INTO lich_hoc(id,class_id,room_id,lesson_date,start_time,end_time) VALUES(?,'class1','busy',?,?,?)",UUID.randomUUID().toString(),day,start,end);
    }

    @Test void showsLaterLessonConflictsAndKeepsFreeRoomsSelectable() {
        lesson(first.plusDays(2));
        var rooms=preview();
        assertEquals(2,rooms.size());
        var busy=busyRoom(rooms);
        assertFalse(busy.available());
        assertEquals("LESSON",busy.conflicts().getFirst().get("kind"));
        assertEquals("BUSY-01",busy.conflicts().getFirst().get("classCode"));
        assertEquals(first.plusDays(2).toString(),busy.conflicts().getFirst().get("lessonDate"));
        assertTrue(rooms.stream().filter(room -> room.id().equals("free")).findFirst().orElseThrow().available());
        assertTrue(busyRoom(service.roomAvailability(first,first.plusWeeks(2),end,LocalTime.NOON,days,20)).available());
        sql.update("UPDATE lich_hoc SET status='CANCELLED'");
        assertTrue(busyRoom(preview()).available());
        sql.update("UPDATE lich_hoc SET status='SCHEDULED'");
        sql.update("UPDATE lop_hoc SET status='CANCELLED' WHERE id='class1'");
        assertTrue(busyRoom(preview()).available());
    }

    @Test void showsOnsiteExamConflictsIncludingExamsStartingOnPreviousDay() {
        var examStart=first.minusDays(1).atTime(23,0);
        var examEnd=first.atTime(9,0);
        sql.update("INSERT INTO lich_thi VALUES('exam','class1',?,?,'ONSITE',' Room 1 ')",examStart,examEnd);
        var busy=busyRoom(preview());
        assertFalse(busy.available());
        assertEquals("EXAM",busy.conflicts().getFirst().get("kind"));
        assertTrue(busyRoom(service.roomAvailability(first,first,LocalTime.of(9,0),end,days,20)).available());
        sql.update("UPDATE lich_thi SET exam_format='ONLINE'");
        assertTrue(busyRoom(preview()).available());
        sql.update("UPDATE lich_thi SET exam_format='ONSITE'");
        sql.update("UPDATE lop_hoc SET status='CANCELLED' WHERE id='class1'");
        assertTrue(busyRoom(preview()).available());
    }

    @Test void truncatesDetailsButStillBlocksRoomAndRechecksAtWriteTime() {
        assertTrue(busyRoom(preview()).available());
        for(int offset:List.of(0,2,4,7,9)) lesson(first.plusDays(offset));
        assertFalse(busyRoom(preview()).available());
        assertEquals(3,busyRoom(preview()).conflicts().size());
        var lessonFailure=assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(status ->
                service.schedule("class2","busy",first,start,end,"other")));
        assertTrue(lessonFailure.getMessage().contains("Phòng học bị trùng lịch"));
        assertEquals(5,sql.queryForObject("SELECT COUNT(*) FROM lich_hoc",Integer.class));
        sql.update("DELETE FROM lich_hoc");
        assertTrue(busyRoom(preview()).available());
        sql.update("INSERT INTO lich_thi VALUES('exam','class1',?,?,'ONSITE','Room 1')",first.atTime(start),first.atTime(end));
        var examFailure=assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(status ->
                service.schedule("class2","busy",first,start,end,"other")));
        assertTrue(examFailure.getMessage().contains("Phòng học bị trùng lịch"));
        assertEquals(0,sql.queryForObject("SELECT COUNT(*) FROM lich_hoc",Integer.class));
    }
}
