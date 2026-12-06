package vn.edu.center.controller;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/catalog")
public class ManagementCatalogController {
    private final JdbcTemplate sql;

    public ManagementCatalogController(JdbcTemplate sql) { this.sql = sql; }

    @GetMapping("/courses/{courseId}/classes")
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> classes(@PathVariable String courseId) {
        var course = sql.queryForList("SELECT name,course_code AS courseCode FROM khoa_hoc WHERE id=?",courseId)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var rows = sql.queryForList("""
                SELECT c.id,c.class_code AS classCode,c.max_students AS capacity,c.status,c.finalized_at AS finalizedAt,
                       c.start_date AS startDate,c.end_date AS endDate,u.full_name AS teacher,
                       (SELECT COUNT(*) FROM dang_ky_hoc_phan e WHERE e.class_id=c.id
                         AND e.status IN ('CONFIRMED','COMPLETED')) AS enrolled
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id
                JOIN nhan_vien n ON n.id=c.teacher_id JOIN nguoi_dung u ON u.id=n.user_id
                WHERE m.course_id=? ORDER BY c.start_date,c.class_code
                """,courseId);
        var pending = sql.queryForObject("""
                SELECT COUNT(*) FROM dang_ky_hoc_phan e LEFT JOIN lop_hoc c ON c.id=e.class_id
                LEFT JOIN hoc_phan m ON m.id=c.module_id WHERE COALESCE(e.course_id,m.course_id)=? AND e.status='PAID_PENDING_ASSIGNMENT'
                """,Long.class,courseId);
        return Map.of("course",course,"classes",rows,"pending",pending);
    }

    @GetMapping("/classes/{classId}/schedule")
    public List<Map<String,Object>> schedule(@PathVariable String classId) {
        return sql.queryForList("""
                SELECT b.id,b.lesson_date AS day,TIME_FORMAT(b.start_time,'%H:%i') AS starts,
                       TIME_FORMAT(b.end_time,'%H:%i') AS ends,p.name AS room
                FROM lich_hoc b JOIN phong_hoc p ON p.id=b.room_id
                WHERE b.class_id=? AND b.status<>'CANCELLED'
                ORDER BY b.lesson_date,b.start_time,b.id
                """,classId);
    }
}
