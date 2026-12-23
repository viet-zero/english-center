package vn.edu.center.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.center.entity.*;
import vn.edu.center.repository.*;

@EnabledIfSystemProperty(named="room.test.port",matches="[0-9]+")
class TeacherAvailabilityMySqlTest {
    private JdbcTemplate control,sql;
    private String schema;
    private RoomSchedulingService scheduling;
    private TransactionTemplate tx;
    private final LocalDate first=LocalDate.now().plusMonths(2).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    private final LocalTime start=LocalTime.of(8,30),end=LocalTime.of(11,30);

    @BeforeEach void prepare() {
        String server="jdbc:mysql://127.0.0.1:"+System.getProperty("room.test.port")+"/";
        control=new JdbcTemplate(new DriverManagerDataSource(server,"root",System.getenv().getOrDefault("LOCAL_QA_MYSQL_PASSWORD","")));
        schema="teacher_conflict_"+UUID.randomUUID().toString().replace("-","");
        control.execute("CREATE DATABASE "+schema);
        var data=new DriverManagerDataSource(server+schema,"root",System.getenv().getOrDefault("LOCAL_QA_MYSQL_PASSWORD",""));
        sql=new JdbcTemplate(data);
        tx=new TransactionTemplate(new DataSourceTransactionManager(data));
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        sql.execute("CREATE TABLE khoa_hoc(id VARCHAR(36) PRIMARY KEY,status VARCHAR(20))");
        sql.execute("CREATE TABLE nhan_vien(id VARCHAR(36) PRIMARY KEY)");
        sql.execute("CREATE TABLE phong_hoc(id VARCHAR(36) PRIMARY KEY,name VARCHAR(60),capacity INT,status VARCHAR(20))");
        sql.execute("CREATE TABLE lop_hoc(id VARCHAR(36) PRIMARY KEY,course_id VARCHAR(36),teacher_id VARCHAR(36),class_code VARCHAR(60),max_students INT,start_date DATE,end_date DATE,status VARCHAR(20),finalized_at DATETIME)");
        sql.execute("CREATE TABLE lich_hoc(id VARCHAR(36) PRIMARY KEY,class_id VARCHAR(36),room_id VARCHAR(36),lesson_date DATE,start_time TIME,end_time TIME,booked_by VARCHAR(36),status VARCHAR(20) DEFAULT 'SCHEDULED')");
        sql.execute("CREATE TABLE lich_thi(id VARCHAR(36) PRIMARY KEY,class_id VARCHAR(36),starts_at DATETIME,ends_at DATETIME,invigilator_id VARCHAR(36),exam_format VARCHAR(20),room VARCHAR(60))");
        sql.execute("CREATE TABLE lop_hoc_code_sequence(code_prefix VARCHAR(60) PRIMARY KEY,next_number INT)");
        sql.update("INSERT INTO khoa_hoc VALUES('course','ACTIVE')");
        sql.update("INSERT INTO nhan_vien VALUES('teacher'),('other')");
        sql.update("INSERT INTO phong_hoc VALUES('room','Room 1',20,'AVAILABLE')");
        sql.update("INSERT INTO lop_hoc VALUES('busy','course','teacher','BUSY-01',20,?,?,'OPEN',NULL),('exam','course','other','EXAM-01',20,?,?,'OPEN',NULL)",first,first.plusWeeks(1),first,first.plusWeeks(1));
        scheduling=new RoomSchedulingService(sql,mock(ApplicationEventPublisher.class,withSettings().mockMaker("mock-maker-subclass")));
    }
    @AfterEach void cleanup() { if(control!=null&&schema!=null) control.execute("DROP DATABASE "+schema); }
    private void lesson(LocalDate day,LocalTime from,LocalTime to) {
        sql.update("INSERT INTO lich_hoc(id,class_id,room_id,lesson_date,start_time,end_time) VALUES(?,'busy','room',?,?,?)",UUID.randomUUID().toString(),day,from,to);
    }

    @Test void checksLaterLessonsAndAllowsTouchingTimeBoundaries() {
        lesson(first.plusDays(2),LocalTime.of(9,0),LocalTime.of(10,0));
        var dates=List.of(first,first.plusDays(2),first.plusDays(4));
        var busy=scheduling.teacherAvailability("teacher",dates,start,end);
        assertFalse(busy.available());
        assertEquals(first.plusDays(2).toString(),busy.conflicts().getFirst().get("lessonDate"));
        assertEquals("BUSY-01",busy.conflicts().getFirst().get("classCode"));
        assertTrue(scheduling.teacherAvailability("teacher",dates,LocalTime.of(10,0),end).available());
        assertTrue(scheduling.teacherAvailability("teacher",dates,LocalTime.of(8,0),LocalTime.of(9,0)).available());
        assertTrue(scheduling.teacherAvailability("other",dates,start,end).available());
        sql.update("UPDATE lich_hoc SET status='CANCELLED'");
        assertTrue(scheduling.teacherAvailability("teacher",dates,start,end).available());
        sql.update("UPDATE lich_hoc SET status='SCHEDULED'");
        sql.update("UPDATE lop_hoc SET status='CANCELLED' WHERE id='busy'");
        assertTrue(scheduling.teacherAvailability("teacher",dates,start,end).available());
    }

    @Test void includesInvigilationAndExcludesCancelledExamClass() {
        sql.update("INSERT INTO lich_thi VALUES('exam1','exam',?,?, 'teacher','ONSITE','Room 1')",first.atTime(9,0),first.atTime(10,0));
        var result=scheduling.teacherAvailability("teacher",List.of(first),start,end);
        assertFalse(result.available());
        assertEquals("EXAM",result.conflicts().getFirst().get("kind"));
        assertTrue(scheduling.teacherAvailability("teacher",List.of(first),LocalTime.of(10,0),end).available());
        sql.update("UPDATE lop_hoc SET status='CANCELLED' WHERE id='exam'");
        assertTrue(scheduling.teacherAvailability("teacher",List.of(first),start,end).available());
    }

    @Test void saveRechecksStalePreviewAndRollsBackClassAndSequence() {
        var dates=List.of(first,first.plusDays(2));
        assertTrue(scheduling.teacherAvailability("teacher",dates,start,end).available());
        lesson(first.plusDays(2),start,end);
        var courses=mock(CourseRepository.class,withSettings().mockMaker("mock-maker-subclass"));
        var classes=mock(ClassroomRepository.class,withSettings().mockMaker("mock-maker-subclass"));
        var teachers=mock(EmployeeRepository.class,withSettings().mockMaker("mock-maker-subclass"));
        var course=new Course();course.setId("course");course.setName("Test course");course.setCourseCode("UT");
        course.setStatus("ACTIVE");course.setDurationHours(6);course.setPassScore(BigDecimal.valueOf(5));
        when(courses.findById("course")).thenReturn(Optional.of(course));
        when(courses.findLockedById("course")).thenReturn(Optional.of(course));
        when(teachers.countActiveTeacher("teacher")).thenReturn(1L);
        when(classes.saveAndFlush(any(Classroom.class))).thenAnswer(call->{
            Classroom row=call.getArgument(0);
            sql.update("INSERT INTO lop_hoc VALUES(?,?,?,?,?,?,?, ?,NULL)",row.getId(),row.getCourseId(),row.getTeacherId(),row.getClassCode(),row.getMaxStudents(),row.getStartDate(),row.getEndDate(),row.getStatus());
            return row;
        });
        var service=new CourseService(courses,classes,teachers,mock(EnrollmentRepository.class,withSettings().mockMaker("mock-maker-subclass")),scheduling,mock(StudentRequestService.class,withSettings().mockMaker("mock-maker-subclass")),sql);
        var body=new CourseService.ClassRequest("teacher",null,first,first.plusDays(2),new CourseService.ClassDetails(20,CourseService.ClassStatus.OPEN));
        var request=new CourseService.ScheduledClassRequest(body,"room",start,end,"MORNING",Set.of(DayOfWeek.MONDAY,DayOfWeek.WEDNESDAY,DayOfWeek.FRIDAY));
        var failure=assertThrows(IllegalStateException.class,()->tx.execute(status->service.createScheduledCourseClass("course",request,"staff")));
        assertTrue(failure.getMessage().contains("Giảng viên bị trùng lịch"));
        assertEquals(2,sql.queryForObject("SELECT COUNT(*) FROM lop_hoc",Integer.class));
        assertEquals(1,sql.queryForObject("SELECT COUNT(*) FROM lich_hoc",Integer.class));
        assertEquals(0,sql.queryForObject("SELECT COUNT(*) FROM lop_hoc_code_sequence",Integer.class));
    }
}
