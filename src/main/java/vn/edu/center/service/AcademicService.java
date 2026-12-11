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
    @org.springframework.beans.factory.annotation.Autowired
    private BusinessTimeService businessTime;
    private final JdbcTemplate sql;

    private final NotificationService notifications;

    public AcademicService(JdbcTemplate sql, NotificationService notifications) {
        this.sql = sql;
        this.notifications = notifications;
    }

    public List<Map<String, Object>> teacherClasses(String teacher) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT c.id,c.class_code,c.start_date,c.end_date,k.name AS course,
                  (SELECT COUNT(*) FROM dang_ky_hoc_phan e WHERE e.class_id=c.id AND e.status IN ('CONFIRMED','COMPLETED')) AS student_count,
                  (SELECT GROUP_CONCAT(DISTINCT r.name ORDER BY r.name SEPARATOR ', ') FROM lich_hoc l
                   JOIN phong_hoc r ON r.id=l.room_id WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS rooms
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
                WHERE c.teacher_id=? ORDER BY c.class_code
                """,false), teacher);
    }

    public List<Map<String, Object>> studentClasses(String student) {
        var classes = sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT c.id, c.class_code, k.name AS course, u.full_name AS teacher,
                    COALESCE(s.total_lessons,0) AS total_lessons,
                    COALESCE(s.completed_lessons,0) AS completed_lessons,
                    s.rooms, s.schedule
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id
                JOIN khoa_hoc k ON k.id=m.course_id
                JOIN nhan_vien t ON t.id=c.teacher_id JOIN nguoi_dung u ON u.id=t.user_id
                LEFT JOIN (
                    SELECT l.class_id, COUNT(*) AS total_lessons,
                        SUM(TIMESTAMP(l.lesson_date,l.end_time) <= (SELECT business_now FROM class_business_time bt WHERE bt.class_id=l.class_id)) AS completed_lessons,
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
                """,false), student);
        classes.forEach(item -> item.put("courseImageUrl", vn.edu.center.entity.CourseImages.coverFor((String) item.get("course"))));
        return classes;
    }

    public Map<String, Object> teacherView(String teacher, String classId) {
        requireTeacher(teacher, classId, false);
        return Map.of("classroom", teacherClassroom(classId), "exams", exams(classId), "lessons", lessons(classId),
                "students", sql.queryForList(new DemoScopeService(sql).scopeRead("""
                        SELECT e.id,s.student_code AS studentCode,u.full_name FROM dang_ky_hoc_phan e
                        JOIN hoc_vien s ON s.id = e.student_id
                        JOIN nguoi_dung u ON u.id = s.user_id
                        WHERE e.class_id = ? AND e.status IN ('CONFIRMED','COMPLETED')
                        ORDER BY u.full_name, e.id
                        """,false), classId),
                "attendance", sql.queryForList(new DemoScopeService(sql).scopeRead("""
                        SELECT a.lesson_id, a.enrollment_id, a.attendance_status
                        FROM diem_danh a JOIN lich_hoc l ON l.id = a.lesson_id WHERE l.class_id = ?
                        """,false), classId),
                "grades", sql.queryForList(new DemoScopeService(sql).scopeRead("""
                        SELECT g.exam_id, g.enrollment_id, g.score,g.listening,g.reading_score AS reading,g.writing,g.speaking
                        FROM diem_thi g JOIN lich_thi x ON x.id = g.exam_id WHERE x.class_id = ?
                        """,false), classId),
                "placementHistory", placementHistory(classId));
    }

    private List<Map<String,Object>> placementHistory(String classId) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT a.action,a.performed_at AS performedAt,s.student_code AS studentCode,u.full_name AS fullName,
                       staff.full_name AS employeeName,orig.class_code AS fromClassCode,dest.class_code AS toClassCode
                FROM lich_su_xep_lop a JOIN dang_ky_hoc_phan e ON e.id=a.enrollment_id
                JOIN hoc_vien s ON s.id=e.student_id JOIN nguoi_dung u ON u.id=s.user_id
                JOIN nhan_vien n ON n.id=a.employee_id JOIN nguoi_dung staff ON staff.id=n.user_id
                LEFT JOIN lop_hoc orig ON orig.id=a.from_class_id LEFT JOIN lop_hoc dest ON dest.id=a.to_class_id
                WHERE a.from_class_id=? OR a.to_class_id=? ORDER BY a.id DESC LIMIT 100
                """,false),classId,classId);
    }
    public List<Map<String,Object>> examRooms(String teacher, String classId, LocalDateTime start, LocalDateTime end, String except) {
        requireTeacher(teacher,classId,false);
        if (start==null || end==null) return List.of();
        if (!end.isAfter(start)) throw new IllegalArgumentException("Giờ kết thúc phải sau giờ bắt đầu.");
        if (except!=null && !except.isBlank() && sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM lich_thi WHERE id=? AND class_id=?",false),except,classId).isEmpty()) throw forbidden();
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
            SELECT r.id,r.name,r.capacity FROM phong_hoc r WHERE r.status='AVAILABLE'
            AND r.capacity >= (SELECT COUNT(*) FROM dang_ky_hoc_phan WHERE class_id=? AND status='CONFIRMED')
            AND NOT EXISTS (SELECT 1 FROM lich_thi x WHERE x.room=r.name AND x.id<>? AND x.starts_at<? AND x.ends_at>?)
            AND NOT EXISTS (SELECT 1 FROM lich_hoc l WHERE l.room_id=r.id AND l.status<>'CANCELLED'
                AND TIMESTAMP(l.lesson_date,l.start_time)<? AND TIMESTAMP(l.lesson_date,l.end_time)>?)
            AND NOT EXISTS (SELECT 1 FROM dot_thi_thu x WHERE x.room_id=r.id AND x.starts_at<? AND x.ends_at>?)
            ORDER BY r.name,r.id
            """,false),classId,except==null?"":except,end,start,end,start,end,start);
    }

    private Map<String,Object> teacherClassroom(String classId) {
        var info=sql.queryForMap(new DemoScopeService(sql).scopeRead("""
                SELECT c.id,c.grading_model AS gradingModel,(c.finalized_at IS NULL OR c.final_only) AS finalOnly,c.class_code AS classCode,k.name AS courseName,u.full_name AS teacherName,
                       c.start_date AS startDate,c.end_date AS endDate,c.max_students AS capacity,c.status,
                       c.submitted_at AS submittedAt,c.finalized_at AS finalizedAt,
                       COUNT(DISTINCT CASE WHEN e.status IN ('CONFIRMED','COMPLETED') THEN e.id END) AS studentCount,
                       COUNT(DISTINCT CASE WHEN l.status<>'CANCELLED' THEN l.id END) AS totalLessons,
                       COUNT(DISTINCT CASE WHEN l.status<>'CANCELLED' AND TIMESTAMP(l.lesson_date,l.end_time)<=(SELECT business_now FROM class_business_time bt WHERE bt.class_id=l.class_id) THEN l.id END) AS completedLessons,
                       GROUP_CONCAT(DISTINCT r.name ORDER BY r.name SEPARATOR ', ') AS rooms,
                       GROUP_CONCAT(DISTINCT CONCAT(WEEKDAY(l.lesson_date),' ',TIME_FORMAT(l.start_time,'%H:%i'),'–',TIME_FORMAT(l.end_time,'%H:%i'))
                           ORDER BY WEEKDAY(l.lesson_date),l.start_time SEPARATOR ' | ') AS schedule
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
                JOIN nhan_vien t ON t.id=c.teacher_id JOIN nguoi_dung u ON u.id=t.user_id
                LEFT JOIN dang_ky_hoc_phan e ON e.class_id=c.id
                LEFT JOIN lich_hoc l ON l.class_id=c.id LEFT JOIN phong_hoc r ON r.id=l.room_id
                WHERE c.id=? GROUP BY c.id,k.name,u.full_name
                """,false),classId);
        info.put("businessNow",businessTime.now(classId).toString());
        info.put("businessTime",businessTime.info(classId));
        return info;
    }
    public Map<String, Object> studentView(String student, String classId) {
        String enrollment = sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT id FROM dang_ky_hoc_phan
                WHERE class_id = ? AND student_id = ? AND status IN ('CONFIRMED','COMPLETED')
                """,false), String.class, classId, student).stream().findFirst().orElseThrow(AcademicService::forbidden);
        return Map.of("classroom", teacherClassroom(classId), "exams", exams(classId), "lessons", lessons(classId),
                "attendance", sql.queryForList(new DemoScopeService(sql).scopeRead("""
                        SELECT lesson_id, attendance_status FROM diem_danh WHERE enrollment_id = ?
                        """,false), enrollment),
                "grades", sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT g.exam_id,g.score,g.listening,g.reading_score AS reading,g.writing,g.speaking FROM diem_thi g JOIN lich_thi x ON x.id=g.exam_id JOIN lop_hoc c ON c.id=x.class_id WHERE g.enrollment_id=? AND (c.reviewed_at IS NOT NULL OR c.finalized_at IS NOT NULL)",false), enrollment));
    }

    private void validateOfficialSlot(String teacher,String classId,String except,LocalDateTime start,LocalDateTime end,String room) {
        if (!end.isAfter(start) || start.isBefore(businessTime.now(classId))) throw new IllegalArgumentException("Chọn lịch thi trong tương lai.");
        if(sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM lop_hoc WHERE id=? AND start_date<=? AND end_date>=?",false),classId,start.toLocalDate(),end.toLocalDate()).isEmpty())
            throw new IllegalArgumentException("Lịch thi phải nằm trong thời gian học của lớp.");
        var rooms=sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id,capacity FROM phong_hoc WHERE name=? AND status='AVAILABLE' FOR UPDATE",false),room.strip());
        if(rooms.size()!=1) throw new IllegalArgumentException("Chọn phòng thi đang hoạt động.");
        var roomId=rooms.getFirst().get("id");
        if(!java.util.Objects.equals(new DemoScopeService(sql).dataset("CLASS",classId),new DemoScopeService(sql).dataset("ROOM",(String)roomId)))throw new IllegalStateException("Phòng demo và phòng thật phải được sử dụng riêng.");
        sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT id FROM nhan_vien WHERE id=? FOR UPDATE",false),String.class,teacher);
        if(sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM dang_ky_hoc_phan WHERE class_id=? AND status='CONFIRMED'",false),Integer.class,classId)>((Number)rooms.getFirst().get("capacity")).intValue())
            throw new IllegalStateException("Phòng không đủ chỗ cho học viên của lớp.");
        if (!sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT x.id FROM lich_thi x JOIN lop_hoc c ON c.id=x.class_id WHERE x.id<>? AND (x.room=? OR c.teacher_id=? OR x.class_id=?) AND x.starts_at<? AND x.ends_at>?",false),except,room.strip(),teacher,classId,end,start).isEmpty()
            || !sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT l.id FROM lich_hoc l JOIN lop_hoc c ON c.id=l.class_id WHERE l.status<>'CANCELLED' AND (l.room_id=? OR c.teacher_id=? OR l.class_id=?) AND TIMESTAMP(l.lesson_date,l.start_time)<? AND TIMESTAMP(l.lesson_date,l.end_time)>?",false),roomId,teacher,classId,end,start).isEmpty()
            || !sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM dot_thi_thu WHERE (room_id=? OR teacher_id=?) AND starts_at<? AND ends_at>?",false),roomId,teacher,end,start).isEmpty())
            throw new IllegalStateException("Trùng lịch phòng, lớp hoặc giảng viên.");
    }

    @Transactional
    public String createExam(String teacher, String classId, String title, String kind,
            LocalDateTime startsAt, LocalDateTime endsAt, String room) {
        requireTeacher(teacher, classId, true);
        if (!endsAt.isAfter(startsAt)) {
            throw new IllegalArgumentException("Invalid exam time");
        }
        Integer conflicts = sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT COUNT(*) FROM lich_thi WHERE class_id = ? AND starts_at < ? AND ends_at > ?
                """,false), Integer.class, classId, endsAt, startsAt);
        if (conflicts > 0) {
            throw new IllegalStateException("Exam overlaps another exam for this class");
        }
        validateOfficialSlot(teacher,classId,"",startsAt,endsAt,room);
        String id = UUID.randomUUID().toString();
        var policy = sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT grading_model,final_only FROM lop_hoc WHERE id=?",false),classId);
        String model = (String)policy.get("grading_model");
        boolean finalOnly = Boolean.TRUE.equals(policy.get("final_only")) || policy.get("final_only") instanceof Number flag && flag.intValue()!=0;
        if ("MIDTERM".equals(kind) || "LEGACY_MOCK".equals(kind)) throw new IllegalArgumentException("Lớp này chỉ xét cuối khóa.");
        if (kind == null || !(java.util.Set.of("FINAL","MIDTERM","QUIZ").contains(kind) || ("LEGACY".equals(model) && "LEGACY_MOCK".equals(kind))))
            throw new IllegalArgumentException("Loại kỳ thi không hợp lệ.");
        String examTitle = switch (kind) {
            case "MIDTERM" -> "Thi giữa khóa";
            case "FINAL" -> "Thi cuối khóa";
            case "QUIZ" -> "Bài kiểm tra";
            case "LEGACY_MOCK" -> "Thi thử theo quy chế cũ";
            default -> throw new IllegalArgumentException("Loại kỳ thi không hợp lệ.");
        };
        sql.update("INSERT INTO lich_thi (id,class_id,title,starts_at,ends_at,room,exam_kind) VALUES (?,?,?,?,?,?,?)",
                id, classId, examTitle, startsAt, endsAt, room.strip(),kind);
        notifications.notifyClass(classId, "Lịch thi mới: " + examTitle);
        return id;
    }

    @Transactional
    public void updateExam(String teacher, String classId, String examId, String title,
            LocalDateTime startsAt, LocalDateTime endsAt, String room) {
        requireTeacher(teacher, classId, true);
        if (!endsAt.isAfter(startsAt)) throw new IllegalArgumentException("Giờ kết thúc phải sau giờ bắt đầu.");
        var classroom=sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT finalized_at FROM lop_hoc WHERE id=? FOR UPDATE",false),classId);
        if (classroom.get("finalized_at")!=null) throw new IllegalStateException("Lớp đã chốt kết quả hoặc không còn khả dụng.");
        var current=sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT ends_at FROM lich_thi WHERE id=? AND class_id=? FOR UPDATE",false),LocalDateTime.class,examId,classId);
        if (current.isEmpty()) throw forbidden();
        if (current.getFirst().isBefore(businessTime.now(classId))) throw new IllegalStateException("Lịch thi đã diễn ra chỉ được xem.");
        if (sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM lich_thi WHERE id<>? AND class_id=? AND starts_at<? AND ends_at>?",false),
                Integer.class,examId,classId,endsAt,startsAt)>0) throw new IllegalStateException("Trùng lịch thi khác của lớp.");
        validateOfficialSlot(teacher,classId,examId,startsAt,endsAt,room);
        sql.update("UPDATE lich_thi SET starts_at=?,ends_at=?,room=? WHERE id=? AND class_id=?",
                startsAt,endsAt,room.strip(),examId,classId);
        notifications.notifyClass(classId,"Lịch thi đã được cập nhật.");
    }

    @Transactional
    public void markAttendance(String teacher, String classId, String lessonId, String enrollmentId, String status) {
        requireTeacher(teacher, classId, true);
        requireEnrollment(classId, enrollmentId);
        requireLesson(classId,lessonId);
        if (sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM lich_hoc WHERE id = ? AND class_id = ? AND status <> 'CANCELLED'",false),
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
    public void grade(String teacher, String classId, String examId, String enrollmentId, Map<String,BigDecimal> components) {
        requireTeacher(teacher, classId, true);
        requireEnrollment(classId, enrollmentId);
        if (sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM lich_thi WHERE id = ? AND class_id = ? AND ends_at<=?",false),
                String.class, examId, classId,businessTime.now(classId)).isEmpty()) {
            throw forbidden();
        }
        String model = sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT grading_model FROM lop_hoc WHERE id=?",false), String.class,classId);
        BigDecimal score = AssessmentScore.calculate(model, components);
        sql.update("""
                INSERT INTO diem_thi (exam_id,enrollment_id,score,listening,reading_score,writing,speaking) VALUES (?,?,?,?,?,?,?)
                ON DUPLICATE KEY UPDATE score=VALUES(score), listening=VALUES(listening),reading_score=VALUES(reading_score),writing=VALUES(writing),speaking=VALUES(speaking)
                """, examId,enrollmentId,score,components.get("listening"),components.get("reading"),components.get("writing"),components.get("speaking"));
    }


    @Transactional
    public void saveGrades(String teacher,String classId,String examId,Map<String,Map<String,BigDecimal>> rows) {
        requireTeacher(teacher,classId,true);
        if(rows.isEmpty() || rows.size()>1000) throw new IllegalArgumentException("Danh sách điểm không hợp lệ.");
        for(var entry:rows.entrySet()) {
            try { grade(teacher,classId,examId,entry.getKey(),entry.getValue()); }
            catch(IllegalArgumentException error) { throw new IllegalArgumentException("Học viên "+entry.getKey()+": "+error.getMessage()); }
        }
    }

    public Map<String, Object> teacherContent(String teacher, String classId) {
        requireTeacher(teacher, classId, false);
        return Map.of("items", content(classId), "submissions", sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT b.content_id, b.enrollment_id, u.full_name, b.answer
                FROM bai_nop b JOIN noi_dung_lop n ON n.id = b.content_id
                JOIN dang_ky_hoc_phan e ON e.id = b.enrollment_id AND e.class_id = n.class_id
                JOIN hoc_vien s ON s.id = e.student_id
                JOIN nguoi_dung u ON u.id = s.user_id
                WHERE n.class_id = ? ORDER BY u.full_name, e.id
                """,false), classId));
    }

    public Map<String, Object> studentContent(String student, String classId) {
        String enrollment = studentEnrollment(student, classId, false);
        return Map.of("items", content(classId), "submissions", sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT b.content_id, b.answer
                FROM bai_nop b JOIN noi_dung_lop n ON n.id = b.content_id
                WHERE b.enrollment_id = ? AND n.class_id = ?
                """,false), enrollment, classId));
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
        if (sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT id FROM noi_dung_lop WHERE id = ? AND class_id = ? AND kind = 'ASSIGNMENT'
                """,false), String.class, assignmentId, classId).isEmpty()) {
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
        return sql.queryForList(new DemoScopeService(sql).scopeRead(lock ? query + " FOR UPDATE" : query,false), String.class, classId, student)
                .stream().findFirst().orElseThrow(AcademicService::forbidden);
    }

    private List<Map<String, Object>> content(String classId) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT id, kind, title, content FROM noi_dung_lop
                WHERE class_id = ? ORDER BY kind, title, id
                """,false), classId);
    }

    private List<Map<String, Object>> exams(String classId) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT x.id,x.exam_kind AS examKind,x.title,
                       (SELECT COUNT(*) FROM dang_ky_hoc_phan e WHERE e.class_id=x.class_id AND e.status IN ('CONFIRMED','COMPLETED','FAILED')) AS candidates,
                       (SELECT COUNT(*) FROM diem_thi g JOIN dang_ky_hoc_phan e ON e.id=g.enrollment_id WHERE g.exam_id=x.id AND e.status IN ('CONFIRMED','COMPLETED','FAILED')) AS graded, DATE_FORMAT(x.starts_at, '%Y-%m-%d %H:%i') AS starts_at,
                       DATE_FORMAT(ends_at, '%Y-%m-%d %H:%i') AS ends_at,x.room,x.exam_format,(SELECT GROUP_CONCAT(u.full_name ORDER BY u.full_name, n.id SEPARATOR ', ')
                        FROM giam_thi_ky_thi g JOIN nhan_vien n ON n.id = g.employee_id
                        JOIN nguoi_dung u ON u.id = n.user_id WHERE g.exam_id = x.id) AS invigilator
                FROM lich_thi x WHERE x.class_id = ? ORDER BY x.starts_at
                """,false), classId);
    }

    private List<Map<String, Object>> lessons(String classId) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT id, CAST(lesson_date AS CHAR) AS lesson_date,status,
                       TIME_FORMAT(start_time, '%H:%i') AS start_time,
                       TIME_FORMAT(end_time, '%H:%i') AS end_time FROM lich_hoc
                WHERE class_id = ? AND status <> 'CANCELLED' ORDER BY lesson_date,start_time
                """,false), classId);
    }

    public List<Map<String, Object>> attendanceRoster(String teacher, String classId, String lessonId) {
        requireTeacher(teacher, classId, false);
        requireLesson(classId, lessonId);
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT e.id, u.full_name, s.student_code, a.attendance_status
                FROM dang_ky_hoc_phan e
                JOIN hoc_vien s ON s.id = e.student_id
                JOIN nguoi_dung u ON u.id = s.user_id
                LEFT JOIN diem_danh a ON a.enrollment_id = e.id AND a.lesson_id = ?
                WHERE e.class_id = ? AND e.status IN ('CONFIRMED','COMPLETED')
                ORDER BY u.full_name, e.id
                """,false), lessonId, classId);
    }

    @Transactional
    public void saveAttendance(String teacher, String classId, String lessonId, Map<String, String> statuses) {
        requireTeacher(teacher, classId, true);
        requireLesson(classId, lessonId);
        var roster = sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT id FROM dang_ky_hoc_phan
                WHERE class_id = ? AND status IN ('CONFIRMED','COMPLETED') FOR UPDATE
                """,false), String.class, classId);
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
        Long absences = sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT COUNT(*) FROM diem_danh a JOIN lich_hoc l ON l.id = a.lesson_id
                WHERE a.enrollment_id = ? AND a.attendance_status = 'ABSENT'
                  AND l.status <> 'CANCELLED' AND TIMESTAMP(l.lesson_date,l.start_time) <= (SELECT business_now FROM class_business_time bt WHERE bt.class_id=l.class_id)
                """,false), Long.class, enrollmentId);
        if (absences >= 3 && sql.queryForList(new DemoScopeService(sql).scopeRead(
                "SELECT enrollment_id FROM canh_bao_chuyen_can WHERE enrollment_id = ?",false),
                String.class, enrollmentId).isEmpty()) {
            sql.update("INSERT INTO canh_bao_chuyen_can (enrollment_id) VALUES (?)", enrollmentId);
            var enrollment = sql.queryForMap(new DemoScopeService(sql).scopeRead("""
                    SELECT e.student_id, c.class_code FROM dang_ky_hoc_phan e
                    JOIN lop_hoc c ON c.id = e.class_id WHERE e.id = ?
                    """,false), enrollmentId);
            notifications.notifyStudent((String) enrollment.get("student_id"),
                    "Cảnh báo chuyên cần: Bạn đã vắng không phép 3 buổi ở lớp " + enrollment.get("class_code") + ".");
        }
    }

    private void requireLesson(String classId, String lessonId) {
        if(sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM lich_hoc WHERE id=? AND class_id=? AND TIMESTAMP(lesson_date,start_time)<=? AND status<>'CANCELLED'",false),String.class,lessonId,classId,businessTime.now(classId)).isEmpty())throw new IllegalStateException("Chưa đến giờ học để điểm danh.");
        if (sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM lich_hoc WHERE id = ? AND class_id = ? AND status <> 'CANCELLED'",false),
                String.class, lessonId, classId).isEmpty()) {
            throw forbidden();
        }
    }

    private void requireTeacher(String teacher, String classId, boolean lock) {
        String query = "SELECT finalized_at,submitted_at,status FROM lop_hoc WHERE id = ? AND teacher_id = ?";
        var matches=sql.queryForList(new DemoScopeService(sql).scopeRead(lock ? query+" FOR UPDATE" : query,false),classId,teacher);
        if (matches.isEmpty()) throw forbidden();
        if (lock && "CANCELLED".equals(matches.getFirst().get("status"))) throw new IllegalStateException("Class has been cancelled.");
        if (lock && (matches.getFirst().get("submitted_at")!=null || matches.getFirst().get("finalized_at")!=null)) {
            throw new IllegalStateException("Lớp đã chốt, không thể sửa điểm hoặc điểm danh.");
        }
    }
    private void requireEnrollment(String classId, String enrollmentId) {
        if (sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT id FROM dang_ky_hoc_phan
                WHERE id = ? AND class_id = ? AND status IN ('CONFIRMED','COMPLETED') FOR UPDATE
                """,false), String.class, enrollmentId, classId).isEmpty()) {
            throw forbidden();
        }
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Class access denied");
    }
}
