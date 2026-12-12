package vn.edu.center.controller;

import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/training/exams")
public class ExamManagementController {
    private static final String INVIGILATORS = """
            FROM nhan_vien n JOIN nguoi_dung u ON u.id = n.user_id
            JOIN tai_khoan a ON a.user_id = n.user_id
            JOIN tai_khoan_vai_tro r ON r.account_id = a.id
            WHERE n.status = 'ACTIVE' AND n.deleted = FALSE
              AND a.status = 'ACTIVE' AND r.role_id IN ('TEACHER','TRAINING_STAFF')
            """;

    private final JdbcTemplate sql;

    public ExamManagementController(JdbcTemplate sql) {
        this.sql = sql;
    }

    @GetMapping
    public List<Map<String, Object>> exams() {
        return sql.queryForList("""
                SELECT x.id, x.title,c.grading_model AS gradingModel, c.class_code, x.class_id AS classId,
                       c.course_id AS courseId, x.room, x.exam_format,x.invigilator_id,
                       DATE_FORMAT(x.starts_at, '%Y-%m-%d %H:%i:%s') AS starts_at,
                       DATE_FORMAT(x.ends_at, '%Y-%m-%d %H:%i:%s') AS ends_at
                FROM lich_thi x JOIN lop_hoc c ON c.id = x.class_id
                WHERE c.status<>'CANCELLED'
                ORDER BY x.starts_at, x.id
                """);
    }

    @GetMapping("/invigilators")
    public List<Map<String, Object>> invigilators(@RequestParam(defaultValue = "false") boolean teachersOnly) {
        return sql.queryForList("SELECT DISTINCT n.id, n.employee_code, u.full_name " + INVIGILATORS
                + (teachersOnly ? " AND r.role_id='TEACHER'" : "")
                + " ORDER BY u.full_name, n.id");
    }

    @PutMapping("/{examId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void update(@PathVariable String examId, @Valid @RequestBody ExamDetails details) {
        String classId=sql.queryForList("SELECT class_id FROM lich_thi WHERE id=?",String.class,examId)
                .stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        var classroom=sql.queryForMap("SELECT finalized_at,submitted_at,grading_model,status FROM lop_hoc WHERE id=? FOR UPDATE",classId);
        if (!"LEGACY".equals(classroom.get("grading_model")) || classroom.get("submitted_at")!=null) throw new IllegalStateException("Lịch thi chính thức do giảng viên phụ trách lớp quản lý.");
        if ("CANCELLED".equals(classroom.get("status"))) throw new IllegalStateException("Lớp đã hủy.");
        if (classroom.get("finalized_at")!=null) throw new IllegalStateException("Lớp đã chốt kết quả.");
        var ended = sql.queryForObject("SELECT ends_at<CURRENT_TIMESTAMP FROM lich_thi WHERE id=? FOR UPDATE",
                Boolean.class, examId);
        if (Boolean.TRUE.equals(ended)) throw new IllegalStateException("Lịch thi đã diễn ra chỉ được xem.");
        if (sql.queryForObject("""
                SELECT COUNT(*) FROM lich_thi x JOIN lich_thi y ON x.id<>y.id AND x.room=y.room
                    AND x.starts_at=y.starts_at AND x.ends_at=y.ends_at AND x.title=y.title
                WHERE x.id=? AND x.exam_format='ONSITE' AND y.exam_format='ONSITE'
                  AND EXISTS(SELECT 1 FROM lop_hoc c WHERE c.id=y.class_id AND c.status<>'CANCELLED')
                """,Long.class,examId)>0) {
            throw new IllegalStateException("Kỳ thi ghép phải được quản lý như một lịch chung.");
        }
        if (sql.queryForList("SELECT n.id " + INVIGILATORS + " AND n.id = ?",String.class,details.invigilatorId()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Giám thị phải là giảng viên hoặc nhân viên Đào tạo đang hoạt động.");
        }
        if ((details.startsAt()==null)!=(details.endsAt()==null)) throw new IllegalArgumentException("Hãy nhập cả giờ bắt đầu và kết thúc.");
        if (details.startsAt()!=null) {
            if (!details.endsAt().isAfter(details.startsAt()) || details.endsAt().isBefore(java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")))) {
                throw new IllegalArgumentException("Giờ kết thúc phải sau giờ bắt đầu và chưa qua.");
            }
            if (sql.queryForObject("""
                    SELECT COUNT(*) FROM lich_thi
                    WHERE id<>? AND starts_at<? AND ends_at>?
                    AND EXISTS(SELECT 1 FROM lop_hoc c WHERE c.id=lich_thi.class_id AND c.status<>'CANCELLED') AND
                    (class_id=? OR (exam_format='ONSITE' AND ?='ONSITE' AND room=?))
                    """,Long.class,examId,details.endsAt(),details.startsAt(),classId,details.format().name(),details.room().strip())>0) {
                throw new IllegalStateException("Trùng lịch thi của lớp hoặc phòng.");
            }
            sql.update("UPDATE lich_thi SET starts_at=?,ends_at=? WHERE id=?",details.startsAt(),details.endsAt(),examId);
        }
        sql.update("UPDATE lich_thi SET room = ?, exam_format = ?,invigilator_id=? WHERE id = ?",
                details.room().strip(), details.format().name(),details.invigilatorId(), examId);
    }

    @GetMapping("/options")
    public Map<String,Object> batchOptions() {
        return Map.of("courses",sql.queryForList("""
                SELECT id,name FROM khoa_hoc WHERE status='ACTIVE' AND catalog_listed=TRUE ORDER BY name
                """),"classes",sql.queryForList("""
                SELECT c.id,c.class_code AS classCode,k.id AS courseId,k.name AS courseName,
                       (SELECT COUNT(*) FROM dang_ky_hoc e WHERE e.class_id=c.id AND e.status='CONFIRMED') AS students
                FROM lop_hoc c JOIN khoa_hoc k ON k.id=c.course_id
                WHERE c.status IN ('OPEN','IN_PROGRESS') AND c.finalized_at IS NULL
                ORDER BY k.name,c.class_code
                """),"rooms",sql.queryForList("SELECT id,name,capacity FROM phong_hoc WHERE status='AVAILABLE' ORDER BY capacity,name"));
    }

    @PutMapping("/joint")
    @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Map<String,Object> updateJoint(@Valid @RequestBody JointUpdate update) {
        return saveJoint(update.exam(), update);
    }

    private Map<String,Object> saveJoint(JointExam body, JointUpdate edit) {
        var now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        if (!body.endsAt().isAfter(body.startsAt())) {
            throw new InvalidExamInput("Giờ kết thúc phải sau giờ bắt đầu.");
        }
        if (edit == null && !body.startsAt().isAfter(now)) {
            throw new InvalidExamInput("Giờ bắt đầu đã đến hoặc đã qua. Hãy chọn giờ bắt đầu trong tương lai (giờ Việt Nam).");
        }
        if (!body.endsAt().isAfter(now)) {
            throw new InvalidExamInput("Giờ kết thúc phải sau thời điểm hiện tại (giờ Việt Nam).");
        }
        var classes=body.classIds().stream().sorted().toList();
        for (String id:classes) {
            var classroom=sql.queryForList("""
                    SELECT c.id FROM lop_hoc c
                    WHERE c.id=? AND c.status IN ('OPEN','IN_PROGRESS') AND c.finalized_at IS NULL AND c.submitted_at IS NULL AND c.grading_model='LEGACY'
                      AND c.course_id=? FOR UPDATE
                    """,String.class,id,body.courseId());
            if (classroom.isEmpty()) throw new IllegalStateException("Một lớp đã đổi trạng thái hoặc không thuộc khóa đã chọn.");
        }
        var current = edit == null ? Map.<String,String>of() : lockJoint(edit, body.classIds());
        var existing = new java.util.ArrayList<>(current.values());
        var rooms=sql.queryForList("SELECT name,capacity FROM phong_hoc WHERE id=? AND status='AVAILABLE' FOR UPDATE",body.roomId());
        if (rooms.isEmpty()) throw new IllegalStateException("Phòng thi không còn khả dụng.");
        String room=(String)rooms.getFirst().get("name");
        int capacity=((Number)rooms.getFirst().get("capacity")).intValue();
        long seats=0;
        for (String id:classes) {
            seats+=sql.queryForObject("SELECT COUNT(*) FROM dang_ky_hoc WHERE class_id=? AND status='CONFIRMED'",Long.class,id);
            rejectExamOverlap("SELECT COUNT(*) FROM lich_thi x WHERE x.class_id=? AND x.starts_at<? AND x.ends_at>?",
                    existing,id,body.endsAt(),body.startsAt());
            rejectOverlap("""
                    SELECT COUNT(*) FROM lich_hoc WHERE class_id=? AND status<>'CANCELLED'
                    AND TIMESTAMP(lesson_date,start_time)<? AND TIMESTAMP(lesson_date,end_time)>?
                    """,id,body.endsAt(),body.startsAt());
        }
        if (seats>capacity) throw new IllegalStateException("Phòng không đủ sức chứa cho các lớp đã chọn.");
        rejectExamOverlap("SELECT COUNT(*) FROM lich_thi x WHERE x.room=? AND x.exam_format='ONSITE' AND x.starts_at<? AND x.ends_at>? AND EXISTS(SELECT 1 FROM lop_hoc c WHERE c.id=x.class_id AND c.status<>'CANCELLED')",
                existing,room,body.endsAt(),body.startsAt());
        rejectOverlap("""
                SELECT COUNT(*) FROM lich_hoc WHERE room_id=? AND status<>'CANCELLED'
                AND TIMESTAMP(lesson_date,start_time)<? AND TIMESTAMP(lesson_date,end_time)>?
                """,body.roomId(),body.endsAt(),body.startsAt());
        String employee=body.invigilatorId();
        if (sql.queryForList("SELECT n.id " + INVIGILATORS + " AND n.id=? FOR UPDATE",String.class,employee).isEmpty()) {
            throw new InvalidExamInput("Giám thị phải là giảng viên hoặc nhân viên Đào tạo đang hoạt động.");
        }
        rejectExamOverlap("""
                SELECT COUNT(*) FROM lich_thi x WHERE x.invigilator_id=? AND x.starts_at<? AND x.ends_at>?
                  AND EXISTS(SELECT 1 FROM lop_hoc c WHERE c.id=x.class_id AND c.status<>'CANCELLED')
                """,existing,employee,body.endsAt(),body.startsAt());
        var ids=new java.util.ArrayList<String>();
        for (String id:classes) {
            String examId=current.get(id);
            if (examId == null) {
                examId=java.util.UUID.randomUUID().toString();
                sql.update("INSERT INTO lich_thi(id,class_id,title,starts_at,ends_at,room,invigilator_id) VALUES (?,?,?,?,?,?,?)",
                        examId,id,body.title().strip(),body.startsAt(),body.endsAt(),room,body.invigilatorId());
            } else {
                sql.update("UPDATE lich_thi SET title=?,starts_at=?,ends_at=?,room=?,invigilator_id=? WHERE id=?",
                        body.title().strip(),body.startsAt(),body.endsAt(),room,body.invigilatorId(),examId);
            }
            ids.add(examId);
        }
        return Map.of("ids",ids);
    }

    private Map<String,String> lockJoint(JointUpdate edit,Set<String> classIds) {
        var rows=sql.queryForList("""
                SELECT id,class_id FROM lich_thi
                WHERE exam_format='ONSITE' AND title=? AND room=? AND starts_at=? AND ends_at=?
                  AND ends_at>=CURRENT_TIMESTAMP
                  AND EXISTS(SELECT 1 FROM lop_hoc c WHERE c.id=lich_thi.class_id AND c.status<>'CANCELLED')
                ORDER BY id FOR UPDATE
                """,edit.expectedTitle(),edit.expectedRoom(),edit.expectedStart(),edit.expectedEnd());
        var current=new java.util.LinkedHashMap<String,String>();
        for(var row:rows) current.put((String)row.get("class_id"),(String)row.get("id"));
        if (!rows.stream().map(row -> (String)row.get("id")).collect(java.util.stream.Collectors.toSet()).equals(edit.examIds())
                || !current.keySet().equals(classIds)) {
            throw new IllegalStateException("Lịch thi ghép đã thay đổi. Hãy tải lại trước khi lưu.");
        }
        return current;
    }

    private void rejectExamOverlap(String query,List<String> excluded,Object... args) {
        if (excluded.isEmpty()) {
            rejectOverlap(query,args);
            return;
        }
        var parameters=new java.util.ArrayList<Object>(java.util.Arrays.asList(args));
        parameters.addAll(excluded);
        rejectOverlap(query+" AND x.id NOT IN ("+String.join(",",java.util.Collections.nCopies(excluded.size(),"?"))+")",
                parameters.toArray());
    }

    private static final class InvalidExamInput extends RuntimeException {
        InvalidExamInput(String message) { super(message); }
    }

    @ExceptionHandler(InvalidExamInput.class)
    public ResponseEntity<ProblemDetail> invalidExamInput(InvalidExamInput failure) {
        return examBadRequest(failure.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> invalidExamFields(MethodArgumentNotValidException failure) {
        var field = failure.getBindingResult().getFieldError();
        String name = field == null ? "" : field.getField();
        return examBadRequest(switch (name.substring(name.lastIndexOf('.') + 1)) {
            case "title" -> "Nhập tên kỳ thi, tối đa 150 ký tự.";
            case "courseId" -> "Hãy chọn khóa học.";
            case "classIds" -> "Hãy chọn ít nhất một lớp.";
            case "roomId" -> "Hãy chọn phòng thi.";
            case "startsAt" -> "Hãy nhập ngày giờ bắt đầu hợp lệ.";
            case "endsAt" -> "Hãy nhập ngày giờ kết thúc hợp lệ.";
            case "invigilatorId" -> "Hãy chọn một giám thị cho kỳ thi.";
            default -> "Dữ liệu lịch thi chưa hợp lệ. Hãy kiểm tra các mục đã chọn.";
        });
    }

    private ResponseEntity<ProblemDetail> examBadRequest(String detail) {
        return ResponseEntity.badRequest().body(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,detail));
    }

    public record JointUpdate(@NotNull @Valid JointExam exam,@NotNull @Size(min=1) Set<String> examIds,
            @NotBlank @Size(max=150) String expectedTitle,@NotBlank @Size(max=100) String expectedRoom,
            @NotNull java.time.LocalDateTime expectedStart,@NotNull java.time.LocalDateTime expectedEnd) {}

    private void rejectOverlap(String query,Object... args) {
        if (sql.queryForObject(query,Long.class,args)>0) {
            throw new IllegalStateException("Lịch thi trùng lịch của lớp, phòng hoặc giám thị.");
        }
    }

    public record JointExam(@NotBlank @Size(max=150) String title,@NotBlank @Size(max=36) String courseId,
            @NotNull @Size(min=1) Set<@NotBlank @Size(max=36) String> classIds,
            @NotBlank @Size(max=36) String roomId,@NotNull java.time.LocalDateTime startsAt,
            @NotNull java.time.LocalDateTime endsAt,@NotBlank @Size(max=36) String invigilatorId) {}

    public enum Format { ONSITE, ONLINE }

    public record ExamDetails(@NotBlank @Size(max = 100) String room, @NotNull Format format,
            @NotBlank @Size(max = 36) String invigilatorId,
            java.time.LocalDateTime startsAt, java.time.LocalDateTime endsAt) {}
}

