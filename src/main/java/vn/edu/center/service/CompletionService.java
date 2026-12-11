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
    @org.springframework.beans.factory.annotation.Autowired
    private BusinessTimeService businessTime;
    private final JdbcTemplate sql;
    private final CertificatePdf pdf;
    private final NotificationService notifications;
    private final CompletionTestModeService testMode;
    @org.springframework.beans.factory.annotation.Value("${app.local-qa.relax-schedule:false}")
    private boolean relaxLocalSchedule;
    @org.springframework.beans.factory.annotation.Value("${spring.datasource.url:}")
    private String datasourceUrl;
    @org.springframework.beans.factory.annotation.Value("${spring.profiles.active:}")
    private String activeProfiles;
    private boolean isLocalScheduleTest() {
        return relaxLocalSchedule && Arrays.asList(activeProfiles.split(",")).contains("local-qa")
                && datasourceUrl.matches("jdbc:mysql://127\\.0\\.0\\.1:(3306/red_english_test|33317/assessment_qa)(\\?.*)?");
    }

    public CompletionService(JdbcTemplate sql, CertificatePdf pdf, NotificationService notifications, CompletionTestModeService testMode) {
        this.sql = sql;
        this.pdf = pdf;
        this.notifications = notifications;
        this.testMode = testMode;
    }

    public List<Map<String,Object>> classes(String teacher) {
        var rows=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT c.id,c.class_code AS classCode,c.status,c.finalized_at AS finalizedAt,m.name AS moduleName,
                       k.id AS courseId,k.name AS courseName
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
                """ + (teacher == null ? "" : " WHERE c.teacher_id=?") + " ORDER BY c.class_code",false),
                teacher == null ? new Object[]{} : new Object[]{teacher});
        for (var row:rows) {
            String classId=(String)row.get("id"),courseId=(String)row.get("courseId");
            row.put("studentCount",sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM dang_ky_hoc_phan WHERE class_id=? AND status IN ('CONFIRMED','COMPLETED','FAILED')",false),Long.class,classId));
            row.put("passedCount",sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM ket_qua_cuoi_khoa r JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id WHERE e.class_id=? AND r.decision='PASS'",false),Long.class,classId));
            row.put("failedCount",sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM ket_qua_cuoi_khoa r JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id WHERE e.class_id=? AND r.decision='FAIL'",false),Long.class,classId));
            row.put("certificateCount",sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM chung_chi WHERE course_id=? AND student_id IN (SELECT student_id FROM dang_ky_hoc_phan WHERE class_id=?)",false),Long.class,courseId,classId));
            long eligible=0;
            var certificateCandidates=sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT DISTINCT e.student_id FROM ket_qua_cuoi_khoa r JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id WHERE e.class_id=? AND r.decision='PASS'",false),String.class,classId);
            for (String student:certificateCandidates) if (eligibleForCertificate(student,courseId)) eligible++;
            row.put("eligibleCertificateCount",eligible);
        }
        return rows;
    }

    private static final BigDecimal PASS_SCORE = new BigDecimal("5.00");
    public Map<String,Object> preview(String classId, String teacher) {
        var classroom = classroom(classId,false);
        if (teacher != null && !teacher.equals(classroom.get("teacher_id"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        String courseId=sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT course_id FROM hoc_phan WHERE id=?",false),String.class,classroom.get("module_id"));
        classroom.putAll(sql.queryForMap(new DemoScopeService(sql).scopeRead("""
            SELECT u.full_name AS teacherName,k.name AS courseName,
              (SELECT GROUP_CONCAT(DISTINCT r.name ORDER BY r.name SEPARATOR ', ') FROM lich_hoc l JOIN phong_hoc r ON r.id=l.room_id WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS rooms,
              (SELECT GROUP_CONCAT(DISTINCT CONCAT(WEEKDAY(l.lesson_date)+2,' ',TIME_FORMAT(l.start_time,'%H:%i'),'–',TIME_FORMAT(l.end_time,'%H:%i')) ORDER BY WEEKDAY(l.lesson_date),l.start_time SEPARATOR '|') FROM lich_hoc l WHERE l.class_id=c.id AND l.status<>'CANCELLED') AS classSchedule,
              (SELECT MIN(start_time) FROM lich_hoc WHERE class_id=c.id AND status<>'CANCELLED') AS classStartTime,
              (SELECT MAX(end_time) FROM lich_hoc WHERE class_id=c.id AND status<>'CANCELLED') AS classEndTime
            FROM lop_hoc c
            JOIN nhan_vien n ON n.id=c.teacher_id JOIN nguoi_dung u ON u.id=n.user_id
            JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id WHERE c.id=?
            """,false),classId));
        classroom.put("excludedCancelled",sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM dang_ky_hoc_phan WHERE class_id=? AND status='CANCELLED'",false),Long.class,classId));
        classroom.put("excludedOnHold",sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM dang_ky_hoc_phan WHERE class_id=? AND status='ON_HOLD'",false),Long.class,classId));
        BigDecimal passScore = classroom.get("completion_pass_score") instanceof BigDecimal configured
                ? configured : PASS_SCORE;
        String model = (String) classroom.get("grading_model");
        boolean legacy = "LEGACY".equals(model);
        boolean testModeEnabled = testMode.enabled();
        classroom.put("completionTestMode", false);
        classroom.put("businessTime", businessTime.info(classId));
        boolean finalOnly = classroom.get("finalized_at")==null || Boolean.TRUE.equals(classroom.get("final_only")) || classroom.get("final_only") instanceof Number number && number.intValue()!=0;
        classroom.put("final_only",finalOnly);
        boolean needsMidterm = !finalOnly && (legacy || "GENERAL_10".equals(model));
        String firstKind = legacy ? "LEGACY_MOCK" : "MIDTERM";
        var exams = sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id,title,exam_kind AS kind,starts_at AS startsAt,ends_at AS endsAt FROM lich_thi WHERE class_id=? ORDER BY starts_at,id",false),classId);
        int requiredGrades = (int) exams.stream().filter(exam -> "FINAL".equals(exam.get("kind")) || needsMidterm && firstKind.equals(exam.get("kind"))).count();
        boolean hasMock = !needsMidterm || exams.stream().anyMatch(exam -> firstKind.equals(exam.get("kind")));
        boolean hasFinal = exams.stream().anyMatch(exam -> "FINAL".equals(exam.get("kind")));
        var now=businessTime.now(classId);
        var lessons = sql.queryForMap(new DemoScopeService(sql).scopeRead("""
                SELECT COUNT(*) AS total,
                    COALESCE(SUM(TIMESTAMP(lesson_date,end_time)>?),0) AS future
                FROM lich_hoc WHERE class_id=? AND status<>'CANCELLED'
                """,false),now,classId);
        classroom.put("elapsedLessons",((Number)lessons.get("total")).longValue()-((Number)lessons.get("future")).longValue());
        classroom.put("totalLessons",lessons.get("total"));
        long totalLessons=((Number)lessons.get("total")).longValue();
        long futureLessons=((Number)lessons.get("future")).longValue();
        boolean lessonsComplete=totalLessons>0 && futureLessons==0;
        boolean classDateComplete=!((java.sql.Date)classroom.get("end_date")).toLocalDate().isAfter(now.toLocalDate());
        long officialCount=sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM lich_thi WHERE class_id=? AND (exam_kind='FINAL' OR (? AND exam_kind=?))",false),Long.class,classId,needsMidterm,firstKind);
        long pendingOfficial=sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM lich_thi WHERE class_id=? AND (exam_kind='FINAL' OR (? AND exam_kind=?)) AND ends_at>?",false),Long.class,classId,needsMidterm,firstKind,now);
        boolean examsComplete=hasFinal && officialCount>0 && pendingOfficial==0;
        boolean ended=lessonsComplete && classDateComplete && examsComplete;
        classroom.put("localScheduleTest",false);
        classroom.put("businessTimezone","Asia/Ho_Chi_Minh");
        long total = ((Number) lessons.get("total")).longValue();
        var students = sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT e.id AS enrollmentId,e.student_id AS studentId,s.student_code AS studentCode,u.full_name AS fullName,e.status AS enrollmentStatus,
                  COALESCE(grade.graded,0) AS graded,
                  CASE WHEN ?='LEGACY' AND NOT ? THEN ROUND((grade.firstScore+grade.finalExamScore)/2,2)
                       WHEN ?='GENERAL_10' AND NOT ? THEN ROUND((?/100)*grade.firstScore+(1-?/100)*grade.finalExamScore,2)
                       ELSE grade.finalExamScore END AS finalScore,
                  (SELECT COUNT(*) FROM diem_danh a JOIN lich_hoc l ON l.id=a.lesson_id
                   WHERE a.enrollment_id=e.id AND l.class_id=e.class_id AND l.status<>'CANCELLED') AS marked,
                  (SELECT COUNT(*) FROM diem_danh a JOIN lich_hoc l ON l.id=a.lesson_id
                   WHERE a.enrollment_id=e.id AND l.class_id=e.class_id AND l.status<>'CANCELLED'
                     AND a.attendance_status IN ('PRESENT','LATE')) AS attended
                FROM dang_ky_hoc_phan e JOIN hoc_vien s ON s.id=e.student_id JOIN nguoi_dung u ON u.id=s.user_id
                LEFT JOIN (
                    SELECT g.enrollment_id,COUNT(*) AS graded,
                           AVG(CASE WHEN x.kind=? THEN g.score END) AS firstScore,
                           AVG(CASE WHEN x.kind='FINAL' THEN g.score END) AS finalExamScore
                    FROM diem_thi g JOIN (
                        SELECT id, exam_kind AS kind FROM lich_thi WHERE class_id=?
                    ) x ON x.id=g.exam_id WHERE x.kind='FINAL' OR (? AND x.kind=?)
                    GROUP BY g.enrollment_id
                ) grade ON grade.enrollment_id=e.id
                WHERE e.class_id=? AND e.status IN ('CONFIRMED','COMPLETED','FAILED') ORDER BY u.full_name,e.id
                """,false),model,finalOnly,model,finalOnly,classroom.get("midterm_weight"),classroom.get("midterm_weight"),firstKind,classId,needsMidterm,firstKind,classId);
        for (var row : students) {
            String enrollment = (String)row.get("enrollmentId");
            long attended = ((Number)row.get("attended")).longValue();
            BigDecimal attendance = total==0 ? BigDecimal.ZERO : BigDecimal.valueOf(attended*100)
                    .divide(BigDecimal.valueOf(total),2,RoundingMode.HALF_UP);
            boolean gradesComplete = hasMock && hasFinal && ((Number)row.get("graded")).longValue()==requiredGrades;
            boolean paid = paid(enrollment);
            BigDecimal score=(BigDecimal)row.get("finalScore");
            boolean academic = gradesComplete && score != null && score.compareTo(passScore)>=0;
            if (!gradesComplete) row.put("finalScore", null);
            row.put("attendancePercent",attendance);
            row.put("totalLessons",total);
            row.put("missingGrades",requiredGrades-((Number)row.get("graded")).longValue() + (hasMock ? 0 : 1) + (hasFinal ? 0 : 1));
            row.put("missingAttendance",total-((Number)row.get("marked")).longValue());
            row.put("paid",paid);
            row.put("ready",ended && gradesComplete);
            row.put("decision",!gradesComplete ? "INCOMPLETE" : academic ? paid ? "PASS" : "FINANCIAL_HOLD" : "FAIL");
            if (classroom.get("finalized_at")!=null) {
                var saved=sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT * FROM ket_qua_cuoi_khoa WHERE enrollment_id=?",false),enrollment);
                if (!saved.isEmpty()) {
                    row.put("decision",saved.getFirst().get("decision"));
                    row.put("finalScore",saved.getFirst().get("final_score"));
                    row.put("attendancePercent",saved.getFirst().get("attendance_percent"));
                }
            }
            boolean certificateIssued=sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM chung_chi WHERE student_id=? AND course_id=?",false),Long.class,row.get("studentId"),courseId)>0;
            boolean certificateEligible=classroom.get("finalized_at")!=null && !certificateIssued && "PASS".equals(row.get("decision"))
                    && eligibleForCertificate((String)row.get("studentId"),courseId);
            if (!certificateIssued && "FINANCIAL_HOLD".equals(row.get("decision")) && paid && classroom.get("finalized_at")!=null)
                certificateEligible=true;
            row.put("certificateIssued",certificateIssued);
            row.put("certificateEligible",certificateEligible);
            row.put("issueReason",certificateIssued ? "Chứng chỉ đã được cấp." : !ended ? "Kỳ thi chính thức chưa kết thúc." : !gradesComplete
                    ? "Còn thiếu điểm bắt buộc." : "FAIL".equals(row.get("decision")) ? "Điểm tổng kết chưa đạt ngưỡng " + passScore + "."
                    : classroom.get("finalized_at")==null ? "Lớp chưa hoàn thành." : "FINANCIAL_HOLD".equals(row.get("decision")) ? "Học phí chưa hoàn tất." : !certificateEligible
                    ? "Chưa hoàn tất các học phần khác của khóa." : "Đủ điều kiện cấp chứng chỉ.");
        }
        var components=sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT g.enrollment_id AS enrollmentId,x.id AS examId,x.exam_kind AS kind,g.score,g.listening,g.reading_score AS reading,g.writing,g.speaking FROM diem_thi g JOIN lich_thi x ON x.id=g.exam_id WHERE x.class_id=? ORDER BY x.starts_at,x.id",false),classId);
        for(var row:students) row.put("components",components.stream().filter(g->row.get("enrollmentId").equals(g.get("enrollmentId"))).toList());
        boolean gradesComplete=!students.isEmpty() && students.stream().allMatch(r->r.get("finalScore")!=null && ((Number)r.get("missingGrades")).longValue()==0);
        boolean submitted=classroom.get("submitted_at")!=null, reviewed=classroom.get("reviewed_at")!=null, finalized=classroom.get("finalized_at")!=null;
        boolean active=!"CANCELLED".equals(classroom.get("status"));
        boolean canSubmit=teacher!=null && active && !submitted && !finalized && ended && gradesComplete && !students.isEmpty();
        boolean canReview=active && !finalized && !reviewed && submitted && ended && gradesComplete && !students.isEmpty();
        boolean canFinalize=active && !finalized && reviewed && ended && gradesComplete && lessonsComplete && classDateComplete;
        var checks=new java.util.ArrayList<Map<String,Object>>();
        checks.add(Map.of("key","lessons","label","Lịch học đã hoàn tất","complete",lessonsComplete,"reason",totalLessons==0?"Chưa có lịch học.":futureLessons>0?"Đã hoàn tất "+(totalLessons-futureLessons)+"/"+totalLessons+" buổi; còn "+futureLessons+" buổi chưa kết thúc.":"Đã hoàn tất "+totalLessons+"/"+totalLessons+" buổi."));
        checks.add(Map.of("key","exams","label","Kỳ thi chính thức đã hoàn tất","complete",examsComplete,"reason",!hasFinal?"Chưa có kỳ thi cuối khóa.":pendingOfficial>0?"Còn "+pendingOfficial+" kỳ thi bắt buộc chưa kết thúc.":"Các kỳ thi bắt buộc đã kết thúc."));
        checks.add(Map.of("key","grades","label","Đã nhập đủ điểm","complete",gradesComplete,"reason",gradesComplete?"Đủ điểm bắt buộc đã lưu.":students.isEmpty()?"Lớp chưa có học viên.":"Còn học viên thiếu điểm bắt buộc."));
        checks.add(Map.of("key","submitted","label","Giảng viên đã gửi kết quả","complete",submitted,"reason",submitted?"Đã nhận bảng điểm.":"Chờ giảng viên gửi kết quả."));
        checks.add(Map.of("key","reviewed","label","Kết quả đã được chốt","complete",reviewed,"reason",reviewed?"Đào tạo đã chốt điểm.":"Chưa chốt điểm."));
        checks.add(Map.of("key","endDate","label","Đã đến ngày kết thúc lớp","complete",classDateComplete,"reason",classDateComplete?"Đã đến ngày kết thúc.":"Chưa đến ngày kết thúc lớp."));
        checks.add(Map.of("key","classComplete","label","Lớp đã hoàn thành","complete",finalized,"reason",finalized?"Đã lưu trạng thái hoàn thành.":"Chỉ hoàn thành sau khi đủ điều kiện và được xác nhận."));
        var reasons=new java.util.ArrayList<String>();
        if(!active) reasons.add("Lớp đã hủy.");
        for(var check:checks) if(!Boolean.TRUE.equals(check.get("complete"))) reasons.add((String)check.get("reason"));
        var actions=Map.of("canSubmit",canSubmit,"canReview",canReview,"canFinalize",canFinalize,"canIssue",students.stream().anyMatch(r->Boolean.TRUE.equals(r.get("certificateEligible"))),"canTest",false,"blockingReasons",reasons);
        return Map.of("classroom",classroom,"exams",exams,"students",students,"ended",ended,"checks",checks,"actions",actions,"lessonsComplete",lessonsComplete,"examsComplete",examsComplete,"gradesComplete",gradesComplete,"classComplete",finalized);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void policy(String classId, BigDecimal passScore, BigDecimal attendance, Map<String,BigDecimal> weights) {
        var classroom=classroom(classId,true);
        if (classroom.get("submitted_at")!=null || classroom.get("finalized_at")!=null || !"LEGACY".equals(classroom.get("grading_model"))) throw new IllegalStateException("Không thể thay đổi quy chế đã lưu cho lớp.");
        Set<String> ids=new HashSet<>(sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM lich_thi WHERE class_id=?",false),String.class,classId));
        if (!ids.equals(weights.keySet())) throw new IllegalStateException("Danh sách kỳ thi đã thay đổi. Hãy tải lại.");
        sql.update("UPDATE lop_hoc SET completion_pass_score=?,completion_attendance=0 WHERE id=?",passScore,classId);
        weights.forEach((id,weight)->sql.update("UPDATE lich_thi SET grade_weight=? WHERE id=? AND class_id=?",weight,id,classId));
    }

    private void requireCompleteGrades(String classId) {
        var view = preview(classId,null);
        @SuppressWarnings("unchecked")
        var students=(List<Map<String,Object>>)view.get("students");
        if (!Boolean.TRUE.equals(view.get("ended")) || students.isEmpty() || students.stream().anyMatch(s -> !Boolean.TRUE.equals(s.get("ready"))))
            throw new IllegalStateException("Kỳ thi cuối khóa phải kết thúc và mọi học viên phải có đủ điểm cuối khóa đã lưu.");
    }

    @Transactional
    public void submitGrades(String classId,String teacher) {
        var c=classroom(classId,true);
        if (!teacher.equals(c.get("teacher_id"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (c.get("submitted_at")!=null || c.get("finalized_at")!=null || "CANCELLED".equals(c.get("status"))) throw new IllegalStateException("Không thể gửi điểm lớp này.");
        requireCompleteGrades(classId);
        sql.update("UPDATE lop_hoc SET final_only=TRUE,submitted_at=? WHERE id=?",businessTime.now(classId),classId);
    }

    @Transactional
    public void reviewGrades(String classId,String employee) {
        var c=classroom(classId,true);
        if (c.get("submitted_at")==null || c.get("reviewed_at")!=null || c.get("finalized_at")!=null) throw new IllegalStateException("Chưa nhận điểm hoặc điểm đã chốt.");
        requireCompleteGrades(classId);
        sql.update("UPDATE lop_hoc SET reviewed_at=?,reviewed_by=? WHERE id=?",businessTime.now(classId),employee,classId);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void finalizeClass(String classId,String employee) { finalizeClassInternal(classId,employee,false); }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void finalizeClassTest(String classId,String employee) { throw new ResponseStatusException(HttpStatus.CONFLICT,"Dùng chuyển giai đoạn lớp demo, nhập điểm và hoàn thành theo quy trình bình thường."); }

    private void finalizeClassInternal(String classId,String employee,boolean testRun) {
        var classroom=classroom(classId,true);
        if (classroom.get("finalized_at")!=null) throw new IllegalStateException("Lớp đã hoàn thành.");
        boolean testModeEnabled = false;
        if (testRun && !testModeEnabled) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if ("CANCELLED".equals(classroom.get("status")) || (!testModeEnabled && classroom.get("reviewed_at")==null)) throw new IllegalStateException("Lớp chưa được chốt điểm hoặc đã hủy.");
        var view=preview(classId,null);
        @SuppressWarnings("unchecked")
        var rows=(List<Map<String,Object>>)view.get("students");
        if (rows.isEmpty() || (!testModeEnabled && (!Boolean.TRUE.equals(((Map<?,?>)view.get("actions")).get("canFinalize"))
                || rows.stream().anyMatch(row->!Boolean.TRUE.equals(row.get("ready")))))) {
            throw new IllegalStateException("Lớp và kỳ thi phải kết thúc, đồng thời phải nhập đủ điểm trước khi chốt.");
        }
        var module=sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT course_id,duration_hours FROM hoc_phan WHERE id=?",false),classroom.get("module_id"));
        for (var row:rows) {

            String enrollment=(String)row.get("enrollmentId");
            sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM dang_ky_hoc_phan WHERE id=? FOR UPDATE",false),enrollment);
            lockInvoice(enrollment);
            String decision=(String)row.get("decision");
            if (!testModeEnabled && "PASS".equals(decision) && !paid(enrollment)) decision="FINANCIAL_HOLD";
            sql.update("""
                    INSERT INTO ket_qua_cuoi_khoa(enrollment_id,course_id,module_id,duration_hours,final_score,
                        attended_lessons,total_lessons,attendance_percent,pass_score,minimum_attendance,decision,finalized_by,finalized_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)
                    """,enrollment,module.get("course_id"),classroom.get("module_id"),module.get("duration_hours"),row.get("finalScore"),
                    row.get("attended"),row.get("totalLessons"),row.get("attendancePercent"),
                    view.get("classroom") instanceof Map<?,?> info && info.get("completion_pass_score") instanceof BigDecimal configured
                            ? configured : PASS_SCORE,
                    BigDecimal.ZERO,decision,employee,businessTime.now(classId));
            sql.update("UPDATE dang_ky_hoc_phan SET status=? WHERE id=?",
                    "PASS".equals(decision) ? "COMPLETED" : "FAIL".equals(decision) ? "FAILED" : "CONFIRMED",enrollment);
            notifications.notifyStudent((String)row.get("studentId"),"Đã chốt kết quả lớp "+classroom.get("class_code")+".");
        }
        sql.update("UPDATE lop_hoc SET finalized_at=?,finalized_by=?,status='CLOSED' WHERE id=?",businessTime.now(classId),employee,classId);


    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void issue(String classId,String enrollment,String employee) {
        var classroom=classroom(classId,true);
        if (classroom.get("finalized_at")==null) throw new IllegalStateException("Lớp chưa chốt kết quả.");
        var registration=sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT * FROM dang_ky_hoc_phan WHERE id=? AND class_id=? FOR UPDATE",false),enrollment,classId)
                .stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        var result=sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT * FROM ket_qua_cuoi_khoa WHERE enrollment_id=?",false),enrollment);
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
        var courseInfo=sql.queryForMap(new DemoScopeService(sql).scopeRead("SELECT name FROM khoa_hoc WHERE id=? FOR UPDATE",false),course);
        if (sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM chung_chi WHERE student_id=? AND course_id=?",false),Long.class,student,course)>0) throw new IllegalStateException("Giấy chứng nhận đã được cấp.");
        var modules=sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM hoc_phan WHERE course_id=? AND status='ACTIVE' ORDER BY sequence_number",false),String.class,course);
        BigDecimal weighted=BigDecimal.ZERO;
        String model=null;
        BigDecimal lastScore=null;
        long hours=0,attended=0,total=0;
        for (String module:modules) {
            var matches=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                    SELECT r.*,c.grading_model FROM ket_qua_cuoi_khoa r JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id JOIN lop_hoc c ON c.id=e.class_id
                    WHERE e.student_id=? AND r.module_id=?
                      AND e.status='COMPLETED' AND r.decision='PASS'
                    ORDER BY r.finalized_at DESC,r.enrollment_id
                    """,false),student,module);
            var result=matches.stream().filter(r->paid((String)r.get("enrollment_id"))).findFirst()
                    .orElseThrow(()->new IllegalStateException("Chưa đạt đủ các học phần hoặc chưa hoàn tất học phí."));
            String moduleModel=(String)result.get("grading_model");
            if (model!=null && !model.equals(moduleModel)) throw new IllegalStateException("Các học phần khác thang điểm. Cần Đào tạo đối chiếu kết quả.");
            model=moduleModel;
            long duration=((Number)result.get("duration_hours")).longValue();
            lastScore=(BigDecimal)result.get("final_score");
            weighted=weighted.add(((BigDecimal)result.get("final_score")).multiply(BigDecimal.valueOf(duration)));
            hours+=duration;
            attended+=((Number)result.get("attended_lessons")).longValue();
            total+=((Number)result.get("total_lessons")).longValue();
        }
        if (modules.isEmpty() || hours==0) {

            return;
        }
        BigDecimal score=("TOEIC_LR".equals(model) || "IELTS".equals(model)) ? lastScore : weighted.divide(BigDecimal.valueOf(hours),2,RoundingMode.HALF_UP);
        BigDecimal attendance=total==0 ? BigDecimal.ZERO : BigDecimal.valueOf(attended*100).divide(BigDecimal.valueOf(total),2,RoundingMode.HALF_UP);
        saveCertificate(student,course,employee,score,attendance,(String)courseInfo.get("name"),model);
    }

    private void saveCertificate(String student,String course,String employee,BigDecimal score,
            BigDecimal attendance,String courseName,String model) {
        String name=sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT u.full_name FROM hoc_vien s JOIN nguoi_dung u ON u.id=s.user_id WHERE s.id=?",false),String.class,student);
        String id=UUID.randomUUID().toString(),token=UUID.randomUUID().toString();
        sql.update("""
                INSERT INTO chung_chi(id,verification_token,student_id,course_id,student_name,course_name,final_score,attendance_percent,issued_by,grading_model)
                VALUES (?,?,?,?,?,?,?,?,?,?)
                """,id,token,student,course,name,courseName,score,attendance,employee,model);
        String code="CC"+sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT certificate_number FROM chung_chi WHERE id=?",false),Long.class,id);
        String studentCode=sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT student_code FROM hoc_vien WHERE id=?",false),String.class,student);
        java.time.LocalDateTime completed=sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT MAX(r.finalized_at) FROM ket_qua_cuoi_khoa r JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id
                WHERE e.student_id=? AND r.course_id=? AND e.status='COMPLETED' AND r.decision='PASS'
                """,false),java.time.LocalDateTime.class,student,course);
        java.time.LocalDate completedAt=completed==null ? java.time.LocalDate.now() : completed.toLocalDate();
        java.time.LocalDate issuedAt=sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COALESCE(MAX(t.business_now),UTC_TIMESTAMP()+INTERVAL 7 HOUR) FROM demo_class_clock t JOIN lop_hoc c ON c.id=t.class_id JOIN hoc_phan m ON m.id=c.module_id WHERE m.course_id=?",false),java.time.LocalDateTime.class,course).toLocalDate();
        sql.update("UPDATE chung_chi SET pdf=? WHERE id=?",pdf.create(code,studentCode,name,courseName,
                score.toPlainString(),model,completedAt,issuedAt),id);
        if(new DemoScopeService(sql).dataset("COURSE",course)!=null)sql.update("UPDATE chung_chi SET issued_at=? WHERE id=?",issuedAt.atStartOfDay(),id);
        notifications.notifyStudent(student,"Đã cấp chứng chỉ "+code+" cho khóa "+courseName+".");
    }

    private boolean paid(String enrollment) {
        return sql.queryForObject(new DemoScopeService(sql).scopeRead("""
                SELECT COUNT(*) FROM chi_tiet_hoa_don d JOIN hoa_don i ON i.id=d.invoice_id
                WHERE d.enrollment_id=? AND i.status='PAID' AND i.total_paid=i.total_due
                  AND (SELECT COALESCE(SUM(g.amount),0) FROM giao_dich g WHERE g.invoice_id=i.id AND g.status='SUCCESS')>=i.total_due
                  AND NOT EXISTS(SELECT 1 FROM hoan_tien_demo f WHERE f.invoice_id=i.id)
                """,false),Long.class,enrollment)>0;
    }

    private boolean eligibleForCertificate(String student,String course) {
        if (sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) FROM chung_chi WHERE student_id=? AND course_id=?",false),Long.class,student,course)>0) return false;
        var modules=sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT id FROM hoc_phan WHERE course_id=? AND status='ACTIVE' ORDER BY sequence_number",false),String.class,course);
        if (modules.isEmpty()) return false;
        for (String module:modules) {
            var passes=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                    SELECT e.id FROM ket_qua_cuoi_khoa r JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id
                    WHERE e.student_id=? AND r.module_id=?
                      AND e.status='COMPLETED' AND r.decision='PASS'
                    ORDER BY r.finalized_at DESC,r.enrollment_id
                    """,false),String.class,student,module);
            if (passes.stream().noneMatch(this::paid)) return false;
        }
        return true;
    }

    private void lockInvoice(String enrollment) {
        sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT i.id FROM hoa_don i JOIN chi_tiet_hoa_don d ON d.invoice_id=i.id WHERE d.enrollment_id=? FOR UPDATE
                """,false),enrollment);
    }

    private Map<String,Object> classroom(String id,boolean lock) {
        new DemoScopeService(sql).actorTarget("CLASS",id);
        return sql.queryForList(new DemoScopeService(sql).scopeRead("SELECT * FROM lop_hoc WHERE id=?"+(lock?" FOR UPDATE":""),false),id)
                .stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public List<Map<String,Object>> results(String student) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT c.class_code AS classCode,k.name AS courseName,m.name AS moduleName,r.final_score AS finalScore,
                       r.attendance_percent AS attendancePercent,r.decision,r.finalized_at AS finalizedAt,
                       EXISTS(SELECT 1 FROM chung_chi x WHERE x.student_id=e.student_id AND x.course_id=r.course_id) AS certificateIssued
                FROM ket_qua_cuoi_khoa r JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id
                JOIN lop_hoc c ON c.id=e.class_id JOIN hoc_phan m ON m.id=r.module_id
                JOIN khoa_hoc k ON k.id=r.course_id
                WHERE e.student_id=? ORDER BY r.finalized_at DESC,c.class_code
                """,false),student);
    }

    public List<Map<String,Object>> classHistory(String student) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT e.id AS enrollmentId,e.status AS enrollmentStatus,e.registered_at AS registeredAt,
                       e.preferred_shift AS preferredShift,e.preferred_days AS preferredDays,
                       COALESCE(e.course_id,m.course_id) AS courseId,k.name AS courseName,m.name AS moduleName,
                       c.id AS classId,c.class_code AS classCode,c.status AS classStatus,
                       c.start_date AS startDate,c.end_date AS endDate,c.finalized_at AS classFinalizedAt,
                       c.grading_model AS gradingModel,teacher.full_name AS teacherName,r.final_score AS finalScore,r.decision,
                       r.finalized_at AS finalizedAt,
                       (SELECT GROUP_CONCAT(DISTINCT room.name ORDER BY room.name SEPARATOR ', ')
                        FROM lich_hoc lesson JOIN phong_hoc room ON room.id=lesson.room_id
                        WHERE lesson.class_id=c.id AND lesson.status<>'CANCELLED') AS rooms,
                       (SELECT GROUP_CONCAT(DISTINCT CONCAT(WEEKDAY(lesson.lesson_date)+2,' ',
                                  TIME_FORMAT(lesson.start_time,'%H:%i'),'–',TIME_FORMAT(lesson.end_time,'%H:%i'))
                                  ORDER BY WEEKDAY(lesson.lesson_date),lesson.start_time SEPARATOR '|')
                        FROM lich_hoc lesson WHERE lesson.class_id=c.id AND lesson.status<>'CANCELLED') AS classSchedule,
                       (SELECT TIME_FORMAT(MIN(lesson.start_time),'%H:%i')
                        FROM lich_hoc lesson WHERE lesson.class_id=c.id AND lesson.status<>'CANCELLED') AS classStartTime,
                       (SELECT TIME_FORMAT(MAX(lesson.end_time),'%H:%i')
                        FROM lich_hoc lesson WHERE lesson.class_id=c.id AND lesson.status<>'CANCELLED') AS classEndTime,
                       EXISTS(SELECT 1 FROM chung_chi certificate
                              WHERE certificate.student_id=e.student_id AND certificate.course_id=COALESCE(e.course_id,m.course_id)) AS certificateIssued,
                       (SELECT GROUP_CONCAT(CONCAT(DATE_FORMAT(a.performed_at,'%d/%m/%Y %H:%i'),': ',
                                  COALESCE(origin.class_code,'—'),' → ',COALESCE(destination.class_code,'—'))
                                  ORDER BY a.id SEPARATOR '; ')
                        FROM lich_su_xep_lop a
                        LEFT JOIN lop_hoc origin ON origin.id=a.from_class_id
                        LEFT JOIN lop_hoc destination ON destination.id=a.to_class_id
                        WHERE a.enrollment_id=e.id AND a.from_class_id IS NOT NULL AND a.to_class_id IS NOT NULL AND a.from_class_id<>a.to_class_id) AS transferHistory
                FROM dang_ky_hoc_phan e
                LEFT JOIN lop_hoc c ON c.id=e.class_id
                LEFT JOIN hoc_phan m ON m.id=c.module_id
                JOIN khoa_hoc k ON k.id=COALESCE(e.course_id,m.course_id)
                LEFT JOIN nhan_vien instructor ON instructor.id=c.teacher_id
                LEFT JOIN nguoi_dung teacher ON teacher.id=instructor.user_id
                LEFT JOIN ket_qua_cuoi_khoa r ON r.enrollment_id=e.id
                WHERE e.student_id=?
                ORDER BY COALESCE(r.finalized_at,c.end_date,e.registered_at) DESC,e.id DESC
                """,false),student);
    }

    public List<Map<String,Object>> certificates(String student) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT id,grading_model AS gradingModel,CONCAT('CC',certificate_number) AS code,course_name AS courseName,
                    final_score AS finalScore,attendance_percent AS attendancePercent,issued_at AS issuedAt
                FROM chung_chi WHERE student_id=? AND pdf IS NOT NULL ORDER BY issued_at DESC,certificate_number DESC
                """,false),student);
    }

    public byte[] download(String student,String id) {
        return sql.query(new DemoScopeService(sql).scopeRead("SELECT pdf FROM chung_chi WHERE id=? AND student_id=? AND pdf IS NOT NULL",false),
                (row,index)->row.getBytes(1),id,student).stream().findFirst()
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public int issueEligible(String classId,String employee) {
        var c=classroom(classId,true);
        if(c.get("finalized_at")==null) throw new IllegalStateException("Lớp chưa hoàn thành.");
        @SuppressWarnings("unchecked")
        var rows=(List<Map<String,Object>>)preview(classId,null).get("students");
        int issued=0;
        for(var row:rows) if(Boolean.TRUE.equals(row.get("certificateEligible"))) {
            issue(classId,(String)row.get("enrollmentId"),employee);
            issued++;
        }
        return issued;
    }
    public List<Map<String,Object>> issued(String query) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
            SELECT id,CONCAT('CC',certificate_number) AS code,student_name AS studentName,course_name AS courseName,issued_at AS issuedAt
            FROM chung_chi WHERE pdf IS NOT NULL AND (?='' OR CONCAT('CC',certificate_number)=?)
            ORDER BY issued_at DESC,certificate_number DESC LIMIT 100
            """,false),query,query);
    }
    public byte[] trainingPdf(String id) {
        return sql.query(new DemoScopeService(sql).scopeRead("SELECT pdf FROM chung_chi WHERE id=? AND pdf IS NOT NULL",false),(r,i)->r.getBytes(1),id)
            .stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    public List<Map<String,Object>> studentExams(String student) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
            SELECT x.id,x.title,x.exam_kind AS examKind,x.starts_at AS startsAt,x.ends_at AS endsAt,x.room,c.class_code AS classCode,
                c.grading_model AS gradingModel,(SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id) AS businessNow,g.score,g.listening,g.reading_score AS reading,g.writing,g.speaking
            FROM dang_ky_hoc_phan e JOIN lop_hoc c ON c.id=e.class_id JOIN lich_thi x ON x.class_id=c.id
            LEFT JOIN diem_thi g ON g.exam_id=x.id AND g.enrollment_id=e.id AND (c.reviewed_at IS NOT NULL OR c.finalized_at IS NOT NULL)
            WHERE e.student_id=? AND e.status IN ('CONFIRMED','COMPLETED','FAILED') ORDER BY x.starts_at DESC
            """,false),student);
    }
    public Map<String,Object> verify(String token) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT CONCAT('CC',certificate_number) AS code,student_name AS studentName,
                    course_name AS courseName,issued_at AS issuedAt FROM chung_chi
                WHERE verification_token=? AND pdf IS NOT NULL
                """,false),token).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
