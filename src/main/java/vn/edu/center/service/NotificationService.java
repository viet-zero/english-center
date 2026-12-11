package vn.edu.center.service;

import java.util.List;
import java.util.Map;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {
    private final JdbcTemplate sql;

    public NotificationService(JdbcTemplate sql) {
        this.sql = sql;
    }

    public void notifyClass(String classId, String message) {
        sql.update("""
                INSERT IGNORE INTO app_notification(recipient_user_id,event_key,type,message,href)
                SELECT DISTINCT s.user_id,?, 'CLASS', ?, 'week'
                FROM dang_ky_hoc_phan e JOIN hoc_vien s ON s.id=e.student_id
                WHERE e.class_id = ? AND e.status IN ('CONFIRMED', 'COMPLETED')
                """, stableKey("class:"+classId+":"+message), message, classId);
    }

    public void notifyStudent(String studentId, String message) {
        notifyStudent(studentId, "message:"+message, "ACTIVITY", message, null);
    }

    public void notifyStudent(String studentId, String eventKey, String type, String message, String href) {
        sql.update("""
                INSERT IGNORE INTO app_notification(recipient_user_id,event_key,type,message,href)
                SELECT user_id,?,?,?,? FROM hoc_vien WHERE id=? AND status='ACTIVE'
                """, stableKey(eventKey), type, message, href, studentId);
    }

    public void notifyRole(String roleId, String eventKey, String type, String message, String href) {
        String dataset=new DemoScopeService(sql).actorDataset();
        var scopes=sql.queryForList("""
                SELECT m.dataset_id FROM don_thanh_toan o JOIN demo_member m ON m.entity_type='STUDENT' AND m.entity_id=o.student_id
                WHERE ? IN (CONCAT('course-order-created:',o.order_code),CONCAT('course-order-paid:',o.order_code))
                UNION SELECT m.dataset_id FROM yeu_cau_hoc_vien r JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id
                JOIN demo_member m ON m.entity_type='STUDENT' AND m.entity_id=e.student_id
                WHERE ? IN (CONCAT('student-request:',r.id),CONCAT('student-resume-request:',r.id),CONCAT('refund-approved:',r.id),CONCAT('retention-receivable:',r.id))
                """,String.class,eventKey,eventKey);
        if(!scopes.isEmpty())dataset=scopes.getFirst();
        sql.update("""
                INSERT IGNORE INTO app_notification(recipient_user_id,event_key,type,message,href)
                SELECT DISTINCT a.user_id,?,?,?,? FROM tai_khoan a
                JOIN tai_khoan_vai_tro r ON r.account_id=a.id
                LEFT JOIN demo_member dm ON dm.entity_type='ACCOUNT' AND dm.entity_id=a.id
                WHERE r.role_id=? AND a.status='ACTIVE' AND dm.dataset_id <=> ?
                """, stableKey(eventKey), type, message, href, roleId,dataset);
    }

    public void notifyTeacherForClass(String classId, String eventKey, String type, String message, String href) {
        sql.update("""
                INSERT IGNORE INTO app_notification(recipient_user_id,event_key,type,message,href)
                SELECT n.user_id,?,?,?,? FROM lop_hoc c JOIN nhan_vien n ON n.id=c.teacher_id
                JOIN tai_khoan a ON a.user_id=n.user_id AND a.status='ACTIVE'
                WHERE c.id=? AND n.status='ACTIVE' AND n.deleted=FALSE
                """, stableKey(eventKey), type, message, href, classId);
    }

    private static String stableKey(String value) {
        try {
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    public PortalInbox portalInbox(String userId, String studentId, int requestedPage, int requestedSize) {
        int page=Math.max(1,requestedPage),size=Math.max(1,Math.min(50,requestedSize));
        long unread=sql.queryForObject("SELECT COUNT(*) FROM app_notification WHERE recipient_user_id=? AND read_at IS NULL",
                Long.class,userId);
        long total=sql.queryForObject("SELECT COUNT(*) FROM app_notification WHERE recipient_user_id=?",Long.class,userId);
        String legacy="";
        if (studentId!=null) {
            unread+=sql.queryForObject("SELECT COUNT(*) FROM thong_bao WHERE student_id=? AND read_at IS NULL",Long.class,studentId);
            total+=sql.queryForObject("SELECT COUNT(*) FROM thong_bao WHERE student_id=?",Long.class,studentId);
            legacy=" UNION ALL SELECT CONCAT('legacy:',id) AS id,'ACTIVITY' AS type,message,CAST(NULL AS CHAR) AS href,"
                    +"DATE_FORMAT(created_at,'%Y-%m-%d %H:%i:%s') AS createdAt,read_at IS NOT NULL AS isRead,read_at AS readAt "
                    +"FROM thong_bao WHERE student_id=?";
        }
        List<Map<String,Object>> items=sql.queryForList("""
                SELECT * FROM (
                  SELECT CONCAT('event:',id) AS id,type,message,href,
                         DATE_FORMAT(created_at,'%Y-%m-%d %H:%i:%s') AS createdAt,
                         read_at IS NOT NULL AS isRead,read_at AS readAt
                  FROM app_notification WHERE recipient_user_id=?
                """+legacy+") all_notifications ORDER BY createdAt DESC,id DESC LIMIT ? OFFSET ?",
                studentId==null ? new Object[]{userId,size,(page-1)*size} : new Object[]{userId,studentId,size,(page-1)*size});
        return new PortalInbox(items,unread,total,page,size);
    }

    public void markPortalRead(String userId, String studentId, String notificationId) {
        if (notificationId==null) return;
        try {
            if (notificationId.startsWith("event:")) {
                long id=Long.parseLong(notificationId.substring(6));
                sql.update("UPDATE app_notification SET read_at=COALESCE(read_at,CURRENT_TIMESTAMP) WHERE id=? AND recipient_user_id=?",id,userId);
            } else if (notificationId.startsWith("legacy:") && studentId!=null) {
                long id=Long.parseLong(notificationId.substring(7));
                sql.update("UPDATE thong_bao SET read_at=COALESCE(read_at,CURRENT_TIMESTAMP) WHERE id=? AND student_id=?",id,studentId);
            }
        } catch (NumberFormatException ignored) { }
    }

    public void markAllPortalRead(String userId, String studentId) {
        sql.update("UPDATE app_notification SET read_at=CURRENT_TIMESTAMP WHERE recipient_user_id=? AND read_at IS NULL",userId);
        if (studentId!=null) sql.update("UPDATE thong_bao SET read_at=CURRENT_TIMESTAMP WHERE student_id=? AND read_at IS NULL",studentId);
    }

    public Inbox inbox(String studentId) {
        var unread = sql.queryForObject(
                "SELECT COUNT(*) FROM thong_bao WHERE student_id = ? AND read_at IS NULL", Long.class, studentId);
        var items = sql.queryForList("""
                SELECT id, message, DATE_FORMAT(created_at, '%Y-%m-%d %H:%i') AS created_at,
                       read_at IS NOT NULL AS is_read
                FROM thong_bao WHERE student_id = ?
                ORDER BY (read_at IS NULL) DESC, id DESC LIMIT 30
                """, studentId);
        return new Inbox(unread, items);
    }

    public void markRead(String studentId, long id) {
        sql.update("""
                UPDATE thong_bao SET read_at = CURRENT_TIMESTAMP
                WHERE id = ? AND student_id = ? AND read_at IS NULL
                """, id, studentId);
    }

    public record Inbox(long unread, List<Map<String, Object>> items) {}
    public record PortalInbox(List<Map<String,Object>> items,long unread,long total,int page,int size) {}
}
