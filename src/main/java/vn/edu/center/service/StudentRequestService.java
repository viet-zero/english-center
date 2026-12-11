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
    private final StaffEnrollmentService staff;
    private final EnrollmentService enrollmentService;
    private static final String REQUESTS = """
            SELECT r.id, r.enrollment_id AS enrollmentId, r.kind, r.reason, r.status,
                   r.created_at AS createdAt, r.review_note AS reviewNote, r.reviewed_by AS reviewedBy,
                   r.reviewed_at AS reviewedAt, r.paid_amount AS paidAmount,
                   r.remaining_value AS remainingValue, r.total_lessons AS totalLessons,
                   r.elapsed_lessons AS elapsedLessons, e.student_id AS studentId, COALESCE(source.class_code,c.class_code) AS classCode,
                   target.class_code AS targetClassCode, course.name AS courseName,
                   tr.remaining_value AS creditRemaining, tr.expires_at AS creditExpiresAt,
                   targetCourse.name AS targetCourseName,
                   (SELECT use_credit.amount FROM su_dung_bao_luu use_credit WHERE use_credit.request_id=r.id) AS retainedUsed,
                   u.full_name AS fullName, u.phone AS studentPhone, CONCAT('HD',LPAD(i.invoice_number,2,'0')) AS invoiceCode,
                   f.amount AS refundedAmount, f.method AS refundMethod, f.note AS refundNote, f.created_at AS refundedAt
            FROM yeu_cau_hoc_vien r JOIN dang_ky_hoc_phan e ON e.id = r.enrollment_id
            LEFT JOIN lop_hoc c ON c.id = e.class_id JOIN hoc_vien s ON s.id = e.student_id
            JOIN nguoi_dung u ON u.id = s.user_id
            JOIN chi_tiet_hoa_don d ON d.enrollment_id = e.id JOIN hoa_don i ON i.id = d.invoice_id
            LEFT JOIN hoc_phan module ON module.id=c.module_id
            LEFT JOIN lop_hoc source ON source.id=r.source_class_id
            LEFT JOIN hoc_phan sourceModule ON sourceModule.id=source.module_id
            LEFT JOIN khoa_hoc course ON course.id=COALESCE(e.course_id,module.course_id,sourceModule.course_id)
            LEFT JOIN lop_hoc target ON target.id=r.target_class_id
            LEFT JOIN gia_tri_bao_luu tr ON tr.id=r.retention_id
            LEFT JOIN khoa_hoc targetCourse ON targetCourse.id=r.target_course_id
            LEFT JOIN hoan_tien_demo f ON f.request_id = r.id
            """;

    public StudentRequestService(JdbcTemplate sql, NotificationService notifications, StaffEnrollmentService staff, EnrollmentService enrollmentService) {
        this.sql = sql;
        this.notifications = notifications;
        this.staff = staff;
        this.enrollmentService = enrollmentService;
    }

    public List<Map<String, Object>> studentRequests(String student) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead(REQUESTS + " WHERE e.student_id = ? ORDER BY r.created_at DESC, r.id",false), student);
    }

    public List<Map<String, Object>> trainingRequests() {
        return sql.queryForList(new DemoScopeService(sql).scopeRead(REQUESTS + " ORDER BY (r.status = 'PENDING') DESC, r.created_at DESC, r.id",false));
    }

    public List<Map<String, Object>> refunds() {
        return sql.queryForList(new DemoScopeService(sql).scopeRead(REQUESTS + """
                 WHERE r.kind = 'CANCEL' AND r.status IN ('APPROVED', 'REFUNDED')
                 ORDER BY (r.status = 'APPROVED') DESC, r.created_at DESC, r.id
                """,false));
    }

    void queueCourseRefunds(String courseId) {
        String reason = "Khóa học ngừng hoạt động - Hoàn tiền 100%";
        var registrations = sql.queryForList(new DemoScopeService(sql).scopeRead("""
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
                """,false),courseId);
        for (var registration : registrations) {
            String id = (String) registration.get("id");
            BigDecimal received = (BigDecimal) registration.get("received");
            BigDecimal balance = received.subtract((BigDecimal) registration.get("refunded"));
            if (balance.signum() <= 0) continue;
            var existing = sql.queryForList(new DemoScopeService(sql).scopeRead("""
                    SELECT id FROM yeu_cau_hoc_vien WHERE enrollment_id=? AND kind='CANCEL'
                      AND status IN ('APPROVED','PENDING')
                    ORDER BY (status='APPROVED') DESC,created_at,id LIMIT 1 FOR UPDATE
                    """,false),String.class,id);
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
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT e.id, CASE WHEN e.status='CONFIRMED' THEN c.class_code END AS classCode,
                       k.name AS moduleName, e.status='PAID_PENDING_ASSIGNMENT' AS awaitingClass,
                       (e.status='CONFIRMED' AND c.start_date>DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id)) AND c.finalized_at IS NULL) AS canTransfer,
                       (e.status='PAID_PENDING_ASSIGNMENT' OR (e.status='CONFIRMED'
                         AND (SELECT COUNT(*) FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED')>0
                         AND (SELECT COALESCE(SUM(TIMESTAMP(l.lesson_date,l.end_time)<=(SELECT business_now FROM class_business_time bt WHERE bt.class_id=l.class_id)),0)*100
                              <=(SELECT max_elapsed_percent FROM cau_hinh_bao_luu WHERE id=1)*
                                (SELECT COUNT(*) FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED')
                              FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED'))) AS canCancelRequest,
                       (e.status='CONFIRMED'
                         AND (SELECT COUNT(*) FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED')>0
                         AND (SELECT COALESCE(SUM(TIMESTAMP(l.lesson_date,l.end_time)<=(SELECT business_now FROM class_business_time bt WHERE bt.class_id=l.class_id)),0)*100
                              <=(SELECT max_elapsed_percent FROM cau_hinh_bao_luu WHERE id=1)*
                                (SELECT COUNT(*) FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED')
                              FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED')) AS canHoldRequest,
                       i.total_paid AS paidAmount,
                       (SELECT COUNT(*) FROM lich_hoc l WHERE l.class_id=c.id AND e.status='CONFIRMED'
                          AND l.status<>'CANCELLED') AS totalLessons,
                       (SELECT COUNT(*) FROM lich_hoc l WHERE l.class_id=c.id AND e.status='CONFIRMED'
                          AND l.status<>'CANCELLED' AND TIMESTAMP(l.lesson_date,l.end_time)<=(SELECT business_now FROM class_business_time bt WHERE bt.class_id=l.class_id)) AS elapsedLessons,
                       CASE WHEN e.status='PAID_PENDING_ASSIGNMENT' THEN i.total_paid
                         WHEN (SELECT COUNT(*) FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED')>0 THEN
                           FLOOR(i.total_paid * ((SELECT COUNT(*) FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED')
                             -(SELECT COUNT(*) FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED'
                               AND TIMESTAMP(l.lesson_date,l.end_time)<=(SELECT business_now FROM class_business_time bt WHERE bt.class_id=l.class_id)))
                             /(SELECT COUNT(*) FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED'))
                         ELSE NULL END AS estimatedRequestValue
                FROM dang_ky_hoc_phan e LEFT JOIN lop_hoc c ON c.id=e.class_id
                LEFT JOIN hoc_phan m ON m.id=c.module_id
                JOIN khoa_hoc k ON k.id=COALESCE(e.course_id,m.course_id)
                JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id JOIN hoa_don i ON i.id=d.invoice_id
                WHERE e.student_id=? AND e.status IN ('CONFIRMED','PAID_PENDING_ASSIGNMENT') AND i.status='PAID'
                ORDER BY k.name, c.class_code
                """,false), student);
    }

    public List<Map<String,Object>> studentTransferClasses(String student,String enrollmentId) {
        var owner=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT e.id FROM dang_ky_hoc_phan e JOIN lop_hoc c ON c.id=e.class_id
                WHERE e.id=? AND e.student_id=? AND e.status='CONFIRMED'
                  AND c.start_date>DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id)) AND c.finalized_at IS NULL
                """,false),String.class,enrollmentId,student);
        if(owner.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return staff.classes(enrollmentId);
    }

    public List<Map<String,Object>> retentionCredits(String student) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT c.id AS retentionId,c.source_enrollment_id AS sourceEnrollmentId,k.name AS courseName,
                       c.original_value AS originalValue,
                       CASE WHEN c.expires_at<=CURRENT_TIMESTAMP THEN 0 ELSE c.remaining_value END AS remainingValue,
                       c.expires_at AS expiresAt,
                       CASE WHEN c.expires_at<=CURRENT_TIMESTAMP THEN 'EXPIRED' ELSE c.status END AS status
                FROM gia_tri_bao_luu c JOIN dang_ky_hoc_phan e ON e.id=c.source_enrollment_id
                LEFT JOIN yeu_cau_hoc_vien r ON r.id=c.source_request_id LEFT JOIN lop_hoc cl ON cl.id=COALESCE(e.class_id,r.source_class_id)
                LEFT JOIN hoc_phan m ON m.id=cl.module_id
                JOIN khoa_hoc k ON k.id=COALESCE(e.course_id,m.course_id)
                WHERE c.student_id=? ORDER BY c.created_at DESC,c.id
                """,false),student);
    }

    public Map<String,Object> retentionAccounting() {
        var credits=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT g.id,g.student_id AS studentId,u.full_name AS fullName,k.name AS sourceCourse,
                       g.original_paid AS originalPaid,g.original_value AS originalValue,
                       COALESCE(used.value,0) AS usedValue,g.created_at AS createdAt,r.reviewed_at AS approvedAt,
                       CASE WHEN g.expires_at<=CURRENT_TIMESTAMP THEN 0 ELSE g.remaining_value END AS remainingValue,
                       g.expires_at AS expiresAt,CASE WHEN g.expires_at<=CURRENT_TIMESTAMP THEN 'EXPIRED' ELSE g.status END AS status
                FROM gia_tri_bao_luu g JOIN hoc_vien s ON s.id=g.student_id JOIN nguoi_dung u ON u.id=s.user_id
                JOIN dang_ky_hoc_phan e ON e.id=g.source_enrollment_id JOIN yeu_cau_hoc_vien r ON r.id=g.source_request_id
                LEFT JOIN (SELECT retention_id,SUM(amount) AS value FROM su_dung_bao_luu GROUP BY retention_id) used ON used.retention_id=g.id
                LEFT JOIN lop_hoc c ON c.id=COALESCE(e.class_id,r.source_class_id)
                LEFT JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=COALESCE(e.course_id,m.course_id)
                ORDER BY g.created_at DESC,g.id
                """,true));
        var uses=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT x.id,x.request_id AS requestId,g.id AS retentionId,u.full_name AS fullName,
                       sourceCourse.name AS sourceCourse,targetCourse.name AS targetCourse,targetCourse.tuition AS targetTuition,
                       x.amount,x.created_at AS usedAt,h.total_due AS invoiceDue,h.total_paid AS invoicePaid,
                       GREATEST(h.total_due-h.total_paid,0) AS remainingReceivable,h.status AS invoiceStatus,
                       CONCAT('HD',LPAD(h.invoice_number,2,'0')) AS invoiceCode
                FROM su_dung_bao_luu x JOIN gia_tri_bao_luu g ON g.id=x.retention_id
                JOIN hoc_vien s ON s.id=g.student_id JOIN nguoi_dung u ON u.id=s.user_id
                JOIN dang_ky_hoc_phan olde ON olde.id=g.source_enrollment_id JOIN yeu_cau_hoc_vien holdRequest ON holdRequest.id=g.source_request_id
                LEFT JOIN lop_hoc oldc ON oldc.id=COALESCE(olde.class_id,holdRequest.source_class_id)
                LEFT JOIN hoc_phan oldm ON oldm.id=oldc.module_id JOIN khoa_hoc sourceCourse ON sourceCourse.id=COALESCE(olde.course_id,oldm.course_id)
                JOIN dang_ky_hoc_phan e ON e.id=x.target_enrollment_id LEFT JOIN lop_hoc c ON c.id=e.class_id
                LEFT JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc targetCourse ON targetCourse.id=COALESCE(e.course_id,m.course_id)
                JOIN hoa_don h ON h.id=x.target_invoice_id ORDER BY x.created_at DESC,x.id
                """,true));
        return Map.of("credits",credits,"uses",uses);
    }

    public List<Map<String,Object>> resumeCourses(String retentionId,String student) {
        var owned=sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM gia_tri_bao_luu WHERE id=? AND student_id=? AND status IN ('AVAILABLE','PARTIAL') AND remaining_value>0 AND expires_at>CURRENT_TIMESTAMP",false),Long.class,retentionId,student);
        if (owned==null || owned==0) throw new IllegalStateException("Giá trị bảo lưu không còn hiệu lực.");
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT id,name,tuition AS tuitionAmount,
                       LEAST(tuition,(SELECT remaining_value FROM gia_tri_bao_luu WHERE id=?)) AS offsetAmount,
                       GREATEST(tuition-(SELECT remaining_value FROM gia_tri_bao_luu WHERE id=?),0) AS amountDue
                FROM khoa_hoc WHERE status='ACTIVE' AND catalog_listed=TRUE ORDER BY name
                """,false),retentionId,retentionId);
    }

    public List<Map<String,Object>> resumeClasses(String requestId) {
        var request=sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT enrollment_id,retention_id,target_course_id FROM yeu_cau_hoc_vien WHERE id=? AND kind='RESUME' AND status='PENDING'",false),requestId);
        String student=sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT student_id FROM dang_ky_hoc_phan WHERE id=?",false),String.class,request.get("enrollment_id"));
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT c.id,c.class_code AS classCode,c.start_date AS startDate,c.max_students AS capacity,
                  (SELECT COUNT(*) FROM dang_ky_hoc_phan e WHERE e.class_id=c.id AND e.status IN ('CONFIRMED','COMPLETED','PAID_PENDING_ASSIGNMENT','PENDING_PAYMENT'))
                  +(SELECT COUNT(*) FROM don_thanh_toan o JOIN chi_tiet_hoa_don d ON d.invoice_id=o.invoice_id
                    JOIN dang_ky_hoc_phan e ON e.id=d.enrollment_id WHERE o.class_id=c.id AND o.auto_place=TRUE
                    AND o.status IN ('PENDING','PAID_PENDING_ASSIGNMENT') AND e.class_id IS NULL
                    AND e.status IN ('PENDING_PAYMENT','PAID_PENDING_ASSIGNMENT')) AS occupied,
                  k.name AS courseName
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
                WHERE m.course_id=? AND k.status='ACTIVE' AND m.status='ACTIVE' AND c.status='OPEN'
                  AND c.finalized_at IS NULL AND c.start_date>DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id))
                  AND (k.entry_score IS NULL OR EXISTS(SELECT 1 FROM hoc_vien s WHERE s.id=? AND s.entrance_score>=k.entry_score))
                  AND EXISTS(SELECT 1 FROM hoc_vien s JOIN tai_khoan a ON a.user_id=s.user_id AND a.status='ACTIVE' WHERE s.id=? AND s.status='ACTIVE')
                  AND (SELECT COUNT(*) FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED')>0
                  AND NOT EXISTS(SELECT 1 FROM dang_ky_hoc_phan other
                    WHERE other.student_id=? AND other.class_id=c.id AND other.id<>?)
                  AND NOT EXISTS(SELECT 1 FROM lich_hoc a JOIN lich_hoc b ON a.lesson_date=b.lesson_date
                    AND a.start_time<b.end_time AND a.end_time>b.start_time JOIN dang_ky_hoc_phan other ON other.class_id=b.class_id
                    WHERE a.class_id=c.id AND other.student_id=? AND other.status IN ('CONFIRMED','COMPLETED')
                      AND a.status<>'CANCELLED' AND b.status<>'CANCELLED')
                HAVING occupied<capacity ORDER BY c.start_date,c.class_code
                """,false),request.get("target_course_id"),student,student,student,request.get("enrollment_id"),student);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String submitResume(String student,String retentionId,String courseId,String reason) {
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM hoc_vien WHERE id=? FOR UPDATE",false),student);
        var credit=sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT * FROM gia_tri_bao_luu WHERE id=? AND student_id=? FOR UPDATE",false),retentionId,student)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!List.of("AVAILABLE","PARTIAL").contains(credit.get("status")) || ((BigDecimal)credit.get("remaining_value")).signum()<=0
                || !sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT expires_at>CURRENT_TIMESTAMP FROM gia_tri_bao_luu WHERE id=?",false),Boolean.class,retentionId))
            throw new IllegalStateException("Giá trị bảo lưu đã hết hạn hoặc đã sử dụng hết.");
        if (sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM khoa_hoc WHERE id=? AND status='ACTIVE' AND catalog_listed=TRUE",false),Long.class,courseId)==0)
            throw new IllegalArgumentException("Khóa học không nhận đăng ký.");
        if (sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM yeu_cau_hoc_vien WHERE enrollment_id=? AND status='PENDING'",false),Long.class,credit.get("source_enrollment_id"))>0)
            throw new IllegalStateException("Đăng ký này đã có yêu cầu đang chờ duyệt.");
        String id=UUID.randomUUID().toString();
        sql.update("INSERT INTO yeu_cau_hoc_vien(id,enrollment_id,kind,reason,retention_id,target_course_id) VALUES (?,?,'RESUME',?,?,?)",
                id,credit.get("source_enrollment_id"),reason.strip(),retentionId,courseId);
        notifications.notifyRole("TRAINING_STAFF","student-resume-request:"+id,"REQUEST","Có yêu cầu học trở lại cần xét duyệt.","requests");
        notifications.notifyStudent(student,"resume-request:"+id,"REQUEST","Đã tiếp nhận yêu cầu học trở lại.","requests");
        return id;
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
        if (sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT COUNT(*) FROM yeu_cau_hoc_vien WHERE enrollment_id = ? AND status = 'PENDING'
                """,false), Long.class, enrollmentId) > 0) throw new IllegalStateException("Lớp này đã có yêu cầu chờ duyệt.");
        String id = UUID.randomUUID().toString();
        sql.update("INSERT INTO yeu_cau_hoc_vien(id,enrollment_id,kind,reason,source_class_id) VALUES (?,?,?,?,?)",
                id, enrollmentId, kind, reason.strip(), transfer || "HOLD".equals(kind) ? context.classId() : null);
        notifications.notifyStudent(student, "Đã tiếp nhận yêu cầu " + (transfer ? "đổi" : "CANCEL".equals(kind) ? "hủy" : "bảo lưu")
                + " lớp " + context.classCode() + ".");
        notifications.notifyRole("TRAINING_STAFF","student-request:"+id,"REQUEST","Có yêu cầu học viên mới cần xét duyệt.","requests");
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
        if ("RESUME".equals(request.get("kind"))) {
            reviewResume(id,employee,approved,note,targetClassId,request);
            return;
        }
        var context = lockEnrollment((String) request.get("enrollment_id"), null);
        BigDecimal value = null;
        Progress progress = null;
        if (approved) {
            progress = eligibility(context);
            value = context.awaitingClass() ? context.paid() : RetentionMath.retainedValue(context.paid(),progress.total(),progress.elapsed());
            if ("HOLD".equals(request.get("kind")) && sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM gia_tri_bao_luu WHERE source_enrollment_id=?",false),Long.class,context.enrollmentId())>0)
                throw new IllegalStateException("Đăng ký này đã được bảo lưu trước đó.");
            sql.update("UPDATE dang_ky_hoc_phan SET status = ?,class_id=CASE WHEN ?='HOLD' THEN NULL ELSE class_id END WHERE id = ?",
                    "CANCEL".equals(request.get("kind")) ? "CANCELLED" : "ON_HOLD",request.get("kind"), context.enrollmentId());
            if ("HOLD".equals(request.get("kind"))) sql.update("UPDATE don_thanh_toan SET status='CANCELLED',class_id=NULL WHERE invoice_id=? AND status='ENROLLED'",context.invoiceId());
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
        if (approved && "CANCEL".equals(request.get("kind"))) {
            notifications.notifyRole("ACCOUNTANT", "refund-approved:"+id, "REQUEST",
                    "Yêu cầu hoàn tiền lớp " + context.classCode() + " đã được Đào tạo duyệt.", "requests");
        }
        if (approved && "HOLD".equals(request.get("kind"))) {
            sql.update("""
                    INSERT INTO gia_tri_bao_luu(id,source_enrollment_id,source_request_id,student_id,original_paid,original_value,remaining_value,expires_at)
                    SELECT ?,?,?,e.student_id,?,?,?,DATE_ADD(CURRENT_TIMESTAMP,INTERVAL (SELECT validity_months FROM cau_hinh_bao_luu WHERE id=1) MONTH)
                    FROM dang_ky_hoc_phan e WHERE e.id=?
                    """,UUID.randomUUID().toString(),context.enrollmentId(),id,context.paid(),value,value,context.enrollmentId());
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void refund(String id, String employee, String note, String method) {
        var request = lockRequest(id);
        if (!"CANCEL".equals(request.get("kind"))) throw new IllegalStateException("Bảo lưu không phát sinh hoàn tiền.");
        if (!java.util.Set.of("CASH","BANK_TRANSFER").contains(method)) throw new IllegalArgumentException("Phương thức không hợp lệ.");
        if ("REFUNDED".equals(request.get("status"))) {
            String previous=sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT method FROM hoan_tien_demo WHERE request_id=?",false),String.class,id);
            if (!method.equals(previous)) throw new IllegalStateException("Khoản hoàn đã được ghi nhận bằng phương thức khác.");
            return;
        }
        if (!"APPROVED".equals(request.get("status"))) throw new IllegalStateException("Chỉ hoàn tiền sau khi đào tạo duyệt hủy.");
        var enrollment = sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT * FROM dang_ky_hoc_phan WHERE id = ?",false), request.get("enrollment_id"));
        if(new DemoScopeService(sql).dataset("STUDENT",(String)enrollment.get("student_id"))==null)throw new IllegalStateException("Hoàn tiền giả lập chỉ dành cho dữ liệu demo; giao dịch thật cần đối soát thực tế.");
        if (!"CANCELLED".equals(enrollment.get("status"))) throw new IllegalStateException("Đăng ký chưa được hủy.");
        String invoiceId = sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT invoice_id FROM chi_tiet_hoa_don WHERE enrollment_id = ?",false),
                String.class, request.get("enrollment_id"));
        var invoice = sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT * FROM hoa_don WHERE id = ? FOR UPDATE",false), invoiceId);
        BigDecimal refunded = sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COALESCE(SUM(amount),0) FROM hoan_tien_demo WHERE invoice_id=?",false),
                BigDecimal.class, invoiceId);
        BigDecimal received = sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT COALESCE(SUM(amount),0) FROM giao_dich WHERE invoice_id=? AND status='SUCCESS'
                """,false), BigDecimal.class, invoiceId);
        BigDecimal amount = (BigDecimal) request.get("remaining_value");
        if (amount == null || amount.signum() < 0 || amount.compareTo(received.subtract(refunded)) > 0
                || amount.compareTo(((BigDecimal) invoice.get("total_paid")).subtract(refunded)) > 0) {
            throw new IllegalStateException("Khoản hoàn vượt số tiền thực thu còn lại.");
        }
        sql.update("""
                INSERT INTO hoan_tien_demo(id,request_id,invoice_id,amount,employee_id,note,method) VALUES (?,?,?,?,?,?,?)
                """, UUID.randomUUID().toString(), id, invoiceId, amount, employee, note.strip(),method);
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
            String student = sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT student_id FROM dang_ky_hoc_phan WHERE id=?",false), String.class, enrollment);
            notifications.notifyStudent(student, "Yêu cầu đổi lớp đã bị từ chối.");
        }
    }

    private void reviewResume(String id,String employee,boolean approved,String note,String targetClassId,Map<String,Object> request) {
        String studentId=sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT student_id FROM dang_ky_hoc_phan WHERE id=?",false),String.class,request.get("enrollment_id"));
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM hoc_vien WHERE id=? FOR UPDATE",false),studentId);
        if (!approved) {
            sql.update("UPDATE yeu_cau_hoc_vien SET status='REJECTED',reviewed_by=?,reviewed_at=CURRENT_TIMESTAMP,review_note=? WHERE id=?",employee,note.strip(),id);
            notifications.notifyStudent(studentId,"resume-rejected:"+id,"REQUEST","Yêu cầu học trở lại đã bị từ chối.","requests");
            return;
        }
        String creditId=(String)request.get("retention_id"),courseId=(String)request.get("target_course_id");
        var credit=sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT * FROM gia_tri_bao_luu WHERE id=? FOR UPDATE",false),creditId).stream().findFirst().orElseThrow();
        if (!List.of("AVAILABLE","PARTIAL").contains(credit.get("status")) || ((BigDecimal)credit.get("remaining_value")).signum()<=0
                || !sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT expires_at>CURRENT_TIMESTAMP FROM gia_tri_bao_luu WHERE id=?",false),Boolean.class,creditId))
            throw new IllegalStateException("Giá trị bảo lưu đã hết hạn hoặc được sử dụng hết.");
        if (targetClassId==null || targetClassId.isBlank()) throw new IllegalArgumentException("Hãy chọn lớp học lại.");
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM khoa_hoc WHERE id=? FOR UPDATE",false),courseId);
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM lop_hoc WHERE id=? FOR UPDATE",false),targetClassId);
        var target=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT c.id,c.max_students AS capacity,c.start_date AS startDate,c.status,c.finalized_at AS finalizedAt,
                       m.course_id AS courseId,k.tuition AS tuition
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
                JOIN hoc_vien s ON s.id=? JOIN tai_khoan a ON a.user_id=s.user_id AND a.status='ACTIVE'
                WHERE c.id=? AND m.course_id=? AND m.status='ACTIVE' AND k.status='ACTIVE'
                  AND c.status='OPEN' AND c.finalized_at IS NULL AND c.start_date>DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id))
                  AND s.status='ACTIVE' AND (k.entry_score IS NULL OR s.entrance_score>=k.entry_score) FOR UPDATE
                """,false),studentId,targetClassId,courseId).stream().findFirst().orElseThrow(() -> new IllegalStateException("Lớp không nhận học viên, không đạt điều kiện đầu vào hoặc không thuộc khóa đã chọn."));
        if (sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM lich_hoc WHERE class_id=? AND status<>'CANCELLED'",false),Long.class,targetClassId)==0)
            throw new IllegalStateException("Lớp chưa có lịch học.");
        if (sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT (SELECT COUNT(*) FROM dang_ky_hoc_phan WHERE class_id=? AND status IN ('CONFIRMED','COMPLETED','PAID_PENDING_ASSIGNMENT','PENDING_PAYMENT'))
                     +(SELECT COUNT(*) FROM don_thanh_toan o JOIN chi_tiet_hoa_don d ON d.invoice_id=o.invoice_id
                       JOIN dang_ky_hoc_phan e ON e.id=d.enrollment_id WHERE o.class_id=? AND o.auto_place=TRUE
                       AND o.status IN ('PENDING','PAID_PENDING_ASSIGNMENT') AND e.class_id IS NULL
                       AND e.status IN ('PENDING_PAYMENT','PAID_PENDING_ASSIGNMENT'))
                """,false),Long.class,targetClassId,targetClassId)
                >= ((Number)target.get("capacity")).intValue()) throw new IllegalStateException("Lớp đã hết chỗ.");
        if (sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT COUNT(*) FROM lich_hoc target JOIN lich_hoc other ON target.lesson_date=other.lesson_date
                  AND target.start_time<other.end_time AND target.end_time>other.start_time
                JOIN dang_ky_hoc_phan e ON e.class_id=other.class_id
                WHERE target.class_id=? AND e.student_id=? AND e.status IN ('CONFIRMED','COMPLETED')
                  AND target.status<>'CANCELLED' AND other.status<>'CANCELLED'
                """,false),Long.class,targetClassId,studentId)>0) throw new IllegalStateException("Lịch học bị trùng với lớp khác.");
        BigDecimal balance=(BigDecimal)credit.get("remaining_value"),tuition=(BigDecimal)target.get("tuition");
        RetentionMath.Allocation allocation=RetentionMath.allocate(balance,tuition);
        BigDecimal used=allocation.offset();
        var created=sqlServiceCreate(studentId,courseId,targetClassId,used);
        sql.update("UPDATE gia_tri_bao_luu SET remaining_value=?,status=? WHERE id=?",allocation.remaining(),
                allocation.remaining().signum()==0 ? "EXHAUSTED" : "PARTIAL",creditId);
        sql.update("INSERT INTO su_dung_bao_luu(id,retention_id,request_id,target_enrollment_id,target_invoice_id,amount) VALUES (?,?,?,?,?,?)",
                UUID.randomUUID().toString(),creditId,id,created.enrollmentId(),created.invoiceId(),used);
        sql.update("UPDATE yeu_cau_hoc_vien SET status='APPROVED',reviewed_by=?,reviewed_at=CURRENT_TIMESTAMP,review_note=?,target_class_id=? WHERE id=?",
                employee,note.strip(),targetClassId,id);
        if (created.amountDue().signum()==0) staff.place(created.enrollmentId(),null,targetClassId,employee);
        notifications.notifyStudent(studentId,"resume-approved:"+id,"REQUEST","Yêu cầu học trở lại đã được duyệt. Học phí còn phải đóng: "+created.amountDue().toPlainString()+" ₫.","orders");
        if (created.amountDue().signum()>0) notifications.notifyRole("ACCOUNTANT","retention-receivable:"+id,"PAYMENT",
                "Có hóa đơn học lại đã đối trừ bảo lưu, còn phải thu "+created.amountDue().toPlainString()+" ₫.","requests");
    }

    private EnrollmentService.RetentionOrder sqlServiceCreate(String studentId,String courseId,String classId,BigDecimal used) {
        // The enrollment service creates the invoice/order without recording any fictitious payment.
        return enrollmentService.createRetentionOrder(studentId,courseId,classId,used);
    }

    private Map<String, Object> lockRequest(String id) {
        if(new DemoScopeService(sql).actorDataset()!=null){var en=sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT enrollment_id FROM yeu_cau_hoc_vien WHERE id=?",false),String.class,id);if(!en.isEmpty())new DemoScopeService(sql).actorEnrollment(en.getFirst());}
        return sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT * FROM yeu_cau_hoc_vien WHERE id=? FOR UPDATE",false), id)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Context lockEnrollment(String id, String owner) {
        new DemoScopeService(sql).actorEnrollment(id);
        var initial = sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT student_id,class_id FROM dang_ky_hoc_phan WHERE id=?",false), id)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String studentId = (String) initial.get("student_id");

        if (owner != null && !owner.equals(studentId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM hoc_vien WHERE id=? FOR UPDATE",false), studentId);
        var enrollment = sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT * FROM dang_ky_hoc_phan WHERE id=? FOR UPDATE",false), id);
        boolean awaitingClass = "PAID_PENDING_ASSIGNMENT".equals(enrollment.get("status"));
        if (!awaitingClass && !"CONFIRMED".equals(enrollment.get("status"))) {
            throw new IllegalStateException("Đăng ký không còn hiệu lực.");
        }
        String classId = awaitingClass ? null : (String) enrollment.get("class_id");
        String classCode = awaitingClass
                ? sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                        SELECT k.name FROM dang_ky_hoc_phan e LEFT JOIN lop_hoc c ON c.id=e.class_id
                        LEFT JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=COALESCE(e.course_id,m.course_id)
                        WHERE e.id=?
                        """,false), String.class, id)
                : sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT class_code FROM lop_hoc WHERE id=? FOR UPDATE",false), String.class, classId);
        String invoiceId = sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT invoice_id FROM chi_tiet_hoa_don WHERE enrollment_id=?",false),
                String.class, id);
        var invoice = sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT * FROM hoa_don WHERE id=? FOR UPDATE",false), invoiceId);
        if (!"PAID".equals(invoice.get("status"))) throw new IllegalStateException("Học phí chưa thanh toán đủ.");
        BigDecimal received = sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT COALESCE(SUM(amount),0) FROM giao_dich WHERE invoice_id=? AND status='SUCCESS'
                """,false), BigDecimal.class, invoiceId);
        BigDecimal paid = (BigDecimal) invoice.get("total_paid");
        if (received.compareTo(paid) < 0) throw new IllegalStateException("Cần đối soát số tiền thực thu trước khi gửi yêu cầu.");
        return new Context(id, studentId, classId, classCode, paid, invoiceId, awaitingClass);
    }

    private Progress eligibility(Context context) {
        if (context.awaitingClass()) return new Progress(0, 0);
        var counts = sql.queryForMap(new DemoScopeService(sql).scopeRead("""
                SELECT COUNT(*) AS total,
                  COALESCE(SUM(TIMESTAMP(lesson_date,end_time) <= (SELECT business_now FROM class_business_time bt WHERE bt.class_id=lich_hoc.class_id)),0) AS elapsed
                FROM lich_hoc WHERE class_id=? AND status <> 'CANCELLED'
                """,false), context.classId());
        long total = ((Number) counts.get("total")).longValue();
        long elapsed = ((Number) counts.get("elapsed")).longValue();
        if (total == 0) throw new IllegalStateException("Lớp chưa có lịch học để tính tỷ lệ đã học.");
        int maxPercent=sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT max_elapsed_percent FROM cau_hinh_bao_luu WHERE id=1",false),Integer.class);
        if (!RetentionMath.withinElapsedLimit(total,elapsed,maxPercent)) throw new IllegalStateException("Đã vượt quá tỷ lệ số buổi cho phép bảo lưu/hủy.");
        return new Progress(total, elapsed);
    }

    private record Context(String enrollmentId, String studentId, String classId, String classCode, BigDecimal paid, String invoiceId, boolean awaitingClass) {}
    private record Progress(long total, long elapsed) {}
}
