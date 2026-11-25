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
            SELECT COUNT(*)
            FROM chi_tiet_hoa_don current_item
            JOIN dang_ky_hoc_phan current_enrollment ON current_enrollment.id=current_item.enrollment_id
            JOIN lop_hoc current_class ON current_class.id=current_enrollment.class_id
            JOIN hoc_phan current_module ON current_module.id=current_class.module_id
            JOIN dang_ky_hoc_phan other_enrollment ON other_enrollment.student_id=current_enrollment.student_id
            JOIN lop_hoc other_class ON other_class.id=other_enrollment.class_id
            JOIN hoc_phan other_module ON other_module.id=other_class.module_id AND other_module.course_id=current_module.course_id
            JOIN chi_tiet_hoa_don other_item ON other_item.enrollment_id=other_enrollment.id
            JOIN hoa_don other_invoice ON other_invoice.id=other_item.invoice_id
            WHERE current_item.invoice_id=:id AND other_item.invoice_id<>:id AND other_invoice.status='PAID'
            """,nativeQuery=true)
    long countOtherPaidCourseInvoices(@Param("id") String id);

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = """
            UPDATE dang_ky_hoc_phan e JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id
            JOIN lop_hoc c ON c.id=e.class_id
            SET e.status='PAID_PENDING_ASSIGNMENT'
            WHERE d.invoice_id=:id AND (e.status='PENDING_PAYMENT' OR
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
