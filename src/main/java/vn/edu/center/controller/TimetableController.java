package vn.edu.center.controller;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import vn.edu.center.service.CurrentUserService;

@RestController
@RequestMapping("/api")
public class TimetableController {
    private static final String WEEK = """
            SELECT e.id, e.class_id, e.kind, e.day, e.start_time, e.end_time, e.room, e.title,
                   c.class_code, k.name AS course, teacher.full_name AS teacher
            FROM (
                SELECT l.id, 'LESSON' AS kind, CAST(l.lesson_date AS CHAR) AS day,
                       TIME_FORMAT(l.start_time, '%H:%i') AS start_time,
                       TIME_FORMAT(l.end_time, '%H:%i') AS end_time, p.name AS room,
                       '' AS title, l.class_id
                FROM lich_hoc l JOIN phong_hoc p ON p.id = l.room_id
                WHERE l.lesson_date >= ? AND l.lesson_date < ? AND l.status <> 'CANCELLED'
                UNION ALL
                SELECT x.id, 'EXAM', CAST(DATE(x.starts_at) AS CHAR),
                       TIME_FORMAT(x.starts_at, '%H:%i'), TIME_FORMAT(x.ends_at, '%H:%i'),
                       x.room, x.title, x.class_id
                FROM lich_thi x WHERE x.starts_at >= ? AND x.starts_at < ?
            ) e JOIN lop_hoc c ON c.id = e.class_id
                JOIN hoc_phan m ON m.id = c.module_id
                JOIN khoa_hoc k ON k.id = m.course_id
                JOIN nhan_vien teacher_row ON teacher_row.id=c.teacher_id
                JOIN nguoi_dung teacher ON teacher.id=teacher_row.user_id
            """;
    private static final String ORDER = " ORDER BY e.day, e.start_time, e.kind, e.id";

    private final JdbcTemplate sql;
    private final CurrentUserService currentUser;

    public TimetableController(JdbcTemplate sql, CurrentUserService currentUser) {
        this.sql = sql;
        this.currentUser = currentUser;
    }

    @GetMapping("/academics/student/timetable")
    public List<Map<String, Object>> student(Principal principal, @RequestParam LocalDate start) {
        return sql.queryForList(WEEK + """
                WHERE EXISTS (SELECT 1 FROM dang_ky_hoc_phan d WHERE d.class_id = c.id
                    AND d.student_id = ? AND d.status IN ('CONFIRMED', 'COMPLETED'))
                """ + ORDER, start, start.plusDays(7), start, start.plusDays(7), currentUser.studentId(principal));
    }

    @GetMapping("/academics/teacher/timetable")
    public List<Map<String, Object>> teacher(Principal principal, @RequestParam LocalDate start) {
        return sql.queryForList(WEEK + " WHERE c.teacher_id = ?" + ORDER,
                start, start.plusDays(7), start, start.plusDays(7), currentUser.employeeId(principal));
    }

    @GetMapping("/training/timetable")
    public List<Map<String, Object>> training(@RequestParam LocalDate start) {
        return sql.queryForList(WEEK + ORDER, start, start.plusDays(7), start, start.plusDays(7));
    }

    @GetMapping("/training/work-schedule")
    public List<Map<String,Object>> mySchedule(Principal principal,@RequestParam LocalDate day) {
        return workSchedule(day,currentUser.employeeId(principal));
    }

    @GetMapping("/admin/work-schedule")
    public List<Map<String,Object>> managementSchedule(@RequestParam LocalDate day) {
        return workSchedule(day,null);
    }

    private List<Map<String,Object>> workSchedule(LocalDate day,String employee) {
        return sql.queryForList("""
                SELECT w.id,n.employee_code AS employeeCode,u.full_name AS fullName,
                       TIME_FORMAT(w.starts,'%H:%i') AS starts,TIME_FORMAT(w.ends,'%H:%i') AS ends,w.note
                FROM ca_lam_viec w JOIN nhan_vien n ON n.id=w.employee_id JOIN nguoi_dung u ON u.id=n.user_id
                WHERE w.work_day=? AND (? IS NULL OR n.id=?) ORDER BY w.starts,u.full_name
                """,day,employee,employee);
    }

    @GetMapping("/admin/work-schedule/employees")
    public List<Map<String,Object>> employees() {
        return sql.queryForList("""
                SELECT n.id,n.employee_code AS employeeCode,u.full_name AS fullName
                FROM nhan_vien n JOIN nguoi_dung u ON u.id=n.user_id
                WHERE n.status='ACTIVE' AND n.deleted=FALSE ORDER BY u.full_name
                """);
    }

    @PostMapping("/admin/work-schedule")
    @org.springframework.transaction.annotation.Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void createShift(@RequestBody WorkShift shift) {
        if (shift.day()==null || shift.starts()==null || shift.ends()==null || !shift.ends().isAfter(shift.starts())
                || (shift.note()!=null && shift.note().length()>150)) throw new IllegalArgumentException("Ca làm việc không hợp lệ.");
        if (sql.queryForList("SELECT id FROM nhan_vien WHERE id=? AND status='ACTIVE' AND deleted=FALSE FOR UPDATE",
                shift.employeeId()).isEmpty()) throw new IllegalArgumentException("Nhân viên không hoạt động.");
        if (sql.queryForObject("""
                SELECT COUNT(*) FROM ca_lam_viec WHERE employee_id=? AND work_day=? AND starts<? AND ends>?
                """,Long.class,shift.employeeId(),shift.day(),shift.ends(),shift.starts())>0) {
            throw new IllegalStateException("Nhân viên đã có ca làm trùng giờ.");
        }
        sql.update("INSERT INTO ca_lam_viec(id,employee_id,work_day,starts,ends,note) VALUES(?,?,?,?,?,?)",
                java.util.UUID.randomUUID().toString(),shift.employeeId(),shift.day(),shift.starts(),shift.ends(),shift.note());
    }

    public record WorkShift(String employeeId,LocalDate day,java.time.LocalTime starts,java.time.LocalTime ends,String note) {}
}
