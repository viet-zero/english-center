package vn.edu.center.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.fasterxml.jackson.databind.ObjectMapper;
import vn.edu.center.service.AssessmentScore;
import vn.edu.center.service.CurrentUserService;
import vn.edu.center.service.CompletionTestModeService;
import vn.edu.center.service.NotificationService;

@RestController
public class MockExamController {
    private final JdbcTemplate sql;
    private final CurrentUserService users;
    private final ObjectMapper json;
    private final CompletionTestModeService testMode;
    private final NotificationService notifications;
    public MockExamController(JdbcTemplate sql, CurrentUserService users, ObjectMapper json, CompletionTestModeService testMode, NotificationService notifications) {
        this.sql=sql; this.users=users; this.json=json; this.testMode=testMode; this.notifications=notifications;
    }
    private static final String LIST = """
        SELECT x.*,k.name AS courseName,p.name AS roomName,u.full_name AS teacherName,
            (SELECT COUNT(*) FROM dang_ky_thi_thu r WHERE r.exam_id=x.id) AS registered,
            (SELECT COUNT(*) FROM dang_ky_thi_thu r WHERE r.exam_id=x.id AND r.score IS NOT NULL) AS scored,
            CURRENT_TIMESTAMP>=x.opens_at AND CURRENT_TIMESTAMP<x.closes_at AS registrationOpen,
            x.ends_at<=CURRENT_TIMESTAMP AS ended
        FROM dot_thi_thu x JOIN khoa_hoc k ON k.id=x.course_id JOIN phong_hoc p ON p.id=x.room_id
        JOIN nhan_vien t ON t.id=x.teacher_id JOIN nguoi_dung u ON u.id=t.user_id
        """;
    private static final String ELIGIBLE = """
        EXISTS(SELECT 1 FROM dang_ky_hoc_phan e JOIN lop_hoc c ON c.id=e.class_id JOIN hoc_phan m ON m.id=c.module_id
        JOIN khoa_hoc k ON k.id=m.course_id JOIN hoc_vien s ON s.id=e.student_id
        WHERE e.student_id=? AND m.course_id=x.course_id AND e.status='CONFIRMED'
          AND c.status IN ('OPEN','IN_PROGRESS') AND m.status='ACTIVE' AND k.status='ACTIVE' AND s.status='ACTIVE')
        """;
    @GetMapping("/api/training/mock-exams")
    public List<Map<String,Object>> all() { return sql.queryForList(LIST+" ORDER BY starts_at DESC"); }
    @GetMapping("/api/training/mock-exams/options")
    public Map<String,Object> options() { return Map.of("courses",sql.queryForList("""
            SELECT k.id,k.name,(SELECT COUNT(DISTINCT e.student_id) FROM dang_ky_hoc_phan e
                JOIN lop_hoc c ON c.id=e.class_id JOIN hoc_phan m ON m.id=c.module_id
                JOIN hoc_vien s ON s.id=e.student_id
                WHERE m.course_id=k.id AND e.status='CONFIRMED' AND c.status IN ('OPEN','IN_PROGRESS')
                  AND m.status='ACTIVE' AND s.status='ACTIVE') AS activeStudents
            FROM khoa_hoc k WHERE k.status='ACTIVE' ORDER BY k.name
            """),
        "rooms",sql.queryForList("SELECT id,name,capacity FROM phong_hoc WHERE status='AVAILABLE' ORDER BY name"),
        "teachers",sql.queryForList("SELECT n.id,u.full_name AS name FROM nhan_vien n JOIN nguoi_dung u ON u.id=n.user_id WHERE n.status='ACTIVE' AND EXISTS(SELECT 1 FROM tai_khoan a JOIN tai_khoan_vai_tro r ON r.account_id=a.id WHERE a.user_id=u.id AND r.role_id='TEACHER' AND a.status='ACTIVE') ORDER BY u.full_name"),
        "testMode",false); }
    @GetMapping("/api/academics/teacher/mock-exams")
    public List<Map<String,Object>> assigned(Principal who) { return sql.queryForList(LIST+" WHERE x.teacher_id=? ORDER BY starts_at DESC",users.employeeId(who)); }
    @GetMapping("/api/academics/student/mock-exams")
    public List<Map<String,Object>> student(Principal who) {
        String id=users.studentId(who);
        var rows=sql.queryForList(LIST+" WHERE "+ELIGIBLE+" OR EXISTS(SELECT 1 FROM dang_ky_thi_thu d WHERE d.exam_id=x.id AND d.student_id=?) ORDER BY starts_at DESC",id,id);
        for(var row:rows) {
            var entry=sql.queryForList("SELECT score,components FROM dang_ky_thi_thu WHERE exam_id=? AND student_id=?",row.get("id"),id);
            row.put("joined",!entry.isEmpty());
            row.put("testMode",false);
            if(row.get("published_at")!=null && !entry.isEmpty()) row.put("result",entry.getFirst());
        }
        return rows;
    }

    public record Session(@NotBlank String courseId,@NotBlank String roomId,@NotBlank String teacherId,
        @NotBlank @Size(max=150) String title,@Positive int capacity,
        @NotNull @Pattern(regexp="GENERAL_10|TOEIC_LR|IELTS") String model,
        @NotNull LocalDateTime opens,@NotNull LocalDateTime closes,@NotNull LocalDateTime starts,@NotNull LocalDateTime ends) {}
    private boolean exists(String query,Object...args) { return !sql.queryForList(query,args).isEmpty(); }
    @PostMapping("/api/training/mock-exams")
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Map<String,String> create(@Valid @RequestBody Session s) {
        LocalDateTime databaseNow=sql.queryForObject("SELECT CURRENT_TIMESTAMP",LocalDateTime.class);
        if(!s.opens().isBefore(s.closes()) || !s.closes().isBefore(s.starts()) || !s.starts().isBefore(s.ends()) || !s.closes().isAfter(databaseNow))
            throw new IllegalArgumentException("Thời hạn đăng ký phải còn hiệu lực; giờ thi phải bắt đầu sau khi đăng ký đóng và kết thúc sau giờ bắt đầu.");
        long activeStudents=sql.queryForObject("""
            SELECT COUNT(DISTINCT e.student_id) FROM dang_ky_hoc_phan e JOIN lop_hoc c ON c.id=e.class_id
            JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id JOIN hoc_vien s ON s.id=e.student_id
            WHERE m.course_id=? AND e.status='CONFIRMED' AND c.status IN ('OPEN','IN_PROGRESS')
              AND m.status='ACTIVE' AND k.status='ACTIVE' AND s.status='ACTIVE'
            """,Long.class,s.courseId());
        if(activeStudents==0) throw new IllegalStateException("Khóa học hiện chưa có học viên đang học.");
        if(s.capacity()>activeStudents) throw new IllegalArgumentException("Số chỗ không được vượt quá "+activeStudents+" học viên đang học trong khóa.");
        var rooms=sql.queryForList("SELECT name,capacity FROM phong_hoc WHERE id=? AND status='AVAILABLE' FOR UPDATE",s.roomId());
        if(rooms.isEmpty() || s.capacity()>((Number)rooms.getFirst().get("capacity")).intValue()) throw new IllegalStateException("Vượt sức chứa phòng thi.");
        if(!exists("SELECT n.id FROM nhan_vien n JOIN tai_khoan a ON a.user_id=n.user_id JOIN tai_khoan_vai_tro r ON r.account_id=a.id WHERE n.id=? AND n.status='ACTIVE' AND a.status='ACTIVE' AND r.role_id='TEACHER' FOR UPDATE",s.teacherId()))
            throw new IllegalArgumentException("Giảng viên không khả dụng.");
        if(exists("SELECT id FROM dot_thi_thu WHERE (room_id=? OR teacher_id=?) AND starts_at<? AND ends_at>?",s.roomId(),s.teacherId(),s.ends(),s.starts())
          ||exists("SELECT l.id FROM lich_hoc l JOIN lop_hoc c ON c.id=l.class_id WHERE l.status<>'CANCELLED' AND (l.room_id=? OR c.teacher_id=?) AND TIMESTAMP(l.lesson_date,l.start_time)<? AND TIMESTAMP(l.lesson_date,l.end_time)>?",s.roomId(),s.teacherId(),s.ends(),s.starts())
          ||exists("SELECT l.id FROM lich_thi l JOIN lop_hoc c ON c.id=l.class_id WHERE (l.room=? OR c.teacher_id=? OR EXISTS(SELECT 1 FROM giam_thi_ky_thi g WHERE g.exam_id=l.id AND g.employee_id=?)) AND l.starts_at<? AND l.ends_at>?",rooms.getFirst().get("name"),s.teacherId(),s.teacherId(),s.ends(),s.starts()))
            throw new IllegalStateException("Trùng lịch phòng hoặc giảng viên.");
        String id=UUID.randomUUID().toString();
        sql.update("INSERT INTO dot_thi_thu(id,course_id,teacher_id,room_id,title,capacity,grading_model,opens_at,closes_at,starts_at,ends_at) VALUES(?,?,?,?,?,?,?,?,?,?,?)",id,s.courseId(),s.teacherId(),s.roomId(),s.title().strip(),s.capacity(),s.model(),s.opens(),s.closes(),s.starts(),s.ends());
        sql.queryForList("""
            SELECT DISTINCT e.student_id FROM dang_ky_hoc_phan e JOIN lop_hoc c ON c.id=e.class_id
            JOIN hoc_phan m ON m.id=c.module_id JOIN hoc_vien h ON h.id=e.student_id
            WHERE m.course_id=? AND e.status='CONFIRMED' AND c.status IN ('OPEN','IN_PROGRESS')
              AND m.status='ACTIVE' AND h.status='ACTIVE'
            """,String.class,s.courseId()).forEach(studentId->notifications.notifyStudent(studentId,
                "mock-exam-created:"+id,"EXAM","Đợt thi thử " + s.title().strip() + " đã mở đăng ký. Xem mục Thi thử theo khóa.","mock-sessions"));
        return Map.of("id",id);
    }
    @PutMapping("/api/academics/student/mock-exams/{id}")
    @Transactional(isolation=Isolation.READ_COMMITTED)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void register(Principal who,@PathVariable String id,@RequestBody Map<String,Boolean> body) {
        String student=users.studentId(who);
        sql.queryForObject("SELECT id FROM hoc_vien WHERE id=? FOR UPDATE",String.class,student);
        var sessions=sql.queryForList("SELECT x.*,CURRENT_TIMESTAMP>=opens_at AND CURRENT_TIMESTAMP<closes_at AS is_open FROM dot_thi_thu x WHERE id=? FOR UPDATE",id);
        if(sessions.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var x=sessions.getFirst();
        boolean testModeEnabled=false;
        boolean registrationAllowed=testModeEnabled
            ? exists("SELECT id FROM dot_thi_thu WHERE id=? AND ends_at>CURRENT_TIMESTAMP",id)
            : exists("SELECT id FROM dot_thi_thu WHERE id=? AND CURRENT_TIMESTAMP>=opens_at AND CURRENT_TIMESTAMP<closes_at",id);
        if(!registrationAllowed) throw new IllegalStateException(testModeEnabled ? "Cuộc thi đã kết thúc." : "Ngoài thời hạn đăng ký.");
        if(Boolean.FALSE.equals(body.get("join"))) {sql.update("DELETE FROM dang_ky_thi_thu WHERE exam_id=? AND student_id=?",id,student);return;}
        if(!Boolean.TRUE.equals(body.get("join"))) throw new IllegalArgumentException("Thiếu lựa chọn đăng ký.");
        if(!exists("SELECT id FROM dot_thi_thu x WHERE id=? AND "+ELIGIBLE,id,student)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if(exists("SELECT student_id FROM dang_ky_thi_thu WHERE exam_id=? AND student_id=?",id,student)) throw new IllegalStateException("Bạn đã đăng ký.");
        if(sql.queryForObject("SELECT COUNT(*) FROM dang_ky_thi_thu WHERE exam_id=?",Long.class,id)>=((Number)x.get("capacity")).longValue()) throw new IllegalStateException("Đợt thi đã hết chỗ.");
        if(exists("SELECT r.student_id FROM dang_ky_thi_thu r JOIN dot_thi_thu m ON m.id=r.exam_id WHERE student_id=? AND starts_at<? AND ends_at>?",student,x.get("ends_at"),x.get("starts_at"))
          ||exists("SELECT e.id FROM dang_ky_hoc_phan e JOIN lich_thi t ON t.class_id=e.class_id WHERE e.student_id=? AND e.status='CONFIRMED' AND t.starts_at<? AND t.ends_at>?",student,x.get("ends_at"),x.get("starts_at"))
          ||exists("SELECT e.id FROM dang_ky_hoc_phan e JOIN lich_hoc l ON l.class_id=e.class_id WHERE e.student_id=? AND e.status='CONFIRMED' AND l.status<>'CANCELLED' AND TIMESTAMP(l.lesson_date,l.start_time)<? AND TIMESTAMP(l.lesson_date,l.end_time)>?",student,x.get("ends_at"),x.get("starts_at"))) throw new IllegalStateException("Trùng lịch học hoặc lịch thi.");
        sql.update("INSERT INTO dang_ky_thi_thu(exam_id,student_id) VALUES(?,?)",id,student);
    }
    private List<Map<String,Object>> roster(String id) {
        return sql.queryForList("SELECT s.id,s.student_code AS studentCode,u.full_name AS name,r.score,r.components FROM dang_ky_thi_thu r JOIN hoc_vien s ON s.id=r.student_id JOIN nguoi_dung u ON u.id=s.user_id WHERE r.exam_id=? ORDER BY u.full_name,s.id",id);
    }
    @GetMapping("/api/training/mock-exams/{id}/roster")
    public List<Map<String,Object>> trainingRoster(@PathVariable String id){return roster(id);}
    @GetMapping("/api/academics/teacher/mock-exams/{id}/roster")
    public List<Map<String,Object>> teacherRoster(Principal who,@PathVariable String id){
        if(!exists("SELECT id FROM dot_thi_thu WHERE id=? AND teacher_id=?",id,users.employeeId(who))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return roster(id);
    }
    @PutMapping("/api/academics/teacher/mock-exams/{id}/scores/{student}")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void score(Principal who,@PathVariable String id,@PathVariable String student,@RequestBody Map<String,BigDecimal> components) throws com.fasterxml.jackson.core.JsonProcessingException {
        var models=sql.queryForList("SELECT grading_model FROM dot_thi_thu WHERE id=? AND teacher_id=? AND ends_at<=CURRENT_TIMESTAMP AND published_at IS NULL FOR UPDATE",String.class,id,users.employeeId(who));
        if(models.isEmpty()) throw new IllegalStateException("Không thể nhập điểm cho đợt thi này.");
        var score=AssessmentScore.calculate(models.getFirst(),components);
        if(sql.update("UPDATE dang_ky_thi_thu SET score=?,components=? WHERE exam_id=? AND student_id=?",score,json.writeValueAsString(components),id,student)!=1) throw new IllegalArgumentException("Học viên không thuộc danh sách dự thi.");
    }
    @PostMapping("/api/training/mock-exams/{id}/publish")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void publish(@PathVariable String id){
        if(!exists("SELECT id FROM dot_thi_thu WHERE id=? AND ends_at<=CURRENT_TIMESTAMP FOR UPDATE",id)
            || !exists("SELECT student_id FROM dang_ky_thi_thu WHERE exam_id=?",id)
            || exists("SELECT student_id FROM dang_ky_thi_thu WHERE exam_id=? AND score IS NULL",id)) throw new IllegalStateException("Chưa đủ kết quả công bố.");
        sql.update("UPDATE dot_thi_thu SET published_at=COALESCE(published_at,CURRENT_TIMESTAMP) WHERE id=?",id);
    }
}
