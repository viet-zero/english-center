package vn.edu.center.service;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Only explicitly seeded demo classes have a virtual clock. Security/payment expiry keeps real time. */
@Service
public class BusinessTimeService {
    private final JdbcTemplate sql;
    private final CompletionTestModeService mode;
    public BusinessTimeService(JdbcTemplate sql,CompletionTestModeService mode){this.sql=sql;this.mode=mode;}
    public LocalDateTime now(String classId){
        return sql.queryForObject("SELECT business_now FROM class_business_time WHERE class_id=?",LocalDateTime.class,classId);
    }
    public Map<String,Object> info(String classId){return sql.queryForMap("SELECT * FROM class_business_time WHERE class_id=?",classId);}
    public List<Map<String,Object>> demoClasses(){
        if(!mode.available())return List.of();
        return sql.queryForList("""
            SELECT d.class_id AS id,c.class_code AS classCode,k.name AS courseName,c.grading_model AS gradingModel,
             d.business_now AS businessNow,d.stage,d.revision,d.dataset_id AS datasetId,c.finalized_at AS finalizedAt
            FROM demo_class_clock d JOIN lop_hoc c ON c.id=d.class_id JOIN hoc_phan m ON m.id=c.module_id
            JOIN khoa_hoc k ON k.id=m.course_id ORDER BY d.dataset_id,c.class_code
            """);
    }
    public static LocalDateTime milestone(String stage,List<LocalDateTime[]> lessons,List<LocalDateTime[]> exams){
        if(lessons.isEmpty())throw new IllegalStateException("Lớp chưa có lịch học.");
        var first=lessons.getFirst()[0];var last=lessons.getLast()[1];
        return switch(stage){
            case "BEFORE" -> first.minusDays(1).withHour(12).withMinute(0);
            case "START" -> first.plusMinutes(1);
            case "LEARNING" -> lessons.get(Math.min(lessons.size()-1,Math.max(0,lessons.size()/3)))[0].plusMinutes(1);
            case "MIDPOINT" -> lessons.get(lessons.size()/2)[0].plusMinutes(1);
            case "SCHEDULE_END" -> last.plusMinutes(1);
            case "EXAMS_END" -> {
                if(exams.isEmpty())throw new IllegalStateException("Chưa có kỳ thi cuối khóa. Hãy tạo kỳ thi bằng tài khoản Giảng viên trước.");
                var end=exams.stream().map(e->e[1]).max(Comparator.naturalOrder()).orElseThrow();
                yield (end.isAfter(last)?end:last).plusMinutes(1);
            }
            default -> throw new IllegalArgumentException("Mốc thời gian không hợp lệ.");
        };
    }
    @Transactional
    public Map<String,Object> move(String classId,String stage,long expectedRevision,String employee){
        if(!mode.available() || !mode.enabled())throw new ResponseStatusException(HttpStatus.CONFLICT,"Quản trị viên cần bật chế độ Test trước.");
        var clocks=sql.queryForList("SELECT * FROM demo_class_clock WHERE class_id=? FOR UPDATE",classId);
        if(clocks.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Chỉ chuyển giai đoạn cho lớp demo được tạo riêng.");
        var row=clocks.getFirst();String dataset=(String)row.get("dataset_id");
        if(((Number)row.get("revision")).longValue()!=expectedRevision)throw new IllegalStateException("Giai đoạn đã thay đổi. Hãy tải lại.");
        var c=sql.queryForMap("SELECT finalized_at,status FROM lop_hoc WHERE id=? FOR UPDATE",classId);
        if(c.get("finalized_at")!=null || "CANCELLED".equals(c.get("status")))throw new IllegalStateException("Lớp đã hoàn thành hoặc bị hủy, không chuyển thời gian.");
        if(sql.queryForObject("""
            SELECT COUNT(*) FROM dang_ky_hoc_phan e WHERE e.class_id=? AND NOT EXISTS
            (SELECT 1 FROM demo_member m WHERE m.entity_type='STUDENT' AND m.entity_id=e.student_id AND m.dataset_id=?)
            """,Long.class,classId,dataset)>0)throw new IllegalStateException("Lớp chứa dữ liệu ngoài bộ demo. Đã chặn thay đổi.");
        var lessons=sql.query("SELECT TIMESTAMP(lesson_date,start_time),TIMESTAMP(lesson_date,end_time) FROM lich_hoc WHERE class_id=? AND status<>'CANCELLED' ORDER BY lesson_date,start_time,id",
            (r,n)->new LocalDateTime[]{r.getObject(1,LocalDateTime.class),r.getObject(2,LocalDateTime.class)},classId);
        var exams=sql.query("SELECT starts_at,ends_at FROM lich_thi WHERE class_id=? AND exam_kind='FINAL' ORDER BY starts_at,id",
            (r,n)->new LocalDateTime[]{r.getObject(1,LocalDateTime.class),r.getObject(2,LocalDateTime.class)},classId);
        var next=milestone(stage,lessons,exams);var old=row.get("business_now") instanceof LocalDateTime value?value:((java.sql.Timestamp)row.get("business_now")).toLocalDateTime();
        if(next.isBefore(old))throw new IllegalStateException("Không quay lùi thời gian của lớp đã trình diễn. Hãy tạo bộ demo mới để bắt đầu lại.");
        sql.update("UPDATE demo_class_clock SET business_now=?,stage=?,revision=revision+1,updated_by=?,updated_at=CURRENT_TIMESTAMP(6) WHERE class_id=?",next,stage,employee,classId);
        sql.update("INSERT INTO demo_stage_audit(class_id,dataset_id,previous_now,business_now,stage,performed_by) VALUES(?,?,?,?,?,?)",classId,dataset,old,next,stage,employee);
        return info(classId);
    }
}
