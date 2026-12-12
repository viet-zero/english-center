package vn.edu.center.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.center.entity.Enrollment;

public interface EnrollmentRepository extends JpaRepository<Enrollment, String> {
    Optional<Enrollment> findByStudentIdAndClassId(String studentId, String classId);

    @Query("select e.classId as classId, count(e) as total from Enrollment e where e.classId in :ids "
         + "and e.status in ('CONFIRMED', 'COMPLETED') group by e.classId")
    java.util.List<ClassEnrollmentCount> countByClasses(@Param("ids") java.util.List<String> ids);

    interface ClassEnrollmentCount {
        String getClassId();
        long getTotal();
    }

    @Query(value = """
            SELECT h.student_code AS studentCode, u.full_name AS fullName, e.status
            FROM dang_ky_hoc e JOIN hoc_vien h ON h.id=e.student_id JOIN nguoi_dung u ON u.id=h.user_id
            WHERE e.class_id=:id AND e.status IN ('CONFIRMED','COMPLETED')
            ORDER BY u.full_name, h.student_code
            """, nativeQuery = true)
    java.util.List<ClassMember> classRoster(@Param("id") String id);

    interface ClassMember {
        String getStudentCode();
        String getFullName();
        String getStatus();
    }

    @Query("select count(e) from Enrollment e where e.classId = :classId "
         + "and e.status in ('CONFIRMED', 'COMPLETED')")
    long countOccupiedSeats(@Param("classId") String classId);

    @Query("select count(e) from Enrollment e where e.studentId = :studentId "
         + "and e.courseId = :courseId and e.status in ('CONFIRMED', 'COMPLETED')")
    long countActiveCourse(@Param("studentId") String studentId, @Param("courseId") String courseId);

    @Query(value = "SELECT COUNT(*) FROM lich_hoc target "
        + "JOIN lich_hoc current_lesson ON current_lesson.lesson_date = target.lesson_date "
        + "AND current_lesson.start_time < target.end_time "
        + "AND current_lesson.end_time > target.start_time "
        + "JOIN dang_ky_hoc dk ON dk.class_id = current_lesson.class_id "
        + "WHERE target.class_id = :classId AND dk.student_id = :studentId "
        + "AND target.status <> 'CANCELLED' AND current_lesson.status <> 'CANCELLED' "
        + "AND dk.status IN ('CONFIRMED', 'COMPLETED')", nativeQuery = true)
    long countScheduleConflicts(@Param("studentId") String studentId, @Param("classId") String classId);
}
