package vn.edu.center.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import vn.edu.center.config.RoomUpdates.BookingSaved;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RoomSchedulingService {
    private static final String OVERLAP = """
            FROM lich_hoc l JOIN lop_hoc c ON c.id = l.class_id LEFT JOIN nhan_vien staff ON staff.id = l.booked_by
            WHERE l.lesson_date = ? AND l.start_time < ? AND l.end_time > ?
              AND l.status <> 'CANCELLED' AND c.status <> 'CANCELLED'
            """;

    private final JdbcTemplate sql;

    private final ApplicationEventPublisher events;

    public RoomSchedulingService(JdbcTemplate sql, ApplicationEventPublisher events) {
        this.sql = sql;
        this.events = events;
    }

    private static final String ROOM_USAGE = """
            EXISTS(SELECT 1 FROM lich_hoc l WHERE l.room_id=p.id)
            OR EXISTS(SELECT 1 FROM lich_thi x WHERE x.exam_format='ONSITE' AND TRIM(x.room)=p.name)
            """;

    void releaseCancelledClass(String classId) {
        if (sql.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM dang_ky_hoc WHERE class_id=?
                    AND status IN ('PENDING_PAYMENT','PAID_PENDING_ASSIGNMENT','CONFIRMED','ON_HOLD'))
                    OR EXISTS(SELECT 1 FROM don_thanh_toan WHERE class_id=? AND status IN ('PENDING','REVIEW'))
                """,Boolean.class,classId,classId)) {
            throw new IllegalStateException("Lớp còn đăng ký hoặc giao dịch cần xử lý. Hãy chuyển lớp hoặc xử lý các đơn trước khi hủy.");
        }
        var dates = sql.queryForList("""
                SELECT lesson_date FROM lich_hoc WHERE class_id=? AND status='SCHEDULED'
                    AND TIMESTAMP(lesson_date,start_time)>CURRENT_TIMESTAMP
                UNION SELECT DATE(starts_at) FROM lich_thi WHERE class_id=? AND starts_at>CURRENT_TIMESTAMP
                """, LocalDate.class,classId,classId);
        sql.update("""
                UPDATE lich_hoc SET status='CANCELLED' WHERE class_id=? AND status='SCHEDULED'
                    AND TIMESTAMP(lesson_date,start_time)>CURRENT_TIMESTAMP
                """,classId);
        dates.forEach(day -> events.publishEvent(new BookingSaved(day)));
    }

    public List<Map<String,Object>> roomCatalog() {
        return sql.queryForList("SELECT p.id,p.name,p.capacity,p.status,(" + ROOM_USAGE
                + ") AS assigned FROM phong_hoc p ORDER BY p.name,p.id");
    }

    public String createRoom(String name, int capacity) {
        String id = UUID.randomUUID().toString();
        try {
            sql.update("INSERT INTO phong_hoc(id,name,capacity) VALUES (?,?,?)",
                    id,name.strip(),capacity);
            return id;
        } catch (org.springframework.dao.DuplicateKeyException conflict) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Tên phòng đã tồn tại.");
        }
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void deleteRoom(String id) {
        if (sql.queryForList("SELECT id FROM phong_hoc WHERE id=? FOR UPDATE",id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy phòng.");
        }
        if (sql.update("DELETE p FROM phong_hoc p WHERE p.id=? AND NOT (" + ROOM_USAGE + ")",id)==0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Phòng đã có lịch học hoặc lịch thi.");
        }
    }

    public List<Map<String, Object>> classes() {
        return sql.queryForList("""
                SELECT id, class_code, max_students,
                       CAST(start_date AS CHAR) AS start_date, CAST(end_date AS CHAR) AS end_date
                FROM lop_hoc c
                WHERE c.status IN ('OPEN','IN_PROGRESS') AND c.finalized_at IS NULL
                  AND EXISTS (SELECT 1 FROM khoa_hoc k WHERE k.id=c.course_id AND k.status='ACTIVE')
                ORDER BY class_code
                """);
    }

    public List<Map<String, Object>> rooms(LocalDate day, Shift shift) {
        return sql.queryForList("""
                SELECT p.id, p.name, p.capacity, p.status,
                       (SELECT GROUP_CONCAT(DISTINCT c.class_code ORDER BY c.class_code SEPARATOR ', ')
                """ + OVERLAP + " AND l.room_id = p.id) AS booked_classes, (SELECT GROUP_CONCAT(DISTINCT staff.employee_code ORDER BY staff.employee_code SEPARATOR ', ') "
                + OVERLAP + " AND l.room_id = p.id AND l.booked_by IS NOT NULL) AS booked_by_codes FROM phong_hoc p ORDER BY p.name, p.id",
                day, shift.end, shift.start, day, shift.end, shift.start);
    }

    public boolean hasLessons(String classId) {
        return sql.queryForObject("SELECT COUNT(*) FROM lich_hoc WHERE class_id=? AND status<>'CANCELLED'",
                Long.class,classId)>0;
    }

    public static List<LocalDate> lessonDates(LocalDate start, LocalDate end, java.util.Set<java.time.DayOfWeek> days) {
        long span = java.time.temporal.ChronoUnit.DAYS.between(start,end);
        if (span<0 || span>366) throw new IllegalArgumentException("Chọn khoảng ngày hợp lệ, tối đa 366 ngày.");
        var dates = start.datesUntil(end.plusDays(1)).filter(date -> days.contains(date.getDayOfWeek())).toList();
        if (dates.isEmpty()) throw new IllegalArgumentException("Khoảng ngày đã chọn không có buổi học.");
        return dates;
    }

    public List<Map<String,Object>> vacantRooms(LocalDate first, LocalDate last, LocalTime start, LocalTime end,
            java.util.Set<java.time.DayOfWeek> days, int capacity) {
        if (!end.isAfter(start) || capacity<1) throw new IllegalArgumentException("Khung giờ hoặc sĩ số không hợp lệ.");
        return vacantRooms(lessonDates(first,last,days),start,end,capacity,null);
    }

    public record TeacherAvailability(boolean available, List<Map<String,Object>> conflicts) {}

    public record RoomAvailability(String id, String name, int capacity, boolean available,
            List<Map<String,Object>> conflicts) {}

    public List<RoomAvailability> roomAvailability(LocalDate first, LocalDate last, LocalTime start, LocalTime end,
            java.util.Set<java.time.DayOfWeek> days, int capacity) {
        if (!end.isAfter(start) || capacity<1) throw new IllegalArgumentException("Khung giờ hoặc sĩ số không hợp lệ.");
        String calendar = lessonDates(first,last,days).stream().map(date -> "\"" + date + "\"")
                .collect(java.util.stream.Collectors.joining(",","[","]"));
        var rows = sql.queryForList("""
                WITH meeting AS (SELECT d.day FROM JSON_TABLE(?, '$[*]' COLUMNS(day DATE PATH '$')) d),
                conflicts AS (
                    SELECT DISTINCT l.room_id AS roomId,'LESSON' AS kind,c.class_code AS classCode,
                        CAST(l.lesson_date AS CHAR) AS lessonDate,
                        TIME_FORMAT(l.start_time,'%H:%i') AS startTime,TIME_FORMAT(l.end_time,'%H:%i') AS endTime
                    FROM meeting d JOIN lich_hoc l ON l.lesson_date=d.day JOIN lop_hoc c ON c.id=l.class_id
                    WHERE l.start_time<? AND l.end_time>? AND l.status<>'CANCELLED' AND c.status<>'CANCELLED'
                    UNION ALL
                    SELECT DISTINCT p.id AS roomId,'EXAM' AS kind,c.class_code AS classCode,
                        CAST(DATE(x.starts_at) AS CHAR) AS lessonDate,
                        TIME_FORMAT(x.starts_at,'%H:%i') AS startTime,TIME_FORMAT(x.ends_at,'%H:%i') AS endTime
                    FROM meeting d JOIN lich_thi x ON x.starts_at<TIMESTAMP(d.day,?) AND x.ends_at>TIMESTAMP(d.day,?)
                        JOIN lop_hoc c ON c.id=x.class_id JOIN phong_hoc p ON TRIM(x.room)=p.name
                    WHERE x.exam_format='ONSITE' AND c.status<>'CANCELLED'
                ), ranked AS (
                    SELECT conflicts.*,ROW_NUMBER() OVER(PARTITION BY roomId ORDER BY lessonDate,startTime,kind,classCode) AS rn
                    FROM conflicts
                )
                SELECT p.id,p.name,p.capacity,r.kind,r.classCode,r.lessonDate,r.startTime,r.endTime
                FROM phong_hoc p LEFT JOIN ranked r ON r.roomId=p.id AND r.rn<=3
                WHERE p.status='AVAILABLE' AND p.capacity>=?
                ORDER BY p.name,p.id,r.lessonDate,r.startTime,r.kind,r.classCode
                """,calendar,end,start,end,start,capacity);
        return rows.stream().collect(java.util.stream.Collectors.groupingBy(row -> (String)row.get("id"),
                java.util.LinkedHashMap::new,java.util.stream.Collectors.toList())).values().stream().map(items -> {
            var room=items.getFirst();
            var conflicts=items.stream().filter(row -> row.get("kind")!=null).map(row -> Map.<String,Object>of(
                    "kind",row.get("kind"),"classCode",row.get("classCode"),"lessonDate",row.get("lessonDate"),
                    "startTime",row.get("startTime"),"endTime",row.get("endTime"))).toList();
            return new RoomAvailability((String)room.get("id"),(String)room.get("name"),
                    ((Number)room.get("capacity")).intValue(),conflicts.isEmpty(),conflicts);
        }).toList();
    }

    public TeacherAvailability teacherAvailability(String teacherId, List<LocalDate> dates, LocalTime start, LocalTime end) {
        if (!end.isAfter(start)) throw new IllegalArgumentException("Giờ kết thúc phải sau giờ bắt đầu.");
        String calendar = dates.stream().map(date -> "\"" + date + "\"")
                .collect(java.util.stream.Collectors.joining(",","[","]"));
        var conflicts = sql.queryForList("""
                WITH meeting AS (SELECT d.day FROM JSON_TABLE(?, '$[*]' COLUMNS(day DATE PATH '$')) d)
                SELECT DISTINCT 'LESSON' AS kind,c.class_code AS classCode,
                    CAST(l.lesson_date AS CHAR) AS lessonDate,
                    TIME_FORMAT(l.start_time,'%H:%i') AS startTime,TIME_FORMAT(l.end_time,'%H:%i') AS endTime
                FROM meeting d JOIN lich_hoc l ON l.lesson_date=d.day JOIN lop_hoc c ON c.id=l.class_id
                WHERE c.teacher_id=? AND l.start_time<? AND l.end_time>?
                    AND l.status<>'CANCELLED' AND c.status<>'CANCELLED'
                UNION ALL
                SELECT DISTINCT 'EXAM' AS kind,c.class_code AS classCode,
                    CAST(DATE(x.starts_at) AS CHAR) AS lessonDate,
                    TIME_FORMAT(x.starts_at,'%H:%i') AS startTime,TIME_FORMAT(x.ends_at,'%H:%i') AS endTime
                FROM meeting d JOIN lich_thi x ON x.starts_at<TIMESTAMP(d.day,?) AND x.ends_at>TIMESTAMP(d.day,?)
                    JOIN lop_hoc c ON c.id=x.class_id
                WHERE (x.invigilator_id=? OR c.teacher_id=?) AND c.status<>'CANCELLED'
                ORDER BY lessonDate,startTime,kind,classCode LIMIT 10
                """,calendar,teacherId,end,start,end,start,teacherId,teacherId);
        return new TeacherAvailability(conflicts.isEmpty(),conflicts);
    }

    private List<Map<String,Object>> vacantRooms(List<LocalDate> dates, LocalTime start, LocalTime end,
            int capacity, String classId) {
        // Convert the validated ISO dates to a single parameter used by both conflict checks.
        String calendar = dates.stream().map(date -> "\"" + date + "\"")
                .collect(java.util.stream.Collectors.joining(",","[","]"));
        return sql.queryForList("""
                WITH meeting AS (SELECT d.day FROM JSON_TABLE(?, '$[*]' COLUMNS(day DATE PATH '$')) d)
                SELECT p.id,p.name,p.capacity FROM phong_hoc p
                WHERE p.status='AVAILABLE' AND p.capacity>=?
                  AND NOT EXISTS(SELECT 1 FROM meeting d JOIN lich_hoc l ON l.lesson_date=d.day
                    JOIN lop_hoc c ON c.id=l.class_id
                    WHERE l.room_id=p.id AND l.start_time<? AND l.end_time>? AND l.status<>'CANCELLED' AND c.status<>'CANCELLED'
                      AND NOT (l.class_id <=> ? AND l.start_time=? AND l.end_time=?))
                  AND NOT EXISTS(SELECT 1 FROM meeting d JOIN lich_hoc l ON l.lesson_date=d.day
                    WHERE l.class_id=? AND l.status<>'CANCELLED' AND l.start_time=? AND l.end_time=?
                      AND (d.day<CURRENT_DATE OR l.status<>'SCHEDULED') AND l.room_id<>p.id)
                  AND NOT EXISTS(SELECT 1 FROM meeting d JOIN lich_thi x
                    ON x.starts_at<TIMESTAMP(d.day,?) AND x.ends_at>TIMESTAMP(d.day,?)
                    JOIN lop_hoc exam_class ON exam_class.id=x.class_id
                    WHERE x.exam_format='ONSITE' AND TRIM(x.room)=p.name AND exam_class.status<>'CANCELLED')
                ORDER BY p.name,p.id
                """,calendar,capacity,end,start,classId,start,end,classId,start,end,end,start);
    }

    public Map<String,Object> sessionOptions(String classId, int total, java.util.Set<java.time.DayOfWeek> days, Shift shift) {
        var classroom = sessionClass(classId, false);
        var dates = sessionDates(classroom.get("start_date").toString(), total, days);
        return Map.of("dates", dates, "rooms", vacantRooms(dates,shift.start,shift.end,
                ((Number)classroom.get("max_students")).intValue(),classId));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, timeout=30)
    public List<LocalDate> scheduleSessions(String classId, String roomId, int total,
            java.util.Set<java.time.DayOfWeek> days, Shift shift, String employee) {
        var classroom = sessionClass(classId,true);
        String teacher = (String)classroom.get("teacher_id");
        sql.queryForList("SELECT id FROM nhan_vien WHERE id=? FOR UPDATE",String.class,teacher);
        var room = sql.queryForList("SELECT name,capacity,status FROM phong_hoc WHERE id=? FOR UPDATE",roomId)
                .stream().findFirst().orElseThrow(() -> missing("Room"));
        var dates = sessionDates(classroom.get("start_date").toString(), total, days);
        if (vacantRooms(dates,shift.start,shift.end,((Number)classroom.get("max_students")).intValue(),classId)
                .stream().noneMatch(item -> roomId.equals(item.get("id")))) {
            throw new IllegalStateException("Phòng không còn trống trong toàn bộ lịch đã chọn.");
        }
        LocalDate last = dates.getLast();
        sql.update("""
                UPDATE lop_hoc SET end_date=GREATEST(?,COALESCE(
                    (SELECT MAX(lesson_date) FROM lich_hoc WHERE class_id=? AND status<>'CANCELLED'),?))
                WHERE id=?
                """,last,classId,last,classId);
        var today = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        for (LocalDate date : dates) {
            var matches = sql.queryForList("""
                    SELECT id,room_id,status FROM lich_hoc WHERE class_id=? AND lesson_date=?
                      AND start_time=? AND end_time=? AND status<>'CANCELLED'
                    """,classId,date,shift.start,shift.end);
            if (matches.isEmpty()) {
                if (date.isBefore(today)) throw new IllegalStateException("Lịch có buổi quá khứ chưa từng được xếp.");
                schedule(classId,roomId,date,shift.start,shift.end,employee);
                continue;
            }
            var lesson = matches.getFirst();
            if (!roomId.equals(lesson.get("room_id"))) {
                if (date.isBefore(today) || !"SCHEDULED".equals(lesson.get("status"))) {
                    throw new IllegalStateException("Không thể đổi phòng cho buổi học đã diễn ra.");
                }
                sql.update("UPDATE lich_hoc SET room_id=?,booked_by=? WHERE id=?",roomId,employee,lesson.get("id"));
                events.publishEvent(new BookingSaved(date));
            }
        }
        return dates;
    }

    private Map<String,Object> sessionClass(String classId, boolean lock) {
        if (lock) sql.queryForList("""
                SELECT k.id FROM khoa_hoc k WHERE k.id=(
                    SELECT c.course_id FROM lop_hoc c WHERE c.id=?)
                FOR UPDATE
                """,String.class,classId);
        return sql.queryForList("""
                SELECT c.start_date,c.max_students,c.teacher_id FROM lop_hoc c JOIN khoa_hoc k ON k.id=c.course_id
                WHERE c.id=? AND c.status IN ('OPEN','IN_PROGRESS') AND c.finalized_at IS NULL AND k.status='ACTIVE'
                """+(lock ? " FOR UPDATE" : ""),classId).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Lớp hoặc khóa học không còn mở để xếp phòng."));
    }

    private static List<LocalDate> sessionDates(String first, int total, java.util.Set<java.time.DayOfWeek> days) {
        if (total<1 || total>365 || days.isEmpty()) throw new IllegalStateException("Chọn từ 1 đến 365 buổi và ít nhất một thứ.");
        return java.util.stream.Stream.iterate(LocalDate.parse(first), day -> day.plusDays(1))
                .filter(day -> days.contains(day.getDayOfWeek())).limit(total).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String schedule(String classId, String roomId, LocalDate day, Shift shift, String employeeId) {
        return schedule(classId, roomId, day, shift.start, shift.end, employeeId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String schedule(String classId, String roomId, LocalDate day, LocalTime start, LocalTime end, String employeeId) {
        if (!end.isAfter(start)) throw new IllegalArgumentException("Giờ kết thúc phải sau giờ bắt đầu.");
        var courseStatus = sql.queryForList("""
                SELECT k.status FROM khoa_hoc k WHERE k.id=(
                    SELECT c.course_id FROM lop_hoc c WHERE c.id=?)
                FOR UPDATE
                """, String.class, classId).stream().findFirst().orElseThrow(() -> missing("Class"));
        if (!"ACTIVE".equals(courseStatus)) throw new IllegalStateException("Khóa học đã ngừng đăng ký.");
        // Serialize writes that share a class, teacher or room. Check conflicts after locking.
        Map<String, Object> classroom = sql.queryForList("""
                SELECT teacher_id, max_students, start_date, end_date, status, finalized_at
                FROM lop_hoc WHERE id = ? FOR UPDATE
                """, classId).stream().findFirst().orElseThrow(() -> missing("Class"));
        if (classroom.get("finalized_at")!=null) throw new IllegalStateException("Lớp đã chốt kết quả.");
        String teacherId = (String) classroom.get("teacher_id");
        sql.queryForList("SELECT id FROM nhan_vien WHERE id = ? FOR UPDATE", String.class, teacherId);
        Map<String, Object> room = sql.queryForList(
                "SELECT name, capacity, status FROM phong_hoc WHERE id = ? FOR UPDATE", roomId)
                .stream().findFirst().orElseThrow(() -> missing("Room"));

        if (!List.of("OPEN", "IN_PROGRESS").contains(classroom.get("status"))
                || day.isBefore(LocalDate.parse(classroom.get("start_date").toString()))
                || day.isAfter(LocalDate.parse(classroom.get("end_date").toString()))) {
            throw new IllegalStateException("Lớp không hoạt động trong ngày đã chọn.");
        }
        if (!"AVAILABLE".equals(room.get("status"))) {
            throw new IllegalStateException("Phòng đang bảo trì.");
        }
        if (((Number) room.get("capacity")).intValue() < ((Number) classroom.get("max_students")).intValue()) {
            throw new IllegalStateException("Phòng không đủ sức chứa.");
        }
        int conflicts = sql.queryForObject("SELECT COUNT(*) " + OVERLAP
                + " AND (l.room_id = ? OR l.class_id = ? OR c.teacher_id = ?)", Integer.class,
                day, end, start, roomId, classId, teacherId);
        int roomExamConflicts = sql.queryForObject("""
                SELECT COUNT(*) FROM lich_thi x JOIN lop_hoc c ON c.id=x.class_id
                WHERE c.status<>'CANCELLED' AND x.exam_format='ONSITE' AND TRIM(x.room)=? AND x.starts_at<? AND x.ends_at>?
                """,Integer.class,room.get("name"),day.atTime(end),day.atTime(start));
        if (conflicts > 0 || roomExamConflicts>0) {
            if (roomExamConflicts>0 || sql.queryForObject("SELECT COUNT(*) " + OVERLAP + " AND l.room_id=?",
                    Integer.class,day,end,start,roomId)>0)
                throw new IllegalStateException("Phòng học bị trùng lịch học hoặc lịch thi. Vui lòng chọn phòng hoặc thời gian khác.");
            throw new IllegalStateException("Phòng, lớp hoặc giảng viên đã có lịch trong ca này.");
        }
        String id = UUID.randomUUID().toString();
        sql.update("""
                INSERT INTO lich_hoc (id, class_id, room_id, lesson_date, start_time, end_time, booked_by)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, id, classId, roomId, day, start, end, employeeId);
        events.publishEvent(new BookingSaved(day));
        return id;
    }

    private static ResponseStatusException missing(String name) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, name + " not found");
    }

    private static class ShiftConfig {
        static final com.fasterxml.jackson.databind.JsonNode DATA;
        static {
            try (var input = RoomSchedulingService.class.getResourceAsStream("/study-shifts.json")) {
                DATA = new com.fasterxml.jackson.databind.ObjectMapper().readTree(input);
            } catch (java.io.IOException ex) {
                throw new ExceptionInInitializerError(ex);
            }
        }
    }

    public enum Shift {
        MORNING, AFTERNOON, EVENING;

        private final LocalTime start;
        private final LocalTime end;

        final LocalTime from;

        public LocalTime start() { return start; }
        public LocalTime end() { return end; }

        Shift() {
            var hours = ShiftConfig.DATA.required(name());
            start = LocalTime.parse(hours.required("start").asText());
            end = LocalTime.parse(hours.required("end").asText());
            from = LocalTime.parse(hours.required("from").asText());
        }
    }
}
