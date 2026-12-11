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
            SELECT e.id,e.student_id AS studentId,e.class_id AS classId,e.status,u.full_name AS fullName,s.student_code AS studentCode,
                   c.class_code AS classCode,co.id AS courseId,c.start_date AS startDate,
                   c.finalized_at AS finalizedAt,m.name AS moduleName,co.name AS courseName,e.preferred_shift AS preferredShift,
                   e.preferred_sessions AS preferredSessions,e.preferred_days AS preferredDays,e.preference_note AS preferenceNote,
                   e.registered_at AS registeredAt,s.entrance_score AS entranceScore,co.entry_score AS entryScore,co.status AS courseStatus, h.status AS invoiceStatus, h.id AS invoiceId, h.total_paid AS paidAmount,
                   (c.start_date>DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id))) AS beforeStart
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

    public EnrollmentService.Checkout openCounter(String studentId,String courseId,String classId,String shift,Integer sessions,String creator,boolean autoPlace,java.util.Set<Integer> days,boolean cashCollection) {
        return openCounter(studentId,courseId,classId,shift,sessions,creator,autoPlace,days,cashCollection,null);
    }

    public EnrollmentService.Checkout openCounter(String studentId,String courseId,String classId,String shift,Integer sessions,String creator,boolean autoPlace,java.util.Set<Integer> days,boolean cashCollection,String couponCode) {
        return enrollments.openCounter(studentId,courseId,classId,shift,sessions,creator,autoPlace,days,cashCollection,couponCode);
    }

    public boolean allowsSelfConfirmation() {
        return enrollments.allowsSelfConfirmation();
    }

    public void requireOwnCounter(long code, String employee) {
        if (sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT COUNT(*) FROM don_thanh_toan WHERE order_code=? AND provider='COUNTER' AND created_by_staff_id=?
                """,false), Long.class,code,employee)==0) {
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
    public void validateRequestedEntrance(String courseId,String classId,java.math.BigDecimal score) {
        if(score==null)return;
        var models=sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT k.grading_model FROM khoa_hoc k WHERE k.id=COALESCE(?,(SELECT m.course_id FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id WHERE c.id=?))",false),String.class,courseId,classId);
        if(models.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy khóa học.");
        AssessmentScore.entrance(models.getFirst(),score);
    }
    public String validateOrderEntrance(String studentId,java.math.BigDecimal score,long orderCode) {
        var row=sql.queryForList(new DemoScopeService(sql).scopeRead("""
            SELECT k.grading_model,k.entry_score,s.entrance_score,s.entrance_grading_model
            FROM don_thanh_toan o JOIN hoc_vien s ON s.id=o.student_id
            LEFT JOIN lop_hoc c ON c.id=o.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
            JOIN khoa_hoc k ON k.id=COALESCE(o.course_id,m.course_id)
            WHERE o.order_code=? AND o.student_id=? AND o.provider='COUNTER'
            """,false),orderCode,studentId).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        String model=(String)row.get("grading_model");
        if(score!=null)AssessmentScore.entrance(model,score);
        var required=(java.math.BigDecimal)row.get("entry_score");
        var actual=score!=null?score:(java.math.BigDecimal)row.get("entrance_score");
        if(required!=null && required.signum()>0 && (actual==null || score==null && !java.util.Objects.equals(model,row.get("entrance_grading_model")) || actual.compareTo(required)<0))
            throw new IllegalArgumentException("Cần nhập điểm đầu vào đúng thang "+model+" và đạt ít nhất "+required+".");
        return model;
    }
    public void saveEntranceScore(String studentId, java.math.BigDecimal score,long orderCode) {
        String model=validateOrderEntrance(studentId,score,orderCode);
        sql.update("UPDATE hoc_vien SET entrance_score=?,entrance_grading_model=? WHERE id=?",score,model,studentId);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void updatePlacementPreference(String id,String shift,java.util.Set<Integer> days) {
        var row=registration(id);
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM hoc_vien WHERE id=? FOR UPDATE",false),row.get("studentId"));
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM khoa_hoc WHERE id=? FOR UPDATE",false),row.get("courseId"));
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM dang_ky_hoc_phan WHERE id=? FOR UPDATE",false),id);
        var current=registration(id);
        if (!waiting(current) || !"PAID".equals(current.get("invoiceStatus"))) {
            throw new IllegalStateException("Đăng ký không còn chờ xếp lớp.");
        }
        var sorted=days.stream().sorted().map(String::valueOf).toList();
        sql.update("UPDATE dang_ky_hoc_phan SET preferred_shift=?,preferred_days=?,preferred_sessions=? WHERE id=?",
                shift,String.join(",",sorted),sorted.isEmpty() ? null : sorted.size(),id);
    }

    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> placementOverview() {
        var waiting=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT k.id AS courseId,e.preferred_shift AS shift,COUNT(DISTINCT e.id) AS total
                FROM dang_ky_hoc_phan e
                LEFT JOIN lop_hoc c ON c.id=e.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
                JOIN khoa_hoc k ON k.id=COALESCE(e.course_id,m.course_id)
                JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id JOIN hoa_don h ON h.id=d.invoice_id
                WHERE k.status='ACTIVE' AND e.status='PAID_PENDING_ASSIGNMENT' AND h.status='PAID'
                GROUP BY k.id,e.preferred_shift
                """,false));
        var totals=sql.queryForMap(new DemoScopeService(sql).scopeRead("""
                SELECT
                    (SELECT COUNT(DISTINCT e.student_id) FROM dang_ky_hoc_phan e
                     LEFT JOIN lop_hoc c ON c.id=e.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
                     JOIN khoa_hoc k ON k.id=COALESCE(e.course_id,m.course_id)
                     JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id JOIN hoa_don h ON h.id=d.invoice_id
                     WHERE k.status='ACTIVE' AND e.status='PAID_PENDING_ASSIGNMENT' AND h.status='PAID') AS waiting,
                    (SELECT COUNT(*) FROM lop_hoc) AS classes,
                    COUNT(DISTINCT CASE WHEN c.status<>'CANCELLED' THEN e.student_id END) AS assigned
                FROM dang_ky_hoc_phan e JOIN lop_hoc c ON c.id=e.class_id
                WHERE e.status IN ('CONFIRMED','COMPLETED')
                """,false));
        var classes=classRows(null,true,true);
        long seats=classes.stream().filter(row -> !"CANCELLED".equals(row.get("status")))
                .mapToLong(row -> Math.max(0,((Number)row.get("capacity")).longValue()
                    - ((Number)row.get("occupied")).longValue())).sum();
        totals.put("seats",seats);
        return Map.of("waiting",waiting,"classes",classes,"totals",totals);
    }

    public void savePreferenceNote(String invoiceId, String note) {
        sql.update("""
                UPDATE dang_ky_hoc_phan e JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id
                SET e.preference_note=? WHERE d.invoice_id=? AND e.status='PENDING_PAYMENT'
                """,note.strip(),invoiceId);
    }

    public List<Map<String, Object>> students(String term) {
        String q = term.strip();
        if (q.length()>100) return List.of();
        if (q.isEmpty()) return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT s.id,s.student_code AS studentCode,u.full_name AS fullName,u.phone
                FROM hoc_vien s JOIN nguoi_dung u ON u.id=s.user_id
                ORDER BY (SELECT MAX(e.registered_at) FROM dang_ky_hoc_phan e WHERE e.student_id=s.id) DESC,
                         s.student_code DESC,s.id LIMIT 8
                """,false));
        String phone = q.matches("[+0-9 .()-]+") ? q.replaceAll("\\D", "") : "";
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT s.id,s.student_code AS studentCode,u.full_name AS fullName,u.phone
                FROM hoc_vien s JOIN nguoi_dung u ON u.id=s.user_id
                WHERE LOCATE(CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci,
                             CONVERT(CONCAT_WS(' ',u.full_name,s.student_code,u.email) USING utf8mb4) COLLATE utf8mb4_0900_ai_ci)>0
                   OR (?<>'' AND LOCATE(?,REGEXP_REPLACE(COALESCE(u.phone,''),'[^0-9]',''))>0)
                ORDER BY (u.phone=?) DESC,u.full_name,s.id LIMIT 5
                """,false), q, phone, phone, phone);
    }

    public Map<String,Object> search(String term) {
        String q=term.strip();
        if (q.isEmpty() || q.length()>100) return Map.of("students",List.of(),"courses",List.of(),"invoices",List.of());
        var courses=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT id,name FROM khoa_hoc WHERE catalog_listed=TRUE AND LOCATE(
                    CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci,
                    CONVERT(CONCAT_WS(' ',id,name) USING utf8mb4) COLLATE utf8mb4_0900_ai_ci)>0
                ORDER BY name LIMIT 5
                """,false),q);
        var invoices=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT h.id,CONCAT('HD',LPAD(h.invoice_number,2,'0')) AS code,s.id AS studentId,u.full_name AS fullName,u.phone
                FROM hoa_don h JOIN hoc_vien s ON s.id=h.student_id JOIN nguoi_dung u ON u.id=s.user_id
                WHERE LOCATE(UPPER(?),CONCAT('HD',LPAD(h.invoice_number,2,'0')))>0 OR h.id=?
                ORDER BY h.invoice_number DESC LIMIT 5
                """,false),q,q);
        return Map.of("students",students(q),"courses",courses,"invoices",invoices);
    }

    public List<Map<String, Object>> placementCounts() {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT COALESCE(e.course_id,m.course_id) AS courseId, COUNT(*) AS pending
                FROM dang_ky_hoc_phan e LEFT JOIN lop_hoc c ON c.id=e.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
                WHERE e.status='PAID_PENDING_ASSIGNMENT' GROUP BY COALESCE(e.course_id,m.course_id)
                """,false));
    }

    private static final String ACTIVE_STUDENT = """
            s.status='ACTIVE' AND EXISTS(SELECT 1 FROM tai_khoan a WHERE a.user_id=s.user_id AND a.status='ACTIVE')
            """;

    private static final String LESSON_SHIFT = "CASE WHEN l.start_time<'"
            + RoomSchedulingService.Shift.AFTERNOON.from + "' THEN 'MORNING' WHEN l.start_time<'"
            + RoomSchedulingService.Shift.EVENING.from + "' THEN 'AFTERNOON' ELSE 'EVENING' END";

    public List<Map<String, Object>> shiftSummary(String courseId) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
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
                """.formatted(LESSON_SHIFT),false), courseId);
    }

    @Transactional(readOnly=true)
    public Map<String,Object> studentRegistrations(String studentId) {
        var person = sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT s.id,s.student_code AS studentCode,u.full_name AS fullName,u.phone
                FROM hoc_vien s JOIN nguoi_dung u ON u.id=s.user_id WHERE s.id=?
                """,false),studentId).stream().findFirst().orElseThrow(() ->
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
            if (studentId == null || studentId.isBlank()) return sql.queryForList(new DemoScopeService(sql).scopeRead(REGISTRATION + tail,false), offset);
            return sql.queryForList(new DemoScopeService(sql).scopeRead(REGISTRATION + " WHERE s.id=?" + tail,false), studentId, offset);
        }
        return sql.queryForList(new DemoScopeService(sql).scopeRead(REGISTRATION + """
                WHERE co.id=? AND h.status='PAID' AND (e.status='PAID_PENDING_ASSIGNMENT' OR (? AND e.status IN ('CONFIRMED','COMPLETED'))) AND (? IS NULL OR s.id=?)
                """ + tail,false),courseId,includeAssigned,studentId,studentId,offset);
    }

    private static final String MATCH_PREFERRED_DAYS = """
            NOT EXISTS (SELECT 1 FROM lich_hoc lesson WHERE lesson.class_id=? AND lesson.status<>'CANCELLED'
                AND e.preferred_days IS NOT NULL AND e.preferred_days<>''
                AND FIND_IN_SET(WEEKDAY(lesson.lesson_date)+2,e.preferred_days)=0)
            """;

    // Outer aliases e and h identify the candidate enrollment and its invoice.
    private static final String WAITING_FOR_COURSE = """
            EXISTS (SELECT 1 FROM don_thanh_toan own JOIN deferred_course_order w ON w.order_code=own.order_code
              WHERE own.invoice_id=h.id AND (
                EXISTS (SELECT 1 FROM dang_ky_hoc_phan prior JOIN lop_hoc c ON c.id=prior.class_id
                  JOIN hoc_phan m ON m.id=c.module_id WHERE prior.student_id=e.student_id
                  AND m.course_id=w.prerequisite_course_id AND prior.status='CONFIRMED'
                  AND c.finalized_at IS NULL AND c.status<>'CANCELLED' AND c.end_date>=DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id)))
                OR EXISTS (SELECT 1 FROM don_thanh_toan o %s WHERE o.student_id=e.student_id
                  AND k.id=w.prerequisite_course_id AND %s)))
            """.formatted(EnrollmentService.ORDER_COURSE_JOINS,EnrollmentService.UNPLACED_ORDER);

    public List<Map<String,Object>> placementQueue(String courseId, String classId) {
        String waiting = """
                WHERE co.id=? AND co.status='ACTIVE' AND h.status='PAID'
                  AND e.status='PAID_PENDING_ASSIGNMENT'
                """;
        String order = " ORDER BY e.registered_at,e.id";
        if (classId == null) return sql.queryForList(new DemoScopeService(sql).scopeRead(REGISTRATION + waiting + order,false),courseId);
        boolean available = openClasses(courseId,false).stream().anyMatch(row -> classId.equals(row.get("id"))
                && row.get("weekdays") != null);
        if (!available) return List.of();
        return sql.queryForList(new DemoScopeService(sql).scopeRead(REGISTRATION + waiting + " AND NOT " + WAITING_FOR_COURSE + " AND " + ACTIVE_STUDENT + """
                  AND (co.entry_score IS NULL OR co.entry_score=0 OR (s.entrance_grading_model=co.grading_model AND s.entrance_score>=co.entry_score))
                  AND (e.preferred_shift IS NULL OR EXISTS(SELECT 1 FROM lich_hoc l
                    WHERE l.class_id=? AND l.status<>'CANCELLED' AND (%s)=e.preferred_shift))
                  AND %s
                  AND NOT EXISTS(SELECT 1 FROM dang_ky_hoc_phan existing
                    WHERE existing.student_id=e.student_id AND existing.class_id=? AND existing.id<>e.id)
                  AND NOT EXISTS(SELECT 1 FROM diem_danh WHERE enrollment_id=e.id)
                  AND NOT EXISTS(SELECT 1 FROM diem_thi WHERE enrollment_id=e.id)
                  AND NOT EXISTS(SELECT 1 FROM yeu_cau_hoc_vien WHERE enrollment_id=e.id AND status='PENDING')
                  AND NOT EXISTS(SELECT 1 FROM lich_hoc target JOIN lich_hoc old
                    ON old.lesson_date=target.lesson_date AND old.start_time<target.end_time AND old.end_time>target.start_time
                    JOIN dang_ky_hoc_phan other ON other.class_id=old.class_id
                    WHERE target.class_id=? AND other.student_id=e.student_id AND other.id<>e.id
                      AND target.status<>'CANCELLED' AND old.status<>'CANCELLED'
                      AND other.status IN ('CONFIRMED','COMPLETED'))
                """.formatted(LESSON_SHIFT,MATCH_PREFERRED_DAYS) + order,false),
                courseId,classId,classId,classId,classId);
    }

    public List<Map<String,Object>> placementExclusions(String courseId,String classId) {
        var classroom = openClasses(courseId,true).stream().filter(row -> classId.equals(row.get("id"))).findFirst();
        if (classroom.isEmpty()) return List.of();
        var target = classroom.get();
        Object open = target.get("canAccept");
        boolean accepting = Boolean.TRUE.equals(open) || open instanceof Number n && n.intValue()!=0;
        if (!accepting || ((Number)target.get("occupied")).intValue() >= ((Number)target.get("capacity")).intValue()) {
            var rows = placementQueue(courseId,null);
            rows.forEach(row -> row.put("reason",accepting ? "Lớp đã đầy." : java.util.Objects.toString(target.get("intakeReason"), "Lớp không nhận thêm học viên.")));
            return rows;
        }
        var rows = sql.queryForList(new DemoScopeService(sql).scopeRead(REGISTRATION.replace("SELECT e.id","SELECT mismatch.reason,e.id") + """
                JOIN LATERAL (SELECT CASE
                  WHEN %s THEN 'Đã đồng ý học sau. Khóa học trước chưa kết thúc.'
                  WHEN NOT (%s) THEN 'Tài khoản hoặc hồ sơ học viên không hoạt động.'
                  WHEN co.entry_score IS NOT NULL AND co.entry_score>0 AND (s.entrance_score IS NULL OR s.entrance_grading_model<>co.grading_model OR s.entrance_score<co.entry_score)
                    THEN 'Chưa đạt điểm đầu vào của khóa.'
                  WHEN NOT EXISTS(SELECT 1 FROM lich_hoc l WHERE l.class_id=? AND l.status<>'CANCELLED')
                    THEN 'Lớp chưa có lịch học.'
                  WHEN e.preferred_shift IS NOT NULL AND NOT EXISTS(SELECT 1 FROM lich_hoc l
                    WHERE l.class_id=? AND l.status<>'CANCELLED' AND (%s)=e.preferred_shift)
                    THEN 'Ca học của lớp không phù hợp.'
                  WHEN NOT (%s) THEN 'Có ngày học ngoài các ngày học viên đã chọn.'
                  WHEN EXISTS(SELECT 1 FROM dang_ky_hoc_phan existing
                    WHERE existing.student_id=e.student_id AND existing.class_id=? AND existing.id<>e.id)
                    THEN 'Học viên đã có hồ sơ ở lớp này.'
                  WHEN EXISTS(SELECT 1 FROM diem_danh WHERE enrollment_id=e.id)
                    OR EXISTS(SELECT 1 FROM diem_thi WHERE enrollment_id=e.id)
                    THEN 'Đăng ký đã có điểm hoặc điểm danh.'
                  WHEN EXISTS(SELECT 1 FROM yeu_cau_hoc_vien WHERE enrollment_id=e.id AND status='PENDING')
                    THEN 'Đăng ký có yêu cầu đang chờ xử lý.'
                  WHEN EXISTS(SELECT 1 FROM lich_hoc target JOIN lich_hoc old
                    ON old.lesson_date=target.lesson_date AND old.start_time<target.end_time AND old.end_time>target.start_time
                    JOIN dang_ky_hoc_phan other ON other.class_id=old.class_id
                    WHERE target.class_id=? AND other.student_id=e.student_id AND other.id<>e.id
                      AND target.status<>'CANCELLED' AND old.status<>'CANCELLED'
                      AND other.status IN ('CONFIRMED','COMPLETED'))
                    THEN 'Trùng lịch học ở lớp khác.'
                  ELSE NULL END AS reason) mismatch ON TRUE
                WHERE co.id=? AND co.status='ACTIVE' AND h.status='PAID'
                  AND e.status='PAID_PENDING_ASSIGNMENT' AND mismatch.reason IS NOT NULL
                ORDER BY e.registered_at,e.id
                """.formatted(WAITING_FOR_COURSE,ACTIVE_STUDENT,LESSON_SHIFT,MATCH_PREFERRED_DAYS),false),classId,classId,classId,classId,classId,courseId);
        return rows;
    }

    public List<Map<String,Object>> placementRoster(String classId) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead(REGISTRATION + """
                WHERE e.class_id=? AND e.status IN ('CONFIRMED','COMPLETED') AND h.status='PAID'
                ORDER BY u.full_name,e.id
                """,false),classId);
    }

    public List<Map<String,Object>> placementHistory(String classId, Long beforeId) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT a.id,a.action,a.performed_at AS performedAt,u.full_name AS fullName,s.student_code AS studentCode,
                       staff.full_name AS employeeName,orig.class_code AS fromClassCode,dest.class_code AS toClassCode
                FROM lich_su_xep_lop a
                JOIN dang_ky_hoc_phan e ON e.id=a.enrollment_id
                JOIN hoc_vien s ON s.id=e.student_id JOIN nguoi_dung u ON u.id=s.user_id
                JOIN nhan_vien n ON n.id=a.employee_id JOIN nguoi_dung staff ON staff.id=n.user_id
                LEFT JOIN lop_hoc orig ON orig.id=a.from_class_id LEFT JOIN lop_hoc dest ON dest.id=a.to_class_id
                WHERE (a.from_class_id=? OR a.to_class_id=?) AND (? IS NULL OR a.id<?)
                ORDER BY a.id DESC LIMIT 50
                """,false),classId,classId,beforeId,beforeId);
    }

    public List<Map<String,Object>> openClasses(String courseId,boolean includeFull) {
        return classRows(courseId,includeFull,false);
    }

    private List<Map<String,Object>> classRows(String courseId,boolean includeFull,boolean allStatuses) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT c.id,c.class_code AS classCode,c.max_students AS capacity,c.start_date AS startDate,
                    c.status,c.end_date AS endDate,c.finalized_at AS finalizedAt,m.name AS className, k.id AS courseId,k.name AS courseName,k.entry_score AS entryScore,u.full_name AS teacherName,
                    (c.status='OPEN' AND c.start_date>DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id)) AND c.finalized_at IS NULL
                        AND k.status='ACTIVE' AND m.status='ACTIVE') AS canAccept,
                    CASE WHEN c.status='CANCELLED' THEN 'Đã hủy'
                         WHEN c.finalized_at IS NOT NULL THEN 'Đã chốt kết quả'
                         WHEN k.status<>'ACTIVE' OR m.status<>'ACTIVE' THEN 'Khóa hoặc học phần đã ngừng'
                         WHEN c.status='CLOSED' THEN 'Đã đóng đăng ký'
                         WHEN c.status='IN_PROGRESS' THEN 'Lớp đang học'
                         WHEN c.start_date<=DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id)) THEN 'Đã đến ngày khai giảng'
                    END AS intakeReason,
                    (SELECT GROUP_CONCAT(DISTINCT p.name ORDER BY p.name SEPARATOR ', ')
                        FROM lich_hoc l JOIN phong_hoc p ON p.id=l.room_id
                        WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS rooms,
                    (SELECT COUNT(*) FROM dang_ky_hoc_phan WHERE class_id=c.id
                        AND status IN ('CONFIRMED','COMPLETED','PAID_PENDING_ASSIGNMENT','PENDING_PAYMENT'))
                    +(SELECT COUNT(*) FROM don_thanh_toan o JOIN chi_tiet_hoa_don d ON d.invoice_id=o.invoice_id
                      JOIN dang_ky_hoc_phan e ON e.id=d.enrollment_id WHERE o.class_id=c.id AND o.auto_place=TRUE
                      AND o.status IN ('PENDING','PAID_PENDING_ASSIGNMENT') AND e.class_id IS NULL
                      AND e.status IN ('PENDING_PAYMENT','PAID_PENDING_ASSIGNMENT')) AS occupied,
                    (SELECT GROUP_CONCAT(DISTINCT WEEKDAY(l.lesson_date)+2 ORDER BY WEEKDAY(l.lesson_date)+2)
                        FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS weekdays,
                    (SELECT GROUP_CONCAT(DISTINCT %s) FROM lich_hoc l
                        WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS shifts,
                    (SELECT GROUP_CONCAT(DISTINCT CONCAT(LEFT(l.start_time,5),'–',LEFT(l.end_time,5))
                        ORDER BY l.start_time,l.end_time SEPARATOR ', ')
                        FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS lessonTimes
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
                JOIN nhan_vien n ON n.id=c.teacher_id JOIN nguoi_dung u ON u.id=n.user_id
                WHERE (? IS NULL OR m.course_id=?) AND (? OR (
                    k.status='ACTIVE' AND m.status='ACTIVE'
                    AND c.finalized_at IS NULL AND c.end_date>=DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id))
                    AND ((? AND c.status IN ('OPEN','IN_PROGRESS','CLOSED')) OR
                         (c.status='OPEN' AND c.start_date>DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id))))))
                HAVING (? OR occupied<capacity) ORDER BY c.start_date,c.class_code
                """.formatted(LESSON_SHIFT),false),courseId,courseId,allStatuses,includeFull,includeFull);
    }

    boolean tryCounterPlacement(String invoiceId) {
        var orders = sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT e.id,e.class_id AS expectedClassId,o.class_id AS targetClassId FROM don_thanh_toan o
                JOIN chi_tiet_hoa_don d ON d.invoice_id=o.invoice_id
                JOIN dang_ky_hoc_phan e ON e.id=d.enrollment_id
                WHERE o.invoice_id=? AND o.provider='COUNTER' AND o.auto_place
                  AND COALESCE(e.class_id,o.class_id) IS NOT NULL AND e.status='PAID_PENDING_ASSIGNMENT'
                """,false),invoiceId);
        if (orders.isEmpty()) return false;
        var row = orders.getFirst();
        String expectedClassId = (String) row.get("expectedClassId");
        String targetClassId = (String) row.get("targetClassId");
        try {
            assign((String)row.get("id"),expectedClassId,targetClassId,null);
            return true;
        } catch (IllegalStateException unavailable) {
            return false;
        }
    }

    public List<Map<String, Object>> classes(String id) {
        var registration = registration(id);
        requireAssignable(registration);
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT c.id,c.class_code AS classCode,c.start_date AS starts,
                       c.max_students-(SELECT COUNT(*) FROM dang_ky_hoc_phan e WHERE e.class_id=c.id
                           AND e.status IN ('CONFIRMED','COMPLETED','PAID_PENDING_ASSIGNMENT','PENDING_PAYMENT'))
                       -(SELECT COUNT(*) FROM don_thanh_toan o JOIN chi_tiet_hoa_don d ON d.invoice_id=o.invoice_id
                           JOIN dang_ky_hoc_phan e ON e.id=d.enrollment_id WHERE o.class_id=c.id AND o.auto_place=TRUE
                           AND o.status IN ('PENDING','PAID_PENDING_ASSIGNMENT') AND e.class_id IS NULL
                           AND e.status IN ('PENDING_PAYMENT','PAID_PENDING_ASSIGNMENT')) AS remaining,
                       (SELECT GROUP_CONCAT(DISTINCT %s)
                          FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS shifts,
                         (SELECT GROUP_CONCAT(DISTINCT CASE DAYOFWEEK(l.lesson_date)
                              WHEN 2 THEN 'Thứ 2' WHEN 3 THEN 'Thứ 3' WHEN 4 THEN 'Thứ 4'
                              WHEN 5 THEN 'Thứ 5' WHEN 6 THEN 'Thứ 6' WHEN 7 THEN 'Thứ 7' ELSE 'Chủ nhật' END
                              ORDER BY DAYOFWEEK(l.lesson_date) SEPARATOR ' · ')
                          FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS studyDays
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id
                WHERE m.course_id=? AND m.status='ACTIVE' AND (? OR c.id<>?) AND c.status='OPEN'
                  AND c.finalized_at IS NULL AND c.start_date>DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id))
                  AND NOT EXISTS (SELECT 1 FROM dang_ky_hoc_phan e WHERE e.student_id=? AND e.class_id=c.id AND e.id<>?)
                HAVING remaining>0 ORDER BY c.start_date,c.class_code
                """.formatted(LESSON_SHIFT),false),registration.get("courseId"),waiting(registration),registration.get("classId"),registration.get("studentId"),id);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void place(String id, String expected, String target, String employee) {
        assignAndAudit(id,expected,target,employee);
    }

    public record Placement(@jakarta.validation.constraints.NotBlank String enrollmentId, String expectedClassId) {}

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void placeBatch(String target, List<Placement> placements, String employee) {
        if (placements.stream().map(Placement::enrollmentId).distinct().count()!=placements.size()) {
            throw new IllegalArgumentException("Danh sách có đăng ký trùng.");
        }
        var students = placements.stream().map(item -> registration(item.enrollmentId()).get("studentId").toString())
                .distinct().sorted().toList();
        for (String student : students) sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM hoc_vien WHERE id=? FOR UPDATE",false),student);
        for (Placement item : placements) assignAndAudit(item.enrollmentId(),item.expectedClassId(),target,employee);
    }

    private void assignAndAudit(String id,String expected,String target,String employee) {
        String action = assign(id,expected,target,null);
        if (action != null) audit(id,expected,target,employee,action);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void unassign(String id,String expected,String employee) {
        var initial = registration(id);
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM hoc_vien WHERE id=? FOR UPDATE",false),initial.get("studentId"));
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM khoa_hoc WHERE id=? FOR UPDATE",false),initial.get("courseId"));
        var locked = sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT class_id,status FROM dang_ky_hoc_phan WHERE id=? FOR UPDATE",false),id);
        if (!expected.equals(locked.get("class_id")) || !"CONFIRMED".equals(locked.get("status"))) {
            throw new IllegalStateException("Đăng ký đã thay đổi. Hãy tải lại danh sách.");
        }
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM lop_hoc WHERE id=? FOR UPDATE",false),expected);
        var row = registration(id);
        requireAssignable(row);
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM hoa_don WHERE id=? FOR UPDATE",false),row.get("invoiceId"));
        requireNoActivity(id,null);
        sql.update("UPDATE dang_ky_hoc_phan SET class_id=NULL,status='PAID_PENDING_ASSIGNMENT' WHERE id=?",id);
        sql.update("""
                UPDATE don_thanh_toan SET class_id=NULL,status='PAID_PENDING_ASSIGNMENT'
                WHERE invoice_id=? AND status='ENROLLED'
                """,row.get("invoiceId"));
        audit(id,expected,null,employee,"UNASSIGN");
        notifications.notifyStudent(row.get("studentId").toString(),"Đăng ký đã được đưa về danh sách chờ xếp lớp.");
    }

    private void audit(String id,String origin,String target,String employee,String action) {
        sql.update("""
                INSERT INTO lich_su_xep_lop(enrollment_id,from_class_id,to_class_id,employee_id,action)
                VALUES (?,?,?,?,?)
                """,id,origin,target,employee,action);
    }

    String assign(String id, String expected, String target, String approvedRequest) {
        new DemoScopeService(sql).actorEnrollment(id);
        new DemoScopeService(sql).actorTarget("CLASS",target);
        if (target == null || target.isBlank()) {
            throw new IllegalArgumentException("Hãy chọn lớp nhận.");
        }
        var initial = registration(id);
        Object studentId = initial.get("studentId");
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM hoc_vien WHERE id=? FOR UPDATE",false),studentId);
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM khoa_hoc WHERE id=? FOR UPDATE",false),initial.get("courseId"));
        var locked = sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT class_id,status FROM dang_ky_hoc_phan WHERE id=? FOR UPDATE",false),id);
        if (target.equals(locked.get("class_id")) && "CONFIRMED".equals(locked.get("status"))) return null;
        if (!Objects.equals(expected,locked.get("class_id"))) {
            throw new IllegalStateException("Đăng ký đã đổi lớp. Hãy tải lại danh sách.");
        }
        if (expected == null || expected.equals(target)) {
            sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM lop_hoc WHERE id=? FOR UPDATE",false),target);
        } else {
            sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM lop_hoc WHERE id IN (?,?) ORDER BY id FOR UPDATE",false),expected,target);
        }

        var current = registration(id);
        requireAssignable(current);
        if (waiting(current) && Boolean.TRUE.equals(sql.queryForObject(new DemoScopeService(sql).scopeRead(
                "SELECT " + WAITING_FOR_COURSE + " FROM dang_ky_hoc_phan e JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id JOIN hoa_don h ON h.id=d.invoice_id WHERE e.id=?",false),
                Boolean.class,id))) throw new IllegalStateException("Khóa học trước chưa kết thúc. Học viên đã chọn chờ học sau.");
        if (waiting(current) && !Boolean.TRUE.equals(sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT %s AND (co.entry_score IS NULL OR co.entry_score=0 OR (s.entrance_grading_model=co.grading_model AND s.entrance_score>=co.entry_score))
                FROM hoc_vien s JOIN khoa_hoc co ON co.id=? WHERE s.id=?
                """.formatted(ACTIVE_STUDENT),false),Boolean.class,current.get("courseId"),studentId))) {
            throw new IllegalStateException("Học viên không còn hoạt động hoặc chưa đạt điểm đầu vào của khóa.");
        }
        sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT id FROM hoa_don WHERE id=? FOR UPDATE",false),current.get("invoiceId"));
        var destinations = sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT c.class_code,c.max_students FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id
                WHERE c.id=? AND m.course_id=? AND m.status='ACTIVE'
                AND c.status='OPEN' AND c.finalized_at IS NULL AND c.start_date>DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id))
                """,false),target,current.get("courseId"));
        if (destinations.isEmpty()) throw new IllegalStateException("Lớp nhận phải còn mở và thuộc cùng khóa học.");
        if (waiting(current) && sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT COUNT(*) FROM lich_hoc WHERE class_id=? AND status<>'CANCELLED'
                """,false),Long.class,target)==0) {
            throw new IllegalStateException("Lớp nhận chưa có lịch học.");
        }
        var destination = destinations.getFirst();
        long occupied = sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT (SELECT COUNT(*) FROM dang_ky_hoc_phan WHERE class_id=? AND id<>
                          ? AND status IN ('CONFIRMED','COMPLETED','PAID_PENDING_ASSIGNMENT','PENDING_PAYMENT'))
                     +(SELECT COUNT(*) FROM don_thanh_toan o JOIN chi_tiet_hoa_don d ON d.invoice_id=o.invoice_id
                       JOIN dang_ky_hoc_phan e ON e.id=d.enrollment_id WHERE o.class_id=? AND o.auto_place=TRUE
                       AND o.status IN ('PENDING','PAID_PENDING_ASSIGNMENT') AND e.class_id IS NULL
                       AND e.status IN ('PENDING_PAYMENT','PAID_PENDING_ASSIGNMENT') AND e.id<>?)
                """,false), Long.class,target,id,target,id);
        if (occupied >= ((Number) destination.get("max_students")).longValue()) {
            throw new IllegalStateException("Lớp nhận đã đầy. Hãy chọn lớp khác.");
        }
        if (current.get("preferredShift") != null && sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT COUNT(*) FROM lich_hoc l
                WHERE class_id=? AND status<>'CANCELLED' AND
                    (%s)=?
                """.formatted(LESSON_SHIFT),false),Long.class,target,current.get("preferredShift"))==0) {
            throw new IllegalStateException("Lớp nhận chưa có lịch trong ca học học viên đã chọn.");
        }
        if (waiting(current) && !Boolean.TRUE.equals(sql.queryForObject(new DemoScopeService(sql).scopeRead(
                "SELECT " + MATCH_PREFERRED_DAYS + " FROM dang_ky_hoc_phan e WHERE e.id=?",false),Boolean.class,target,id))) {
            throw new IllegalStateException("Lịch của lớp có ngày học ngoài các ngày học viên đã chọn.");
        }
        if (sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM dang_ky_hoc_phan WHERE student_id=? AND class_id=? AND id<>?",false),
                Long.class,studentId,target,id)>0) throw new IllegalStateException("Học viên đã có hồ sơ ở lớp nhận.");
        requireNoActivity(id,approvedRequest);
        if (sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT COUNT(*) FROM lich_hoc target
                JOIN lich_hoc old ON old.lesson_date=target.lesson_date
                    AND old.start_time<target.end_time AND old.end_time>target.start_time
                JOIN dang_ky_hoc_phan e ON e.class_id=old.class_id
                WHERE target.class_id=? AND e.student_id=? AND e.id<>?
                  AND target.status<>'CANCELLED' AND old.status<>'CANCELLED'
                  AND e.status IN ('CONFIRMED','COMPLETED')
                """,false),Long.class,target,studentId,id)>0) throw new IllegalStateException("Lớp nhận trùng lịch của học viên.");

        sql.update("UPDATE dang_ky_hoc_phan SET class_id=?,status='CONFIRMED' WHERE id=?",target,id);
        sql.update("""
                UPDATE don_thanh_toan SET class_id=?,status='ENROLLED' WHERE invoice_id=?
                AND status IN ('ENROLLED','PAID_PENDING_ASSIGNMENT')
                """,
                target,current.get("invoiceId"));
        notifications.notifyStudent(studentId.toString(),"Bạn đã được xếp vào lớp " + destination.get("class_code") + ".");
        notifications.notifyTeacherForClass(target,"student-assigned:"+id,"ENROLLMENT",
                "Có học viên mới được xếp vào lớp " + destination.get("class_code") + ".","teach");
        return waiting(current) ? "ASSIGN" : "TRANSFER";
    }

    private void requireNoActivity(String id,String approvedRequest) {
        if (sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT (SELECT COUNT(*) FROM diem_danh WHERE enrollment_id=?)
                     + (SELECT COUNT(*) FROM diem_thi WHERE enrollment_id=?)
                     + (SELECT COUNT(*) FROM yeu_cau_hoc_vien WHERE enrollment_id=? AND status='PENDING' AND (? IS NULL OR id<>?))
                """,false),Long.class,id,id,id,approvedRequest,approvedRequest)>0) {
            throw new IllegalStateException("Đăng ký đã có điểm, điểm danh hoặc yêu cầu đang chờ xử lý.");
        }
    }

    private Map<String, Object> registration(String id) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead(REGISTRATION + " WHERE e.id=?",false),id).stream().findFirst().orElseThrow(() ->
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
