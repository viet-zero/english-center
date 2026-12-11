package vn.edu.center.service;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class WorkQueueService {
    private final JdbcTemplate sql;
    public WorkQueueService(JdbcTemplate sql) { this.sql=sql; }

    public Map<String,Long> counts(String role,String studentId,String employeeId) {
        var result=new LinkedHashMap<String,Long>();
        switch(role) {
            case "STUDENT" -> result.put("history",count("""
                    SELECT COUNT(DISTINCT o.order_code) FROM don_thanh_toan o
                    WHERE o.student_id=? AND o.status='PENDING'
                      AND (o.provider<>'SEPAY' OR o.transfer_reported_at IS NOT NULL
                           OR o.checkout_expires_at IS NULL OR o.checkout_expires_at>CURRENT_TIMESTAMP(6))
                    """,studentId));
            case "TEACHER" -> {
                result.put("teach",count("""
                        SELECT COUNT(DISTINCT l.id) FROM lich_hoc l JOIN lop_hoc c ON c.id=l.class_id
                        WHERE c.teacher_id=? AND c.finalized_at IS NULL AND c.status<>'CANCELLED'
                          AND l.status<>'CANCELLED' AND TIMESTAMP(l.lesson_date,l.end_time)<(SELECT business_now FROM class_business_time bt WHERE bt.class_id=l.class_id)
                          AND EXISTS(SELECT 1 FROM dang_ky_hoc_phan e WHERE e.class_id=c.id AND e.status='CONFIRMED'
                            AND NOT EXISTS(SELECT 1 FROM diem_danh a WHERE a.lesson_id=l.id AND a.enrollment_id=e.id))
                        """,employeeId));
                result.put("results",count("""
                        SELECT COUNT(DISTINCT c.id) FROM lop_hoc c
                        WHERE c.teacher_id=? AND c.status<>'CANCELLED' AND c.finalized_at IS NULL
                          AND c.submitted_at IS NULL AND c.end_date<=DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id))
                          AND EXISTS(SELECT 1 FROM dang_ky_hoc_phan e WHERE e.class_id=c.id AND e.status IN ('CONFIRMED','COMPLETED','FAILED'))
                          AND NOT EXISTS(SELECT 1 FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED'
                            AND TIMESTAMP(l.lesson_date,l.end_time)>(SELECT business_now FROM class_business_time bt WHERE bt.class_id=l.class_id))
                          AND NOT EXISTS(SELECT 1 FROM lich_thi x WHERE x.class_id=c.id AND x.ends_at>(SELECT business_now FROM class_business_time bt WHERE bt.class_id=x.class_id))
                        """,employeeId));
            }
            case "TRAINING_STAFF" -> {
                result.put("registrations",count("""
                        SELECT COUNT(DISTINCT o.order_code) FROM don_thanh_toan o
                        WHERE o.provider='COUNTER' AND o.status='PENDING' AND o.checkout_url IS NULL
                          AND o.transfer_reported_at IS NULL
                        """));
                result.put("placement",count("""
                        SELECT COUNT(DISTINCT e.id) FROM dang_ky_hoc_phan e
                        JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id JOIN hoa_don h ON h.id=d.invoice_id
                        JOIN hoc_vien s ON s.id=e.student_id AND s.status='ACTIVE'
                        WHERE e.status='PAID_PENDING_ASSIGNMENT' AND h.status='PAID'
                        """));
                result.put("requests",count("SELECT COUNT(DISTINCT id) FROM yeu_cau_hoc_vien WHERE status='PENDING'"));
                result.put("results",count("""
                        SELECT COUNT(DISTINCT c.id) FROM lop_hoc c
                        WHERE c.status<>'CANCELLED' AND c.finalized_at IS NULL AND c.end_date<=DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id))
                          AND EXISTS(SELECT 1 FROM lich_thi x WHERE x.class_id=c.id AND x.exam_kind='FINAL')
                          AND NOT EXISTS(SELECT 1 FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED'
                            AND TIMESTAMP(l.lesson_date,l.end_time)>(SELECT business_now FROM class_business_time bt WHERE bt.class_id=l.class_id))
                          AND NOT EXISTS(SELECT 1 FROM lich_thi x WHERE x.class_id=c.id AND x.ends_at>(SELECT business_now FROM class_business_time bt WHERE bt.class_id=x.class_id))
                        """));
                result.put("exams",count("""
                        SELECT COUNT(DISTINCT x.id) FROM lich_thi x JOIN lop_hoc c ON c.id=x.class_id
                        WHERE c.status<>'CANCELLED' AND c.finalized_at IS NULL AND x.exam_format='ONSITE'
                          AND x.starts_at>(SELECT business_now FROM class_business_time bt WHERE bt.class_id=x.class_id)
                          AND NOT EXISTS(SELECT 1 FROM giam_thi_ky_thi g WHERE g.exam_id=x.id)
                        """));
            }
            case "ACCOUNTANT" -> {
                result.put("payment",count("SELECT COUNT(DISTINCT reference) FROM bien_nhan_thanh_toan WHERE reason IS NOT NULL AND resolution IS NULL"));
                result.put("requests",count(new DemoScopeService(sql).scopeRead("""
                        SELECT COUNT(DISTINCT r.id) FROM yeu_cau_hoc_vien r
                        JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id
                        WHERE r.kind='CANCEL' AND r.status='APPROVED'
                        """,false)));
                result.put("online",count("SELECT COUNT(DISTINCT reference) FROM sepay_su_kien WHERE status='UNMATCHED'"));
            }
            case "ADMIN" -> result.put("accounts",count("SELECT COUNT(DISTINCT id) FROM tai_khoan WHERE status='LOCKED'"));
            default -> throw new IllegalArgumentException("Unknown role");
        }
        return result;
    }

    private long count(String query,Object... args) {
        Long value=sql.queryForObject(query,Long.class,args);
        return value==null ? 0 : value;
    }
}
