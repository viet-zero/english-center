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
                   h.status AS invoiceStatus, h.id AS invoiceId, h.total_paid AS paidAmount,
                   (c.start_date>CURRENT_DATE) AS beforeStart
            FROM dang_ky_hoc_phan e JOIN hoc_vien s ON s.id=e.student_id
            JOIN nguoi_dung u ON u.id=s.user_id JOIN lop_hoc c ON c.id=e.class_id
            JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc co ON co.id=m.course_id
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

    public EnrollmentService.Checkout openCounter(String studentId,String classId,String shift,String creator) {
        return enrollments.openCounter(studentId,classId,shift,creator);
    }

    public List<Map<String, Object>> students(String term) {
        String q = term.strip();
        if (q.length()<2 || q.length()>100) return List.of();
        String phone = q.matches("[+0-9 .()-]+") ? q.replaceAll("\\D", "") : "";
        return sql.queryForList("""
                SELECT s.id,s.student_code AS studentCode,u.full_name AS fullName,u.phone
                FROM hoc_vien s JOIN nguoi_dung u ON u.id=s.user_id
                WHERE LOCATE(CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci,
                             CONVERT(u.full_name USING utf8mb4) COLLATE utf8mb4_0900_ai_ci)>0
                   OR (?<>'' AND LOCATE(?,REGEXP_REPLACE(COALESCE(u.phone,''),'[^0-9]',''))>0)
                ORDER BY (u.phone=?) DESC,u.full_name,s.id LIMIT 5
                """, q, phone, phone, phone);
    }

    public Map<String,Object> search(String term) {
        String q=term.strip();
        if (q.length()<2 || q.length()>100) return Map.of("students",List.of(),"courses",List.of(),"invoices",List.of());
        var courses=sql.queryForList("""
                SELECT id,name FROM khoa_hoc WHERE LOCATE(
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
                SELECT m.course_id AS courseId, COUNT(*) AS pending
                FROM dang_ky_hoc_phan e JOIN lop_hoc c ON c.id=e.class_id JOIN hoc_phan m ON m.id=c.module_id
                WHERE e.status='PAID_PENDING_ASSIGNMENT' GROUP BY m.course_id
                """);
    }

    public List<Map<String, Object>> registrations(String studentId, String courseId, int page) {
        long offset = (Math.max(1L,page)-1)*20;
        String tail = " ORDER BY e.registered_at DESC,e.id DESC LIMIT 20 OFFSET ?";
        if (courseId == null) {
            if (studentId == null || studentId.isBlank()) return sql.queryForList(REGISTRATION + tail, offset);
            return sql.queryForList(REGISTRATION + " WHERE s.id=?" + tail, studentId, offset);
        }
        return sql.queryForList(REGISTRATION + """
                WHERE co.id=? AND e.status='PAID_PENDING_ASSIGNMENT' AND (? IS NULL OR s.id=?)
                """ + tail,courseId,studentId,studentId,offset);
    }

    public List<Map<String, Object>> classes(String id) {
        var registration = registration(id);
        requireAssignable(registration);
        return sql.queryForList("""
                SELECT c.id,c.class_code AS classCode,c.start_date AS starts,
                       c.max_students-(SELECT COUNT(*) FROM dang_ky_hoc_phan e WHERE e.class_id=c.id
                           AND e.status IN ('CONFIRMED','COMPLETED')) AS remaining,
                       (SELECT GROUP_CONCAT(DISTINCT CASE WHEN l.start_time<'12:00:00' THEN 'MORNING'
                            WHEN l.start_time<'17:00:00' THEN 'AFTERNOON' ELSE 'EVENING' END)
                        FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS shifts
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id
                WHERE m.course_id=? AND m.status='ACTIVE' AND (? OR c.id<>?) AND c.status='OPEN'
                  AND c.finalized_at IS NULL AND c.start_date>CURRENT_DATE
                  AND NOT EXISTS (SELECT 1 FROM dang_ky_hoc_phan e WHERE e.student_id=? AND e.class_id=c.id AND e.id<>?)
                HAVING remaining>0 ORDER BY c.start_date,c.class_code
                """,registration.get("courseId"),waiting(registration),registration.get("classId"),registration.get("studentId"),id);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void assign(String id, String expected, String target) {
        assign(id, expected, target, null);
    }

    void assign(String id, String expected, String target, String approvedRequest) {
        if (expected == null || target == null || target.isBlank()) {
            throw new IllegalArgumentException("Hãy chọn lớp nhận.");
        }
        var initial = registration(id);
        Object studentId = initial.get("studentId");
        sql.queryForMap("SELECT id FROM hoc_vien WHERE id=? FOR UPDATE",studentId);
        var locked = sql.queryForMap("SELECT class_id,status FROM dang_ky_hoc_phan WHERE id=? FOR UPDATE",id);
        if (target.equals(locked.get("class_id")) && "CONFIRMED".equals(locked.get("status"))) return;
        if (!expected.equals(locked.get("class_id"))) {
            throw new IllegalStateException("Đăng ký đã đổi lớp. Hãy tải lại danh sách.");
        }
        String first = expected.compareTo(target) < 0 ? expected : target;
        String second = first.equals(expected) ? target : expected;
        sql.queryForList("SELECT id FROM lop_hoc WHERE id=? FOR UPDATE",first);
        if (!first.equals(second)) sql.queryForList("SELECT id FROM lop_hoc WHERE id=? FOR UPDATE",second);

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
                SELECT COUNT(*) FROM lich_hoc
                WHERE class_id=? AND status<>'CANCELLED' AND
                    (CASE WHEN start_time<'12:00:00' THEN 'MORNING'
                          WHEN start_time<'17:00:00' THEN 'AFTERNOON' ELSE 'EVENING' END)=?
                """,Long.class,target,current.get("preferredShift"))==0) {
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
