package vn.edu.center.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class StudentRequestService {
    private final JdbcTemplate sql;
    private final NotificationService notifications;
    private final CashShiftService shifts;
    private final StaffEnrollmentService staff;
    private static final String REQUESTS = """
            SELECT r.id, r.enrollment_id AS enrollmentId, r.kind, r.reason, r.status,
                   r.created_at AS createdAt, r.review_note AS reviewNote, r.reviewed_by AS reviewedBy,
                   r.reviewed_at AS reviewedAt, r.paid_amount AS paidAmount,
                   r.remaining_value AS remainingValue, r.total_lessons AS totalLessons,
                   r.elapsed_lessons AS elapsedLessons, e.student_id AS studentId, COALESCE(source.class_code,c.class_code) AS classCode,
                   target.class_code AS targetClassCode, course.name AS courseName,
                   u.full_name AS fullName, u.phone AS studentPhone, CONCAT('HD', i.invoice_number) AS invoiceCode,
                   f.note AS refundNote, f.created_at AS refundedAt
            FROM yeu_cau_hoc_vien r JOIN dang_ky_hoc_phan e ON e.id = r.enrollment_id
            LEFT JOIN lop_hoc c ON c.id = e.class_id JOIN hoc_vien s ON s.id = e.student_id
            JOIN nguoi_dung u ON u.id = s.user_id
            JOIN chi_tiet_hoa_don d ON d.enrollment_id = e.id JOIN hoa_don i ON i.id = d.invoice_id
            LEFT JOIN hoc_phan module ON module.id=c.module_id
            LEFT JOIN khoa_hoc course ON course.id=COALESCE(e.course_id,module.course_id)
            LEFT JOIN lop_hoc source ON source.id=r.source_class_id
            LEFT JOIN lop_hoc target ON target.id=r.target_class_id
            LEFT JOIN hoan_tien_demo f ON f.request_id = r.id
            """;

    public StudentRequestService(JdbcTemplate sql, NotificationService notifications, CashShiftService shifts, StaffEnrollmentService staff) {
        this.sql = sql;
        this.notifications = notifications;
        this.shifts = shifts;
        this.staff = staff;
    }

    public List<Map<String, Object>> studentRequests(String student) {
        return sql.queryForList(REQUESTS + " WHERE e.student_id = ? ORDER BY r.created_at DESC, r.id", student);
    }

    public List<Map<String, Object>> trainingRequests() {
        return sql.queryForList(REQUESTS + " ORDER BY (r.status = 'PENDING') DESC, r.created_at DESC, r.id");
    }

    public List<Map<String, Object>> refunds() {
        return sql.queryForList(REQUESTS + """
                 WHERE r.kind = 'CANCEL' AND r.status IN ('APPROVED', 'REFUNDED')
                 ORDER BY (r.status = 'APPROVED') DESC, r.created_at DESC, r.id
                """);
    }

    void queueCourseRefunds(String courseId) {
        String reason = "Khóa học ngừng hoạt động - Hoàn tiền 100%";
        var registrations = sql.queryForList("""
                SELECT e.id,e.student_id,h.id AS invoiceId,
                       LEAST(h.total_paid,COALESCE((SELECT SUM(g.amount) FROM giao_dich g
                          WHERE g.invoice_id=h.id AND g.status='SUCCESS'),0)) AS received,
                       COALESCE((SELECT SUM(f.amount) FROM hoan_tien_demo f WHERE f.invoice_id=h.id),0) AS refunded
                FROM dang_ky_hoc_phan e
                LEFT JOIN lop_hoc c ON c.id=e.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
                JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id JOIN hoa_don h ON h.id=d.invoice_id
                WHERE COALESCE(e.course_id,m.course_id)=? AND h.status='PAID' AND h.total_paid>0
                  AND (e.status='PAID_PENDING_ASSIGNMENT'
                    OR (c.status='CANCELLED' AND e.status IN ('CONFIRMED','CANCELLED','ON_HOLD')))
                ORDER BY e.id
                """,courseId);
        for (var registration : registrations) {
            String id = (String) registration.get("id");
            BigDecimal received = (BigDecimal) registration.get("received");
            BigDecimal balance = received.subtract((BigDecimal) registration.get("refunded"));
            if (balance.signum() <= 0) continue;
            var existing = sql.queryForList("""
                    SELECT id FROM yeu_cau_hoc_vien WHERE enrollment_id=? AND kind='CANCEL'
                      AND status IN ('APPROVED','PENDING')
                    ORDER BY (status='APPROVED') DESC,created_at,id LIMIT 1 FOR UPDATE
                    """,String.class,id);
            String requestId = existing.isEmpty() ? UUID.randomUUID().toString() : existing.getFirst();
            if (existing.isEmpty()) {
                sql.update("""
                        INSERT INTO yeu_cau_hoc_vien
                            (id,enrollment_id,kind,reason,status,reviewed_at,paid_amount,remaining_value)
                        VALUES (?,?,'CANCEL',?,'APPROVED',CURRENT_TIMESTAMP,?,?)
                        """,requestId,id,reason,received,balance);
            } else {
                sql.update("""
                        UPDATE yeu_cau_hoc_vien SET reason=?,status='APPROVED',reviewed_at=CURRENT_TIMESTAMP,
                          paid_amount=?,remaining_value=? WHERE id=?
                        """,reason,received,balance,requestId);
            }
            sql.update("""
                    UPDATE yeu_cau_hoc_vien SET status='REJECTED',review_note=?,reviewed_at=CURRENT_TIMESTAMP
                    WHERE enrollment_id=? AND status='PENDING'
                    """,reason,id);
            sql.update("UPDATE dang_ky_hoc_phan SET status='CANCELLED' WHERE id=?",id);
            sql.update("""
                    UPDATE don_thanh_toan SET status='CANCELLED'
                    WHERE invoice_id=? AND status IN ('PAID_PENDING_ASSIGNMENT','ENROLLED')
                    """,registration.get("invoiceId"));
            notifications.notifyStudent((String) registration.get("student_id"), reason + ". Kế toán sẽ xử lý khoản hoàn.");
        }
    }

    public List<Map<String, Object>> enrollments(String student) {
        return sql.queryForList("""
                SELECT e.id, CASE WHEN e.status='CONFIRMED' THEN c.class_code END AS classCode,
                       k.name AS moduleName, e.status='PAID_PENDING_ASSIGNMENT' AS awaitingClass,
                       (e.status='CONFIRMED' AND c.start_date>CURRENT_DATE AND c.finalized_at IS NULL) AS canTransfer,
                       i.total_paid AS paidAmount,
                       (SELECT COUNT(*) FROM lich_hoc l WHERE l.class_id=c.id AND e.status='CONFIRMED'
                          AND l.status<>'CANCELLED') AS totalLessons,
                       (SELECT COUNT(*) FROM lich_hoc l WHERE l.class_id=c.id AND e.status='CONFIRMED'
                          AND l.status<>'CANCELLED' AND TIMESTAMP(l.lesson_date,l.end_time)<=CURRENT_TIMESTAMP) AS elapsedLessons
                FROM dang_ky_hoc_phan e LEFT JOIN lop_hoc c ON c.id=e.class_id
                LEFT JOIN hoc_phan m ON m.id=c.module_id
                JOIN khoa_hoc k ON k.id=COALESCE(e.course_id,m.course_id)
                JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id JOIN hoa_don i ON i.id=d.invoice_id
                WHERE e.student_id=? AND e.status IN ('CONFIRMED','PAID_PENDING_ASSIGNMENT') AND i.status='PAID'
                ORDER BY k.name, c.class_code
                """, student);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String submit(String student, String enrollmentId, String kind, String reason) {
        var context = lockEnrollment(enrollmentId, student);
        if (context.awaitingClass() && !"CANCEL".equals(kind)) {
            throw new IllegalStateException("Khóa đang chờ xếp lớp chỉ hỗ trợ yêu cầu hủy.");
        }
        boolean transfer = "TRANSFER".equals(kind);
        if (transfer) {
            if (staff.classes(enrollmentId).isEmpty()) throw new IllegalStateException("Chưa có lớp nhận phù hợp.");
        } else {
            eligibility(context);
        }
        if (sql.queryForObject("""
                SELECT COUNT(*) FROM yeu_cau_hoc_vien WHERE enrollment_id = ? AND status = 'PENDING'
                """, Long.class, enrollmentId) > 0) throw new IllegalStateException("Lớp này đã có yêu cầu chờ duyệt.");
        String id = UUID.randomUUID().toString();
        sql.update("INSERT INTO yeu_cau_hoc_vien(id,enrollment_id,kind,reason,source_class_id) VALUES (?,?,?,?,?)",
                id, enrollmentId, kind, reason.strip(), transfer ? context.classId() : null);
        notifications.notifyStudent(student, "Đã tiếp nhận yêu cầu " + (transfer ? "đổi" : "CANCEL".equals(kind) ? "hủy" : "bảo lưu")
                + " lớp " + context.classCode() + ".");
        return id;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void review(String id, String employee, boolean approved, String note, String targetClassId) {
        var request = lockRequest(id);
        String desired = approved ? "APPROVED" : "REJECTED";
        if (!"PENDING".equals(request.get("status"))) {
            if ("TRANSFER".equals(request.get("kind")) && approved &&
                    !java.util.Objects.equals(targetClassId, request.get("target_class_id"))) {
                throw new IllegalStateException("Yêu cầu đã được xử lý. Hãy tải lại danh sách.");
            }
            if (desired.equals(request.get("status")) || (approved && "REFUNDED".equals(request.get("status")))) return;
            throw new IllegalStateException("Yêu cầu đã được xử lý.");
        }
        if ("TRANSFER".equals(request.get("kind"))) {
            reviewTransfer(id, employee, approved, note, targetClassId, request);
            return;
        }
        var context = lockEnrollment((String) request.get("enrollment_id"), null);
        BigDecimal value = null;
        Progress progress = null;
        if (approved) {
            progress = eligibility(context);
            value = context.awaitingClass() ? context.paid() : context.paid().multiply(BigDecimal.valueOf(progress.total() - progress.elapsed()))
                    .divide(BigDecimal.valueOf(progress.total()), 0, RoundingMode.DOWN);
            sql.update("UPDATE dang_ky_hoc_phan SET status = ? WHERE id = ?",
                    "CANCEL".equals(request.get("kind")) ? "CANCELLED" : "ON_HOLD", context.enrollmentId());
            if ("CANCEL".equals(request.get("kind"))) {
                sql.update("""
                        UPDATE don_thanh_toan o SET status='CANCELLED'
                        WHERE o.invoice_id=? AND o.status IN ('PAID_PENDING_ASSIGNMENT','ENROLLED')
                          AND NOT EXISTS (SELECT 1 FROM chi_tiet_hoa_don d JOIN dang_ky_hoc_phan e ON e.id=d.enrollment_id
                            WHERE d.invoice_id=o.invoice_id AND e.status<>'CANCELLED')
                        """, context.invoiceId());
            }
        }
        sql.update("""
                UPDATE yeu_cau_hoc_vien SET status=?, reviewed_by=?, reviewed_at=CURRENT_TIMESTAMP,
                  review_note=?, paid_amount=?, remaining_value=?, total_lessons=?, elapsed_lessons=? WHERE id=?
                """, desired, employee, note.strip(), approved ? context.paid() : null, value,
                progress == null ? null : progress.total(), progress == null ? null : progress.elapsed(), id);
        notifications.notifyStudent(context.studentId(), "Yêu cầu lớp " + context.classCode() + (approved ? " đã được duyệt." : " đã bị từ chối.")
                + (approved && "CANCEL".equals(request.get("kind")) ? " Chờ kế toán xử lý hoàn tiền demo." : ""));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void refund(String id, String employee, String note, String method) {
        var request = lockRequest(id);
        if (!"CANCEL".equals(request.get("kind"))) throw new IllegalStateException("Bảo lưu không phát sinh hoàn tiền.");
        if (!java.util.Set.of("CASH","BANK_TRANSFER").contains(method)) throw new IllegalArgumentException("Phương thức không hợp lệ.");
        if ("REFUNDED".equals(request.get("status"))) {
            String previous=sql.queryForObject("SELECT method FROM hoan_tien_demo WHERE request_id=?",String.class,id);
            if (!method.equals(previous)) throw new IllegalStateException("Khoản hoàn đã được ghi nhận bằng phương thức khác.");
            return;
        }
        if (!"APPROVED".equals(request.get("status"))) throw new IllegalStateException("Chỉ hoàn tiền sau khi đào tạo duyệt hủy.");
        var enrollment = sql.queryForMap("SELECT * FROM dang_ky_hoc_phan WHERE id = ?", request.get("enrollment_id"));
        if (!"CANCELLED".equals(enrollment.get("status"))) throw new IllegalStateException("Đăng ký chưa được hủy.");
        String invoiceId = sql.queryForObject("SELECT invoice_id FROM chi_tiet_hoa_don WHERE enrollment_id = ?",
                String.class, request.get("enrollment_id"));
        var invoice = sql.queryForMap("SELECT * FROM hoa_don WHERE id = ? FOR UPDATE", invoiceId);
        BigDecimal refunded = sql.queryForObject("SELECT COALESCE(SUM(amount),0) FROM hoan_tien_demo WHERE invoice_id=?",
                BigDecimal.class, invoiceId);
        BigDecimal received = sql.queryForObject("""
                SELECT COALESCE(SUM(amount),0) FROM giao_dich WHERE invoice_id=? AND status='SUCCESS'
                """, BigDecimal.class, invoiceId);
        BigDecimal amount = (BigDecimal) request.get("remaining_value");
        if (amount == null || amount.signum() < 0 || amount.compareTo(received.subtract(refunded)) > 0
                || amount.compareTo(((BigDecimal) invoice.get("total_paid")).subtract(refunded)) > 0) {
            throw new IllegalStateException("Khoản hoàn vượt số tiền thực thu còn lại.");
        }
        sql.update("""
                INSERT INTO hoan_tien_demo(id,request_id,invoice_id,amount,employee_id,note,shift_id,method) VALUES (?,?,?,?,?,?,?,?)
                """, UUID.randomUUID().toString(), id, invoiceId, amount, employee, note.strip(),"CASH".equals(method) ? shifts.openShiftId(employee) : null,method);
        sql.update("UPDATE yeu_cau_hoc_vien SET status='REFUNDED' WHERE id=?", id);
        notifications.notifyStudent((String) enrollment.get("student_id"), "Đã ghi nhận hoàn tiền demo "
                + amount.toPlainString() + " ₫ cho yêu cầu " + id + ".");
    }

    private void reviewTransfer(String id, String employee, boolean approved, String note,
            String target, Map<String, Object> request) {
        String enrollment = (String) request.get("enrollment_id");
        String source = (String) request.get("source_class_id");
        if (approved) {
            if (source.equals(target)) throw new IllegalArgumentException("Hãy chọn lớp khác lớp hiện tại.");
            staff.assign(enrollment, source, target, id);
        }
        sql.update("""
                UPDATE yeu_cau_hoc_vien SET status=?, reviewed_by=?, reviewed_at=CURRENT_TIMESTAMP,
                    review_note=?, target_class_id=? WHERE id=?
                """, approved ? "APPROVED" : "REJECTED", employee, note.strip(), approved ? target : null, id);
        if (!approved) {
            String student = sql.queryForObject("SELECT student_id FROM dang_ky_hoc_phan WHERE id=?", String.class, enrollment);
            notifications.notifyStudent(student, "Yêu cầu đổi lớp đã bị từ chối.");
        }
    }

    private Map<String, Object> lockRequest(String id) {
        return sql.queryForList("SELECT * FROM yeu_cau_hoc_vien WHERE id=? FOR UPDATE", id)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Context lockEnrollment(String id, String owner) {
        var initial = sql.queryForList("SELECT student_id,class_id FROM dang_ky_hoc_phan WHERE id=?", id)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String studentId = (String) initial.get("student_id");

        if (owner != null && !owner.equals(studentId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        sql.queryForList("SELECT id FROM hoc_vien WHERE id=? FOR UPDATE", studentId);
        var enrollment = sql.queryForMap("SELECT * FROM dang_ky_hoc_phan WHERE id=? FOR UPDATE", id);
        boolean awaitingClass = "PAID_PENDING_ASSIGNMENT".equals(enrollment.get("status"));
        if (!awaitingClass && !"CONFIRMED".equals(enrollment.get("status"))) {
            throw new IllegalStateException("Đăng ký không còn hiệu lực.");
        }
        String classId = awaitingClass ? null : (String) enrollment.get("class_id");
        String classCode = awaitingClass
                ? sql.queryForObject("""
                        SELECT k.name FROM dang_ky_hoc_phan e LEFT JOIN lop_hoc c ON c.id=e.class_id
                        LEFT JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=COALESCE(e.course_id,m.course_id)
                        WHERE e.id=?
                        """, String.class, id)
                : sql.queryForObject("SELECT class_code FROM lop_hoc WHERE id=? FOR UPDATE", String.class, classId);
        String invoiceId = sql.queryForObject("SELECT invoice_id FROM chi_tiet_hoa_don WHERE enrollment_id=?",
                String.class, id);
        var invoice = sql.queryForMap("SELECT * FROM hoa_don WHERE id=? FOR UPDATE", invoiceId);
        if (!"PAID".equals(invoice.get("status"))) throw new IllegalStateException("Học phí chưa thanh toán đủ.");
        BigDecimal received = sql.queryForObject("""
                SELECT COALESCE(SUM(amount),0) FROM giao_dich WHERE invoice_id=? AND status='SUCCESS'
                """, BigDecimal.class, invoiceId);
        BigDecimal paid = (BigDecimal) invoice.get("total_paid");
        if (received.compareTo(paid) < 0) throw new IllegalStateException("Cần đối soát số tiền thực thu trước khi gửi yêu cầu.");
        return new Context(id, studentId, classId, classCode, paid, invoiceId, awaitingClass);
    }

    private Progress eligibility(Context context) {
        if (context.awaitingClass()) return new Progress(0, 0);
        var counts = sql.queryForMap("""
                SELECT COUNT(*) AS total,
                  COALESCE(SUM(TIMESTAMP(lesson_date,end_time) <= CURRENT_TIMESTAMP),0) AS elapsed
                FROM lich_hoc WHERE class_id=? AND status <> 'CANCELLED'
                """, context.classId());
        long total = ((Number) counts.get("total")).longValue();
        long elapsed = ((Number) counts.get("elapsed")).longValue();
        if (total == 0) throw new IllegalStateException("Lớp chưa có lịch học để tính tỷ lệ đã học.");
        if (elapsed * 2 > total) throw new IllegalStateException("Đã qua hơn 50% số buổi, không đủ điều kiện hủy hoặc bảo lưu.");
        return new Progress(total, elapsed);
    }

    private record Context(String enrollmentId, String studentId, String classId, String classCode, BigDecimal paid, String invoiceId, boolean awaitingClass) {}
    private record Progress(long total, long elapsed) {}
}
