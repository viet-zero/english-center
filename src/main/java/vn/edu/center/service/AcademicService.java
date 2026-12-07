package vn.edu.center.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class AcademicService {
    private final JdbcTemplate sql;

    private final NotificationService notifications;

    public AcademicService(JdbcTemplate sql, NotificationService notifications) {
        this.sql = sql;
        this.notifications = notifications;
    }

    public List<Map<String, Object>> teacherClasses(String teacher) {
        return sql.queryForList("""
                SELECT c.id,c.class_code,c.start_date,c.end_date,k.name AS course,
                  (SELECT COUNT(*) FROM dang_ky_hoc_phan e WHERE e.class_id=c.id AND e.status IN ('CONFIRMED','COMPLETED')) AS student_count,
                  (SELECT GROUP_CONCAT(DISTINCT r.name ORDER BY r.name SEPARATOR ', ') FROM lich_hoc l
                   JOIN phong_hoc r ON r.id=l.room_id WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS rooms
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
                WHERE c.teacher_id=? ORDER BY c.class_code
                """, teacher);
    }

    public List<Map<String, Object>> studentClasses(String student) {
        var classes = sql.queryForList("""
                SELECT c.id, c.class_code, k.name AS course, u.full_name AS teacher,
                    COALESCE(s.total_lessons,0) AS total_lessons,
                    COALESCE(s.completed_lessons,0) AS completed_lessons,
                    s.rooms, s.schedule
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id
                JOIN khoa_hoc k ON k.id=m.course_id
                JOIN nhan_vien t ON t.id=c.teacher_id JOIN nguoi_dung u ON u.id=t.user_id
                LEFT JOIN (
                    SELECT l.class_id, COUNT(*) AS total_lessons,
                        SUM(l.status='COMPLETED' OR TIMESTAMP(l.lesson_date,l.end_time) <=
                            UTC_TIMESTAMP() + INTERVAL 7 HOUR) AS completed_lessons,
                        GROUP_CONCAT(DISTINCT p.name ORDER BY p.name SEPARATOR ', ') AS rooms,
                        GROUP_CONCAT(DISTINCT CONCAT(WEEKDAY(l.lesson_date),' ',
                            TIME_FORMAT(l.start_time,'%H:%i'),'–',TIME_FORMAT(l.end_time,'%H:%i'))
                            ORDER BY WEEKDAY(l.lesson_date), l.start_time, l.end_time SEPARATOR '|') AS schedule
                    FROM lich_hoc l JOIN phong_hoc p ON p.id=l.room_id
                    WHERE l.status<>'CANCELLED' GROUP BY l.class_id
                ) s ON s.class_id=c.id
                WHERE EXISTS (SELECT 1 FROM dang_ky_hoc_phan e WHERE e.class_id=c.id
                    AND e.student_id=? AND e.status IN ('CONFIRMED','COMPLETED'))
                ORDER BY k.name, c.class_code
                """, student);
        classes.forEach(item -> item.put("courseImageUrl", vn.edu.center.entity.CourseImages.coverFor((String) item.get("course"))));
        return classes;
    }

    public Map<String, Object> teacherView(String teacher, String classId) {
        requireTeacher(teacher, classId, false);
        return Map.of("exams", exams(classId), "lessons", lessons(classId),
                "students", sql.queryForList("""
                        SELECT e.id, u.full_name FROM dang_ky_hoc_phan e
                        JOIN hoc_vien s ON s.id = e.student_id
                        JOIN nguoi_dung u ON u.id = s.user_id
                        WHERE e.class_id = ? AND e.status IN ('CONFIRMED','COMPLETED')
                        ORDER BY u.full_name, e.id
                        """, classId),
                "attendance", sql.queryForList("""
                        SELECT a.lesson_id, a.enrollment_id, a.attendance_status
                        FROM diem_danh a JOIN lich_hoc l ON l.id = a.lesson_id WHERE l.class_id = ?
                        """, classId),
                "grades", sql.queryForList("""
                        SELECT g.exam_id, g.enrollment_id, g.score
                        FROM diem_thi g JOIN lich_thi x ON x.id = g.exam_id WHERE x.class_id = ?
                        """, classId));
    }

    public Map<String, Object> studentView(String student, String classId) {
        String enrollment = sql.queryForList("""
                SELECT id FROM dang_ky_hoc_phan
                WHERE class_id = ? AND student_id = ? AND status IN ('CONFIRMED','COMPLETED')
                """, String.class, classId, student).stream().findFirst().orElseThrow(AcademicService::forbidden);
        return Map.of("exams", exams(classId), "lessons", lessons(classId),
                "attendance", sql.queryForList("""
                        SELECT lesson_id, attendance_status FROM diem_danh WHERE enrollment_id = ?
                        """, enrollment),
                "grades", sql.queryForList("SELECT exam_id, score FROM diem_thi WHERE enrollment_id = ?", enrollment));
    }

    @Transactional
    public String createExam(String teacher, String classId, String title,
            LocalDateTime startsAt, LocalDateTime endsAt, String room) {
        requireTeacher(teacher, classId, true);
        if (!endsAt.isAfter(startsAt)) {
            throw new IllegalArgumentException("Invalid exam time");
        }
        Integer conflicts = sql.queryForObject("""
                SELECT COUNT(*) FROM lich_thi WHERE class_id = ? AND starts_at < ? AND ends_at > ?
                """, Integer.class, classId, endsAt, startsAt);
        if (conflicts > 0) {
            throw new IllegalStateException("Exam overlaps another exam for this class");
        }
        String id = UUID.randomUUID().toString();
        sql.update("INSERT INTO lich_thi (id,class_id,title,starts_at,ends_at,room) VALUES (?,?,?,?,?,?)",
                id, classId, title.strip(), startsAt, endsAt, room.strip());
        notifications.notifyClass(classId, "Lịch thi mới: " + title.strip());
        return id;
    }

    @Transactional
    public void markAttendance(String teacher, String classId, String lessonId, String enrollmentId, String status) {
        requireTeacher(teacher, classId, true);
        requireEnrollment(classId, enrollmentId);
        if (sql.queryForList("SELECT id FROM lich_hoc WHERE id = ? AND class_id = ? AND status <> 'CANCELLED'",
                String.class, lessonId, classId).isEmpty()) {
            throw forbidden();
        }
        sql.update("""
                INSERT INTO diem_danh (lesson_id,enrollment_id,attendance_status) VALUES (?,?,?)
                ON DUPLICATE KEY UPDATE attendance_status = ?
                """, lessonId, enrollmentId, status, status);
        warnIfAbsent(enrollmentId);
    }

    @Transactional
    public void grade(String teacher, String classId, String examId, String enrollmentId, BigDecimal score) {
        requireTeacher(teacher, classId, true);
        requireEnrollment(classId, enrollmentId);
        if (sql.queryForList("SELECT id FROM lich_thi WHERE id = ? AND class_id = ?",
                String.class, examId, classId).isEmpty()) {
            throw forbidden();
        }
        sql.update("""
                INSERT INTO diem_thi (exam_id,enrollment_id,score) VALUES (?,?,?)
                ON DUPLICATE KEY UPDATE score = ?
                """, examId, enrollmentId, score, score);
    }


    public Map<String, Object> teacherContent(String teacher, String classId) {
        requireTeacher(teacher, classId, false);
        return Map.of("items", content(classId), "submissions", sql.queryForList("""
                SELECT b.content_id, b.enrollment_id, u.full_name, b.answer
                FROM bai_nop b JOIN noi_dung_lop n ON n.id = b.content_id
                JOIN dang_ky_hoc_phan e ON e.id = b.enrollment_id AND e.class_id = n.class_id
                JOIN hoc_vien s ON s.id = e.student_id
                JOIN nguoi_dung u ON u.id = s.user_id
                WHERE n.class_id = ? ORDER BY u.full_name, e.id
                """, classId));
    }

    public Map<String, Object> studentContent(String student, String classId) {
        String enrollment = studentEnrollment(student, classId, false);
        return Map.of("items", content(classId), "submissions", sql.queryForList("""
                SELECT b.content_id, b.answer
                FROM bai_nop b JOIN noi_dung_lop n ON n.id = b.content_id
                WHERE b.enrollment_id = ? AND n.class_id = ?
                """, enrollment, classId));
    }

    @Transactional
    public void publishContent(String teacher, String classId, String kind, String title, String content) {
        requireTeacher(teacher, classId, true);
        sql.update("INSERT INTO noi_dung_lop (id,class_id,kind,title,content) VALUES (?,?,?,?,?)",
                UUID.randomUUID().toString(), classId, kind, title.strip(), content.strip());
        if ("ASSIGNMENT".equals(kind)) {
            notifications.notifyClass(classId, "Bài tập mới: " + title.strip());
        }
    }

    @Transactional
    public void submitAssignment(String student, String classId, String assignmentId, String answer) {
        String enrollment = studentEnrollment(student, classId, true);
        if (sql.queryForList("""
                SELECT id FROM noi_dung_lop WHERE id = ? AND class_id = ? AND kind = 'ASSIGNMENT'
                """, String.class, assignmentId, classId).isEmpty()) {
            throw forbidden();
        }
        sql.update("""
                INSERT INTO bai_nop (content_id,enrollment_id,answer) VALUES (?,?,?)
                ON DUPLICATE KEY UPDATE answer = ?, submitted_at = CURRENT_TIMESTAMP
                """, assignmentId, enrollment, answer.strip(), answer.strip());
    }

    private String studentEnrollment(String student, String classId, boolean lock) {
        String query = """
                SELECT id FROM dang_ky_hoc_phan
                WHERE class_id = ? AND student_id = ? AND status IN ('CONFIRMED','COMPLETED')
                """;
        return sql.queryForList(lock ? query + " FOR UPDATE" : query, String.class, classId, student)
                .stream().findFirst().orElseThrow(AcademicService::forbidden);
    }

    private List<Map<String, Object>> content(String classId) {
        return sql.queryForList("""
                SELECT id, kind, title, content FROM noi_dung_lop
                WHERE class_id = ? ORDER BY kind, title, id
                """, classId);
    }

    private List<Map<String, Object>> exams(String classId) {
        return sql.queryForList("""
                SELECT x.id,x.title, DATE_FORMAT(x.starts_at, '%Y-%m-%d %H:%i') AS starts_at,
                       DATE_FORMAT(ends_at, '%Y-%m-%d %H:%i') AS ends_at,x.room,x.exam_format,(SELECT GROUP_CONCAT(u.full_name ORDER BY u.full_name, n.id SEPARATOR ', ')
                        FROM giam_thi_ky_thi g JOIN nhan_vien n ON n.id = g.employee_id
                        JOIN nguoi_dung u ON u.id = n.user_id WHERE g.exam_id = x.id) AS invigilator
                FROM lich_thi x WHERE x.class_id = ? ORDER BY x.starts_at
                """, classId);
    }

    private List<Map<String, Object>> lessons(String classId) {
        return sql.queryForList("""
                SELECT id, CAST(lesson_date AS CHAR) AS lesson_date,
                       TIME_FORMAT(start_time, '%H:%i') AS start_time,
                       TIME_FORMAT(end_time, '%H:%i') AS end_time FROM lich_hoc
                WHERE class_id = ? AND status <> 'CANCELLED' ORDER BY lesson_date,start_time
                """, classId);
    }

    public List<Map<String, Object>> attendanceRoster(String teacher, String classId, String lessonId) {
        requireTeacher(teacher, classId, false);
        requireLesson(classId, lessonId);
        return sql.queryForList("""
                SELECT e.id, u.full_name, s.student_code, a.attendance_status
                FROM dang_ky_hoc_phan e
                JOIN hoc_vien s ON s.id = e.student_id
                JOIN nguoi_dung u ON u.id = s.user_id
                LEFT JOIN diem_danh a ON a.enrollment_id = e.id AND a.lesson_id = ?
                WHERE e.class_id = ? AND e.status IN ('CONFIRMED','COMPLETED')
                ORDER BY u.full_name, e.id
                """, lessonId, classId);
    }

    @Transactional
    public void saveAttendance(String teacher, String classId, String lessonId, Map<String, String> statuses) {
        requireTeacher(teacher, classId, true);
        requireLesson(classId, lessonId);
        var roster = sql.queryForList("""
                SELECT id FROM dang_ky_hoc_phan
                WHERE class_id = ? AND status IN ('CONFIRMED','COMPLETED') FOR UPDATE
                """, String.class, classId);
        if (!roster.containsAll(statuses.keySet())) {
            throw forbidden();
        }
        if (roster.size() != statuses.size()) {
            throw new IllegalStateException("Class roster changed. Reopen attendance and try again.");
        }
        sql.batchUpdate("""
                INSERT INTO diem_danh (lesson_id,enrollment_id,attendance_status) VALUES (?,?,?)
                ON DUPLICATE KEY UPDATE attendance_status = ?
                """, roster.stream().map(id -> new Object[] {lessonId, id, statuses.get(id), statuses.get(id)}).toList());
        roster.forEach(this::warnIfAbsent);
    }

    private void warnIfAbsent(String enrollmentId) {
        Long absences = sql.queryForObject("""
                SELECT COUNT(*) FROM diem_danh a JOIN lich_hoc l ON l.id = a.lesson_id
                WHERE a.enrollment_id = ? AND a.attendance_status = 'ABSENT'
                  AND l.status <> 'CANCELLED' AND l.lesson_date <= CURRENT_DATE
                """, Long.class, enrollmentId);
        if (absences >= 3 && sql.queryForList(
                "SELECT enrollment_id FROM canh_bao_chuyen_can WHERE enrollment_id = ?",
                String.class, enrollmentId).isEmpty()) {
            sql.update("INSERT INTO canh_bao_chuyen_can (enrollment_id) VALUES (?)", enrollmentId);
            var enrollment = sql.queryForMap("""
                    SELECT e.student_id, c.class_code FROM dang_ky_hoc_phan e
                    JOIN lop_hoc c ON c.id = e.class_id WHERE e.id = ?
                    """, enrollmentId);
            notifications.notifyStudent((String) enrollment.get("student_id"),
                    "Cảnh báo chuyên cần: Bạn đã vắng không phép 3 buổi ở lớp " + enrollment.get("class_code") + ".");
        }
    }

    private void requireLesson(String classId, String lessonId) {
        if (sql.queryForList("SELECT id FROM lich_hoc WHERE id = ? AND class_id = ? AND status <> 'CANCELLED'",
                String.class, lessonId, classId).isEmpty()) {
            throw forbidden();
        }
    }

    private void requireTeacher(String teacher, String classId, boolean lock) {
        String query = "SELECT finalized_at,status FROM lop_hoc WHERE id = ? AND teacher_id = ?";
        var matches=sql.queryForList(lock ? query+" FOR UPDATE" : query,classId,teacher);
        if (matches.isEmpty()) throw forbidden();
        if (lock && "CANCELLED".equals(matches.getFirst().get("status"))) throw new IllegalStateException("Class has been cancelled.");
        if (lock && matches.getFirst().get("finalized_at")!=null) {
            throw new IllegalStateException("Lớp đã chốt, không thể sửa điểm hoặc điểm danh.");
        }
    }
    private void requireEnrollment(String classId, String enrollmentId) {
        if (sql.queryForList("""
                SELECT id FROM dang_ky_hoc_phan
                WHERE id = ? AND class_id = ? AND status IN ('CONFIRMED','COMPLETED') FOR UPDATE
                """, String.class, enrollmentId, classId).isEmpty()) {
            throw forbidden();
        }
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Class access denied");
    }
}
