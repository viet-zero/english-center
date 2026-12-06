package vn.edu.center.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CompletionService {
    private final JdbcTemplate sql;
    private final CertificatePdf pdf;
    private final NotificationService notifications;

    public CompletionService(JdbcTemplate sql, CertificatePdf pdf, NotificationService notifications) {
        this.sql = sql;
        this.pdf = pdf;
        this.notifications = notifications;
    }

    public List<Map<String,Object>> classes(String teacher) {
        return sql.queryForList("""
                SELECT c.id,c.class_code AS classCode,c.finalized_at AS finalizedAt,m.name AS moduleName,
                       k.id AS courseId,k.name AS courseName
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
                """ + (teacher == null ? "" : " WHERE c.teacher_id=?") + " ORDER BY c.class_code",
                teacher == null ? new Object[]{} : new Object[]{teacher});
    }

    private static final BigDecimal PASS_SCORE = new BigDecimal("5.00");
    private static final String EXAM_KIND = """
            CASE
                WHEN LOWER(TRIM(title)) COLLATE utf8mb4_0900_ai_ci REGEXP '^(thi thử|kiểm tra thử|mock)([^[:alnum:]]|$)' THEN 'MOCK'
                WHEN LOWER(TRIM(title)) COLLATE utf8mb4_0900_ai_ci REGEXP '^(thi cuối khóa|kiểm tra cuối khóa|cuối kỳ|final)([^[:alnum:]]|$)' THEN 'FINAL'
            END
            """;

    public Map<String,Object> preview(String classId, String teacher) {
        var classroom = classroom(classId,false);
        if (teacher != null && !teacher.equals(classroom.get("teacher_id"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        var exams = sql.queryForList("SELECT id,title," + EXAM_KIND + " AS kind FROM lich_thi WHERE class_id=? ORDER BY starts_at,id",classId);
        int requiredGrades = (int) exams.stream().filter(exam -> exam.get("kind") != null).count();
        boolean hasMock = exams.stream().anyMatch(exam -> "MOCK".equals(exam.get("kind")));
        boolean hasFinal = exams.stream().anyMatch(exam -> "FINAL".equals(exam.get("kind")));
        var lessons = sql.queryForMap("""
                SELECT COUNT(*) AS total,
                    COALESCE(SUM(TIMESTAMP(lesson_date,end_time)>CURRENT_TIMESTAMP),0) AS future
                FROM lich_hoc WHERE class_id=? AND status<>'CANCELLED'
                """,classId);
        boolean ended = ((java.sql.Date) classroom.get("end_date")).toLocalDate().compareTo(java.time.LocalDate.now()) <= 0
                && ((Number) lessons.get("future")).longValue()==0
                && sql.queryForObject("SELECT COUNT(*) FROM lich_thi WHERE class_id=? AND ends_at>CURRENT_TIMESTAMP",Long.class,classId)==0;
        long total = ((Number) lessons.get("total")).longValue();
        var students = sql.queryForList("""
                SELECT e.id AS enrollmentId,e.student_id AS studentId,u.full_name AS fullName,e.status AS enrollmentStatus,
                  COALESCE(grade.graded,0) AS graded,
                  ROUND((grade.mockScore+grade.finalExamScore)/2,2) AS finalScore,
                  (SELECT COUNT(*) FROM diem_danh a JOIN lich_hoc l ON l.id=a.lesson_id
                   WHERE a.enrollment_id=e.id AND l.class_id=e.class_id AND l.status<>'CANCELLED') AS marked,
                  (SELECT COUNT(*) FROM diem_danh a JOIN lich_hoc l ON l.id=a.lesson_id
                   WHERE a.enrollment_id=e.id AND l.class_id=e.class_id AND l.status<>'CANCELLED'
                     AND a.attendance_status IN ('PRESENT','LATE')) AS attended
                FROM dang_ky_hoc_phan e JOIN hoc_vien s ON s.id=e.student_id JOIN nguoi_dung u ON u.id=s.user_id
                LEFT JOIN (
                    SELECT g.enrollment_id,COUNT(*) AS graded,
                           AVG(CASE WHEN x.kind='MOCK' THEN g.score END) AS mockScore,
                           AVG(CASE WHEN x.kind='FINAL' THEN g.score END) AS finalExamScore
                    FROM diem_thi g JOIN (
                        SELECT id, %s AS kind FROM lich_thi WHERE class_id=?
                    ) x ON x.id=g.exam_id WHERE x.kind IS NOT NULL
                    GROUP BY g.enrollment_id
                ) grade ON grade.enrollment_id=e.id
                WHERE e.class_id=? AND e.status IN ('CONFIRMED','COMPLETED','FAILED') ORDER BY u.full_name,e.id
                """.formatted(EXAM_KIND),classId,classId);
        for (var row : students) {
            String enrollment = (String)row.get("enrollmentId");
            long attended = ((Number)row.get("attended")).longValue();
            BigDecimal attendance = total==0 ? BigDecimal.ZERO : BigDecimal.valueOf(attended*100)
                    .divide(BigDecimal.valueOf(total),2,RoundingMode.HALF_UP);
            boolean gradesComplete = hasMock && hasFinal && ((Number)row.get("graded")).longValue()==requiredGrades;
            boolean paid = paid(enrollment);
            BigDecimal score=(BigDecimal)row.get("finalScore");
            boolean academic = gradesComplete && score != null && score.compareTo(PASS_SCORE)>=0;
            if (!gradesComplete) row.put("finalScore", null);
            row.put("attendancePercent",attendance);
            row.put("totalLessons",total);
            row.put("missingGrades",requiredGrades-((Number)row.get("graded")).longValue() + (hasMock ? 0 : 1) + (hasFinal ? 0 : 1));
            row.put("missingAttendance",total-((Number)row.get("marked")).longValue());
            row.put("paid",paid);
            row.put("ready",ended && gradesComplete);
            row.put("decision",academic ? paid ? "PASS" : "FINANCIAL_HOLD" : "FAIL");
            if (classroom.get("finalized_at")!=null) {
                var saved=sql.queryForList("SELECT * FROM ket_qua_cuoi_khoa WHERE enrollment_id=?",enrollment);
                if (!saved.isEmpty()) {
                    row.put("decision",saved.getFirst().get("decision"));
                    row.put("finalScore",saved.getFirst().get("final_score"));
                    row.put("attendancePercent",saved.getFirst().get("attendance_percent"));
                }
            }
        }
        return Map.of("classroom",classroom,"exams",exams,"students",students,"ended",ended);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void policy(String classId, BigDecimal passScore, BigDecimal attendance, Map<String,BigDecimal> weights) {
        var classroom=classroom(classId,true);
        if (classroom.get("finalized_at")!=null) throw new IllegalStateException("Lớp đã chốt kết quả.");
        Set<String> ids=new HashSet<>(sql.queryForList("SELECT id FROM lich_thi WHERE class_id=?",String.class,classId));
        if (!ids.equals(weights.keySet())) throw new IllegalStateException("Danh sách kỳ thi đã thay đổi. Hãy tải lại.");
        sql.update("UPDATE lop_hoc SET completion_pass_score=?,completion_attendance=0 WHERE id=?",passScore,classId);
        weights.forEach((id,weight)->sql.update("UPDATE lich_thi SET grade_weight=? WHERE id=? AND class_id=?",weight,id,classId));
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void finalizeClass(String classId,String employee) {
        var classroom=classroom(classId,true);
        if (classroom.get("finalized_at")!=null) return;
        var view=preview(classId,null);
        @SuppressWarnings("unchecked")
        var rows=(List<Map<String,Object>>)view.get("students");
        if (rows.isEmpty() || !Boolean.TRUE.equals(view.get("ended"))
                || rows.stream().anyMatch(row->!Boolean.TRUE.equals(row.get("ready")))) {
            throw new IllegalStateException("Lớp và kỳ thi phải kết thúc, đồng thời phải nhập đủ điểm trước khi chốt.");
        }
        var module=sql.queryForMap("SELECT course_id,duration_hours FROM hoc_phan WHERE id=?",classroom.get("module_id"));
        for (var row:rows) {
            String enrollment=(String)row.get("enrollmentId");
            sql.queryForList("SELECT id FROM dang_ky_hoc_phan WHERE id=? FOR UPDATE",enrollment);
            lockInvoice(enrollment);
            String decision=(String)row.get("decision");
            if ("PASS".equals(decision) && !paid(enrollment)) decision="FINANCIAL_HOLD";
            sql.update("""
                    INSERT INTO ket_qua_cuoi_khoa(enrollment_id,course_id,module_id,duration_hours,final_score,
                        attended_lessons,total_lessons,attendance_percent,pass_score,minimum_attendance,decision,finalized_by)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
                    """,enrollment,module.get("course_id"),classroom.get("module_id"),module.get("duration_hours"),row.get("finalScore"),
                    row.get("attended"),row.get("totalLessons"),row.get("attendancePercent"),PASS_SCORE,
                    BigDecimal.ZERO,decision,employee);
            sql.update("UPDATE dang_ky_hoc_phan SET status=? WHERE id=?",
                    "PASS".equals(decision) ? "COMPLETED" : "FAIL".equals(decision) ? "FAILED" : "CONFIRMED",enrollment);
            notifications.notifyStudent((String)row.get("studentId"),"Đã chốt kết quả lớp "+classroom.get("class_code")+".");
        }
        sql.update("UPDATE lop_hoc SET finalized_at=CURRENT_TIMESTAMP,finalized_by=?,status='CLOSED' WHERE id=?",employee,classId);
        for (var row:rows) issueCourse((String)row.get("studentId"),(String)module.get("course_id"),employee);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void issue(String classId,String enrollment,String employee) {
        var classroom=classroom(classId,true);
        if (classroom.get("finalized_at")==null) throw new IllegalStateException("Lớp chưa chốt kết quả.");
        var registration=sql.queryForList("SELECT * FROM dang_ky_hoc_phan WHERE id=? AND class_id=? FOR UPDATE",enrollment,classId)
                .stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        var result=sql.queryForMap("SELECT * FROM ket_qua_cuoi_khoa WHERE enrollment_id=?",enrollment);
        if ("FAIL".equals(result.get("decision"))) throw new IllegalStateException("Chưa đạt điểm tổng kết.");
        lockInvoice(enrollment);
        if (!paid(enrollment)) throw new IllegalStateException("Học phí chưa hoàn tất hoặc đã phát sinh hoàn tiền.");
        if (!Set.of("CONFIRMED","COMPLETED").contains(registration.get("status"))) {
            throw new IllegalStateException("Đăng ký không còn hợp lệ.");
        }
        sql.update("UPDATE ket_qua_cuoi_khoa SET decision='PASS' WHERE enrollment_id=?",enrollment);
        sql.update("UPDATE dang_ky_hoc_phan SET status='COMPLETED' WHERE id=?",enrollment);
        issueCourse((String)registration.get("student_id"),(String)result.get("course_id"),employee);
    }

    private void issueCourse(String student,String course,String employee) {
        var courseInfo=sql.queryForMap("SELECT name FROM khoa_hoc WHERE id=? FOR UPDATE",course);
        if (sql.queryForObject("SELECT COUNT(*) FROM chung_chi WHERE student_id=? AND course_id=?",Long.class,student,course)>0) return;
        var courseResults=sql.queryForList("""
                SELECT r.* FROM ket_qua_cuoi_khoa r JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id
                WHERE e.student_id=? AND r.course_id=? AND e.course_priced
                  AND e.status='COMPLETED' AND r.decision='PASS'
                ORDER BY r.finalized_at DESC,r.enrollment_id
                """,student,course);
        var eligible = courseResults.stream()
                .filter(row -> paid((String)row.get("enrollment_id"))).findFirst();
        if (eligible.isPresent()) {
            var row = eligible.get();
            saveCertificate(student,course,employee,(BigDecimal)row.get("final_score"),
                    (BigDecimal)row.get("attendance_percent"),(String)courseInfo.get("name"));
            return;
        }
        var modules=sql.queryForList("SELECT id FROM hoc_phan WHERE course_id=? AND status='ACTIVE' ORDER BY sequence_number",String.class,course);
        BigDecimal weighted=BigDecimal.ZERO;
        long hours=0,attended=0,total=0;
        for (String module:modules) {
            var matches=sql.queryForList("""
                    SELECT r.* FROM ket_qua_cuoi_khoa r JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id
                    WHERE e.student_id=? AND r.module_id=? AND NOT e.course_priced
                      AND e.status='COMPLETED' AND r.decision='PASS'
                    ORDER BY r.finalized_at DESC,r.enrollment_id
                    """,student,module);
            if (matches.isEmpty() || !paid((String)matches.getFirst().get("enrollment_id"))) {

                return;
            }
            var result=matches.getFirst();
            long duration=((Number)result.get("duration_hours")).longValue();
            weighted=weighted.add(((BigDecimal)result.get("final_score")).multiply(BigDecimal.valueOf(duration)));
            hours+=duration;
            attended+=((Number)result.get("attended_lessons")).longValue();
            total+=((Number)result.get("total_lessons")).longValue();
        }
        if (modules.isEmpty() || hours==0) {

            return;
        }
        BigDecimal score=weighted.divide(BigDecimal.valueOf(hours),2,RoundingMode.HALF_UP);
        BigDecimal attendance=total==0 ? BigDecimal.ZERO : BigDecimal.valueOf(attended*100).divide(BigDecimal.valueOf(total),2,RoundingMode.HALF_UP);
        saveCertificate(student,course,employee,score,attendance,(String)courseInfo.get("name"));
    }

    private void saveCertificate(String student,String course,String employee,BigDecimal score,
            BigDecimal attendance,String courseName) {
        String name=sql.queryForObject("SELECT u.full_name FROM hoc_vien s JOIN nguoi_dung u ON u.id=s.user_id WHERE s.id=?",String.class,student);
        String id=UUID.randomUUID().toString(),token=UUID.randomUUID().toString();
        sql.update("""
                INSERT INTO chung_chi(id,verification_token,student_id,course_id,student_name,course_name,final_score,attendance_percent,issued_by)
                VALUES (?,?,?,?,?,?,?,?,?)
                """,id,token,student,course,name,courseName,score,attendance,employee);
        String code="CC"+sql.queryForObject("SELECT certificate_number FROM chung_chi WHERE id=?",Long.class,id);
        sql.update("UPDATE chung_chi SET pdf=? WHERE id=?",pdf.create(code,token,name,courseName,
                score.toPlainString(),attendance.toPlainString()),id);
        notifications.notifyStudent(student,"Đã cấp chứng chỉ "+code+" cho khóa "+courseName+".");
    }

    private boolean paid(String enrollment) {
        return sql.queryForObject("""
                SELECT COUNT(*) FROM chi_tiet_hoa_don d JOIN hoa_don i ON i.id=d.invoice_id
                WHERE d.enrollment_id=? AND i.status='PAID' AND i.total_paid=i.total_due
                  AND (SELECT COALESCE(SUM(g.amount),0) FROM giao_dich g WHERE g.invoice_id=i.id AND g.status='SUCCESS')>=i.total_due
                  AND NOT EXISTS(SELECT 1 FROM hoan_tien_demo f WHERE f.invoice_id=i.id)
                """,Long.class,enrollment)>0;
    }

    private void lockInvoice(String enrollment) {
        sql.queryForList("""
                SELECT i.id FROM hoa_don i JOIN chi_tiet_hoa_don d ON d.invoice_id=i.id WHERE d.enrollment_id=? FOR UPDATE
                """,enrollment);
    }

    private Map<String,Object> classroom(String id,boolean lock) {
        return sql.queryForList("SELECT * FROM lop_hoc WHERE id=?"+(lock?" FOR UPDATE":""),id)
                .stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public List<Map<String,Object>> results(String student) {
        return sql.queryForList("""
                SELECT c.class_code AS classCode,m.name AS moduleName,r.final_score AS finalScore,
                       r.attendance_percent AS attendancePercent,r.decision,r.finalized_at AS finalizedAt
                FROM ket_qua_cuoi_khoa r JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id
                JOIN lop_hoc c ON c.id=e.class_id JOIN hoc_phan m ON m.id=r.module_id
                WHERE e.student_id=? ORDER BY r.finalized_at DESC,c.class_code
                """,student);
    }
    public List<Map<String,Object>> certificates(String student) {
        return sql.queryForList("""
                SELECT id,verification_token AS verificationToken,CONCAT('CC',certificate_number) AS code,course_name AS courseName,
                    final_score AS finalScore,attendance_percent AS attendancePercent,issued_at AS issuedAt
                FROM chung_chi WHERE student_id=? AND pdf IS NOT NULL ORDER BY issued_at DESC,certificate_number DESC
                """,student);
    }

    public byte[] download(String student,String id) {
        return sql.query("SELECT pdf FROM chung_chi WHERE id=? AND student_id=? AND pdf IS NOT NULL",
                (row,index)->row.getBytes(1),id,student).stream().findFirst()
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public Map<String,Object> verify(String token) {
        return sql.queryForList("""
                SELECT CONCAT('CC',certificate_number) AS code,student_name AS studentName,
                    course_name AS courseName,issued_at AS issuedAt FROM chung_chi
                WHERE verification_token=? AND pdf IS NOT NULL
                """,token).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
