package vn.edu.center.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.center.entity.Invoice;

public interface InvoiceRepository extends JpaRepository<Invoice, String> {
    @Query(value = "SELECT id FROM hoa_don WHERE invoice_number = :number", nativeQuery = true)
    Optional<String> findIdByNumber(@Param("number") long number);

    @Query(value = "SELECT invoice_number FROM hoa_don WHERE id = :id", nativeQuery = true)
    long findNumberById(@Param("id") String id);

    default String resolveId(String reference) {
        if (reference.matches("(?i)HD[0-9]{1,18}")) {
            return findIdByNumber(Long.parseLong(reference.substring(2))).orElse(reference);
        }
        return reference;
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Invoice e where e.id = :id")
    Optional<Invoice> findLockedById(@Param("id") String id);

    @Query(value="SELECT id FROM hoc_vien WHERE id=(SELECT student_id FROM hoa_don WHERE id=:id) FOR UPDATE",nativeQuery=true)
    Optional<String> lockStudentForInvoice(@Param("id") String id);

    @Query(value="""
            SELECT k.status FROM khoa_hoc k WHERE k.id=(
                SELECT COALESCE(o.course_id,c.course_id)
                FROM don_thanh_toan o LEFT JOIN lop_hoc c ON c.id=o.class_id
                WHERE o.invoice_id=:id AND o.provider='COUNTER' ORDER BY o.order_code DESC LIMIT 1
            ) FOR UPDATE
            """,nativeQuery=true)
    Optional<String> lockCounterCourseStatus(@Param("id") String id);

    @Query(value="""
            SELECT COUNT(*)
            FROM hoa_don current_invoice
            JOIN dang_ky_hoc current_enrollment ON current_enrollment.id=current_invoice.enrollment_id
            JOIN dang_ky_hoc other_enrollment ON other_enrollment.student_id=current_enrollment.student_id
            JOIN hoa_don other_invoice ON other_invoice.enrollment_id=other_enrollment.id
            WHERE current_invoice.id=:id AND other_invoice.id<>:id AND other_invoice.status='PAID'
              AND other_enrollment.status NOT IN ('ON_HOLD','CANCELLED')
              AND other_enrollment.course_id=current_enrollment.course_id
            """,nativeQuery=true)
    long countOtherPaidCourseInvoices(@Param("id") String id);

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = """
            UPDATE dang_ky_hoc e JOIN hoa_don d ON d.enrollment_id=e.id
            LEFT JOIN lop_hoc c ON c.id=e.class_id
            SET e.status='PAID_PENDING_ASSIGNMENT'
            WHERE d.id=:id AND (e.status='PENDING_PAYMENT' OR
                (e.status='CONFIRMED' AND c.start_date>CURRENT_DATE
                 AND NOT EXISTS (SELECT 1 FROM diem_thi g WHERE g.enrollment_id=e.id)
                 AND NOT EXISTS (SELECT 1 FROM diem_danh a WHERE a.enrollment_id=e.id)))
            """, nativeQuery = true)
    int markPaidAwaitingAssignment(@Param("id") String id);

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = """
            UPDATE don_thanh_toan SET status='PAID_PENDING_ASSIGNMENT'
            WHERE invoice_id=:id AND provider='COUNTER' AND status='PENDING'
            """, nativeQuery = true)
    int markCounterOrderPaid(@Param("id") String id);
}
