package vn.edu.center.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class StaffEnrollmentService {
    private static final String REGISTRATION = """
            SELECT e.id,e.student_id AS studentId,e.class_id AS classId,e.status,u.full_name AS fullName,
                   c.class_code AS classCode,co.id AS courseId,c.start_date AS startDate,
                   c.finalized_at AS finalizedAt,m.name AS moduleName,co.name AS courseName,e.preferred_shift AS preferredShift,
                   e.preferred_sessions AS preferredSessions,e.preferred_days AS preferredDays,co.status AS courseStatus, h.status AS invoiceStatus, h.id AS invoiceId, h.total_paid AS paidAmount,
                   (c.start_date>CURRENT_DATE) AS beforeStart
            FROM dang_ky_hoc_phan e JOIN hoc_vien s ON s.id=e.student_id
            JOIN nguoi_dung u ON u.id=s.user_id LEFT JOIN lop_hoc c ON c.id=e.class_id
            LEFT JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc co ON co.id=COALESCE(e.course_id,m.course_id)
            LEFT JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id LEFT JOIN hoa_don h ON h.id=d.invoice_id
            """;

    private final JdbcTemplate sql;
    private final NotificationService notifications;
    private final EnrollmentService enrollments;

    public StaffEnrollmentService(JdbcTemplate sql, NotificationService notifications, EnrollmentService enrollments) {
        this.sql = sql;
        this.notifications = notifications;
        this.enrollments = enrollments;
    }

    public EnrollmentService.Checkout openCounter(String studentId,String courseId,String classId,String shift,Integer sessions,String creator,boolean autoPlace) {
        return enrollments.openCounter(studentId,courseId,classId,shift,sessions,creator,autoPlace);
    }

    public boolean allowsSelfConfirmation() {
        return enrollments.allowsSelfConfirmation();
    }

    public void requireOwnCounter(long code, String employee) {
        if (sql.queryForObject("""
                SELECT COUNT(*) FROM don_thanh_toan WHERE order_code=? AND provider='COUNTER' AND created_by_staff_id=?
                """, Long.class,code,employee)==0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy đơn do bạn đăng ký hộ.");
        }
    }

    public void savePreferredDays(String invoiceId, java.util.Set<Integer> days) {
        String value = days.stream().sorted().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
        sql.update("""
                UPDATE dang_ky_hoc_phan e JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id
                SET e.preferred_days=? WHERE d.invoice_id=? AND e.status='PENDING_PAYMENT'
                """, value, invoiceId);
    }
    public List<Map<String, Object>> students(String term) {
        String q = term.strip();
        if (q.length()>100) return List.of();
        if (q.isEmpty()) return sql.queryForList("""
                SELECT s.id,s.student_code AS studentCode,u.full_name AS fullName,u.phone
                FROM hoc_vien s JOIN nguoi_dung u ON u.id=s.user_id
                ORDER BY (SELECT MAX(e.registered_at) FROM dang_ky_hoc_phan e WHERE e.student_id=s.id) DESC,
                         s.student_code DESC,s.id LIMIT 8
                """);
        String phone = q.matches("[+0-9 .()-]+") ? q.replaceAll("\\D", "") : "";
        return sql.queryForList("""
                SELECT s.id,s.student_code AS studentCode,u.full_name AS fullName,u.phone
                FROM hoc_vien s JOIN nguoi_dung u ON u.id=s.user_id
                WHERE LOCATE(CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci,
                             CONVERT(CONCAT_WS(' ',u.full_name,s.student_code,u.email) USING utf8mb4) COLLATE utf8mb4_0900_ai_ci)>0
                   OR (?<>'' AND LOCATE(?,REGEXP_REPLACE(COALESCE(u.phone,''),'[^0-9]',''))>0)
                ORDER BY (u.phone=?) DESC,u.full_name,s.id LIMIT 5
                """, q, phone, phone, phone);
    }

    public Map<String,Object> search(String term) {
        String q=term.strip();
        if (q.isEmpty() || q.length()>100) return Map.of("students",List.of(),"courses",List.of(),"invoices",List.of());
        var courses=sql.queryForList("""
                SELECT id,name FROM khoa_hoc WHERE catalog_listed=TRUE AND LOCATE(
                    CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci,
                    CONVERT(CONCAT_WS(' ',id,name) USING utf8mb4) COLLATE utf8mb4_0900_ai_ci)>0
                ORDER BY name LIMIT 5
                """,q);
        var invoices=sql.queryForList("""
                SELECT h.id,CONCAT('HD',h.invoice_number) AS code,s.id AS studentId,u.full_name AS fullName,u.phone
                FROM hoa_don h JOIN hoc_vien s ON s.id=h.student_id JOIN nguoi_dung u ON u.id=s.user_id
                WHERE LOCATE(UPPER(?),CONCAT('HD',h.invoice_number))>0 OR h.id=?
                ORDER BY h.invoice_number DESC LIMIT 5
                """,q,q);
        return Map.of("students",students(q),"courses",courses,"invoices",invoices);
    }

    public List<Map<String, Object>> placementCounts() {
        return sql.queryForList("""
                SELECT COALESCE(e.course_id,m.course_id) AS courseId, COUNT(*) AS pending
                FROM dang_ky_hoc_phan e LEFT JOIN lop_hoc c ON c.id=e.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
                WHERE e.status='PAID_PENDING_ASSIGNMENT' GROUP BY COALESCE(e.course_id,m.course_id)
                """);
    }

    private static final String LESSON_SHIFT = "CASE WHEN l.start_time<'"
            + RoomSchedulingService.Shift.AFTERNOON.from + "' THEN 'MORNING' WHEN l.start_time<'"
            + RoomSchedulingService.Shift.EVENING.from + "' THEN 'AFTERNOON' ELSE 'EVENING' END";

    public List<Map<String, Object>> shiftSummary(String courseId) {
        return sql.queryForList("""
                SELECT shift, SUM(status='PAID_PENDING_ASSIGNMENT') AS pending,
                       SUM(status='CONFIRMED') AS enrolled
                FROM (
                    SELECT e.status, CASE WHEN e.status='PAID_PENDING_ASSIGNMENT' THEN e.preferred_shift
                        ELSE COALESCE((SELECT %s
                            FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED'
                            ORDER BY l.lesson_date,l.start_time,l.id LIMIT 1),e.preferred_shift) END AS shift
                    FROM dang_ky_hoc_phan e LEFT JOIN lop_hoc c ON c.id=e.class_id
                    LEFT JOIN hoc_phan m ON m.id=c.module_id
                    WHERE COALESCE(e.course_id,m.course_id)=? AND e.status IN ('PAID_PENDING_ASSIGNMENT','CONFIRMED')
                ) summary
                GROUP BY shift
                """.formatted(LESSON_SHIFT), courseId);
    }

    @Transactional(readOnly=true)
    public Map<String,Object> studentRegistrations(String studentId) {
        var person = sql.queryForList("""
                SELECT s.id,s.student_code AS studentCode,u.full_name AS fullName,u.phone
                FROM hoc_vien s JOIN nguoi_dung u ON u.id=s.user_id WHERE s.id=?
                """,studentId).stream().findFirst().orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy học viên."));
        var items = new java.util.ArrayList<Map<String,Object>>();
        for (String status : List.of("MY_COURSES","PENDING")) {
            for (int page = 1; ; page++) {
                var result = enrollments.browseOrders(studentId,page,"",status,null,null,"newest");
                items.addAll(result.items());
                if (page * 20L >= result.total()) break;
            }
        }
        return Map.of("student",person,"items",items);
    }

    public EnrollmentService.OrderPage paidCourses(String studentId, int page) {
        if (studentId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng chọn học viên.");
        }
        return enrollments.browseOrders(studentId, page, "", "MY_COURSES", null, null, "newest");
    }

    public List<Map<String, Object>> registrations(String studentId, String courseId, int page, boolean includeAssigned) {
        long offset = (Math.max(1L,page)-1)*20;
        String tail = " ORDER BY e.registered_at DESC,e.id DESC LIMIT 20 OFFSET ?";
        if (courseId == null) {
            if (studentId == null || studentId.isBlank()) return sql.queryForList(REGISTRATION + tail, offset);
            return sql.queryForList(REGISTRATION + " WHERE s.id=?" + tail, studentId, offset);
        }
        return sql.queryForList(REGISTRATION + """
                WHERE co.id=? AND h.status='PAID' AND (e.status='PAID_PENDING_ASSIGNMENT' OR (? AND e.status IN ('CONFIRMED','COMPLETED'))) AND (? IS NULL OR s.id=?)
                """ + tail,courseId,includeAssigned,studentId,studentId,offset);
    }

    public List<Map<String,Object>> openClasses(String courseId) {
        return sql.queryForList("""
                SELECT c.id,c.class_code AS classCode,c.max_students AS capacity,
                    (SELECT COUNT(*) FROM dang_ky_hoc_phan WHERE class_id=c.id
                        AND status IN ('CONFIRMED','COMPLETED')) AS occupied,
                    (SELECT GROUP_CONCAT(DISTINCT WEEKDAY(l.lesson_date)+2 ORDER BY WEEKDAY(l.lesson_date)+2)
                        FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS weekdays,
                    (SELECT GROUP_CONCAT(DISTINCT %s) FROM lich_hoc l
                        WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS shifts,
                    (SELECT GROUP_CONCAT(DISTINCT CONCAT(LEFT(l.start_time,5),'–',LEFT(l.end_time,5))
                        ORDER BY l.start_time,l.end_time SEPARATOR ', ')
                        FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS lessonTimes
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
                WHERE m.course_id=? AND k.status='ACTIVE' AND m.status='ACTIVE'
                  AND c.status='OPEN' AND c.finalized_at IS NULL AND c.start_date>CURRENT_DATE
                HAVING occupied<capacity ORDER BY c.start_date,c.class_code
                """.formatted(LESSON_SHIFT),courseId);
    }

    boolean tryCounterPlacement(String invoiceId) {
        var orders = sql.queryForList("""
                SELECT e.id,e.class_id FROM don_thanh_toan o
                JOIN chi_tiet_hoa_don d ON d.invoice_id=o.invoice_id
                JOIN dang_ky_hoc_phan e ON e.id=d.enrollment_id
                WHERE o.invoice_id=? AND o.provider='COUNTER' AND o.auto_place
                  AND e.class_id IS NOT NULL AND e.status='PAID_PENDING_ASSIGNMENT'
                """,invoiceId);
        if (orders.isEmpty()) return false;
        var row = orders.getFirst();
        String classId = (String) row.get("class_id");
        try {
            assign((String)row.get("id"),classId,classId,null);
            return true;
        } catch (IllegalStateException unavailable) {
            return false;
        }
    }

    public List<Map<String, Object>> classes(String id) {
        var registration = registration(id);
        requireAssignable(registration);
        return sql.queryForList("""
                SELECT c.id,c.class_code AS classCode,c.start_date AS starts,
                       c.max_students-(SELECT COUNT(*) FROM dang_ky_hoc_phan e WHERE e.class_id=c.id
                           AND e.status IN ('CONFIRMED','COMPLETED')) AS remaining,
                       (SELECT GROUP_CONCAT(DISTINCT %s)
                        FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS shifts
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id
                WHERE m.course_id=? AND m.status='ACTIVE' AND (? OR c.id<>?) AND c.status='OPEN'
                  AND c.finalized_at IS NULL AND c.start_date>CURRENT_DATE
                  AND NOT EXISTS (SELECT 1 FROM dang_ky_hoc_phan e WHERE e.student_id=? AND e.class_id=c.id AND e.id<>?)
                HAVING remaining>0 ORDER BY c.start_date,c.class_code
                """.formatted(LESSON_SHIFT),registration.get("courseId"),waiting(registration),registration.get("classId"),registration.get("studentId"),id);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void assign(String id, String expected, String target) {
        assign(id, expected, target, null);
    }

    void assign(String id, String expected, String target, String approvedRequest) {
        if (target == null || target.isBlank()) {
            throw new IllegalArgumentException("Hãy chọn lớp nhận.");
        }
        var initial = registration(id);
        Object studentId = initial.get("studentId");
        sql.queryForMap("SELECT id FROM hoc_vien WHERE id=? FOR UPDATE",studentId);
        sql.queryForMap("SELECT id FROM khoa_hoc WHERE id=? FOR UPDATE",initial.get("courseId"));
        var locked = sql.queryForMap("SELECT class_id,status FROM dang_ky_hoc_phan WHERE id=? FOR UPDATE",id);
        if (target.equals(locked.get("class_id")) && "CONFIRMED".equals(locked.get("status"))) return;
        if (!Objects.equals(expected,locked.get("class_id"))) {
            throw new IllegalStateException("Đăng ký đã đổi lớp. Hãy tải lại danh sách.");
        }
        if (expected == null || expected.equals(target)) {
            sql.queryForList("SELECT id FROM lop_hoc WHERE id=? FOR UPDATE",target);
        } else {
            sql.queryForList("SELECT id FROM lop_hoc WHERE id IN (?,?) ORDER BY id FOR UPDATE",expected,target);
        }

        var current = registration(id);
        requireAssignable(current);
        sql.queryForMap("SELECT id FROM hoa_don WHERE id=? FOR UPDATE",current.get("invoiceId"));
        var destinations = sql.queryForList("""
                SELECT c.class_code,c.max_students FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id
                WHERE c.id=? AND m.course_id=? AND m.status='ACTIVE'
                AND c.status='OPEN' AND c.finalized_at IS NULL AND c.start_date>CURRENT_DATE
                """,target,current.get("courseId"));
        if (destinations.isEmpty()) throw new IllegalStateException("Lớp nhận phải còn mở và thuộc cùng khóa học.");
        var destination = destinations.getFirst();
        long occupied = sql.queryForObject("""
                SELECT COUNT(*) FROM dang_ky_hoc_phan WHERE class_id=? AND status IN ('CONFIRMED','COMPLETED')
                """, Long.class,target);
        if (occupied >= ((Number) destination.get("max_students")).longValue()) {
            throw new IllegalStateException("Lớp nhận đã đầy. Hãy chọn lớp khác.");
        }
        if (current.get("preferredShift") != null && sql.queryForObject("""
                SELECT COUNT(*) FROM lich_hoc l
                WHERE class_id=? AND status<>'CANCELLED' AND
                    (%s)=?
                """.formatted(LESSON_SHIFT),Long.class,target,current.get("preferredShift"))==0) {
            throw new IllegalStateException("Lớp nhận chưa có lịch trong ca học học viên đã chọn.");
        }
        if (sql.queryForObject("SELECT COUNT(*) FROM dang_ky_hoc_phan WHERE student_id=? AND class_id=? AND id<>?",
                Long.class,studentId,target,id)>0) throw new IllegalStateException("Học viên đã có hồ sơ ở lớp nhận.");
        if (sql.queryForObject("""
                SELECT (SELECT COUNT(*) FROM diem_danh WHERE enrollment_id=?)
                     + (SELECT COUNT(*) FROM diem_thi WHERE enrollment_id=?)
                     + (SELECT COUNT(*) FROM yeu_cau_hoc_vien WHERE enrollment_id=? AND status='PENDING' AND (? IS NULL OR id<>?))
                """,Long.class,id,id,id,approvedRequest,approvedRequest)>0) {
            throw new IllegalStateException("Đăng ký đã có điểm, điểm danh hoặc yêu cầu đang chờ xử lý.");
        }
        if (sql.queryForObject("""
                SELECT COUNT(*) FROM lich_hoc target
                JOIN lich_hoc old ON old.lesson_date=target.lesson_date
                    AND old.start_time<target.end_time AND old.end_time>target.start_time
                JOIN dang_ky_hoc_phan e ON e.class_id=old.class_id
                WHERE target.class_id=? AND e.student_id=? AND e.id<>?
                  AND target.status<>'CANCELLED' AND old.status<>'CANCELLED'
                  AND e.status IN ('CONFIRMED','COMPLETED')
                """,Long.class,target,studentId,id)>0) throw new IllegalStateException("Lớp nhận trùng lịch của học viên.");

        sql.update("UPDATE dang_ky_hoc_phan SET class_id=?,status='CONFIRMED' WHERE id=?",target,id);
        sql.update("""
                UPDATE don_thanh_toan SET class_id=?,status='ENROLLED' WHERE invoice_id=?
                AND status IN ('ENROLLED','PAID_PENDING_ASSIGNMENT')
                """,
                target,current.get("invoiceId"));
        notifications.notifyStudent(studentId.toString(),"Bạn đã được xếp vào lớp " + destination.get("class_code") + ".");
    }

    private Map<String, Object> registration(String id) {
        return sql.queryForList(REGISTRATION + " WHERE e.id=?",id).stream().findFirst().orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy đăng ký."));
    }

    private void requireAssignable(Map<String, Object> row) {
        if (!"ACTIVE".equals(row.get("courseStatus"))) throw new IllegalStateException("Khóa học đã ngừng đăng ký.");
        Object before = row.get("beforeStart");
        boolean canTransfer = Objects.equals(row.get("status"),"CONFIRMED") && row.get("finalizedAt")==null
                && (Boolean.TRUE.equals(before) || before instanceof Number n && n.intValue()==1);
        if (!Objects.equals(row.get("invoiceStatus"),"PAID") || !(waiting(row) || canTransfer)) {
            throw new IllegalStateException("Đăng ký chưa thanh toán đủ hoặc đã qua thời điểm được xếp lớp.");
        }
    }

    private boolean waiting(Map<String,Object> row) {
        return "PAID_PENDING_ASSIGNMENT".equals(row.get("status"));
    }
}
