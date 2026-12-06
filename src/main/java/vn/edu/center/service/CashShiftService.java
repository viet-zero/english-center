package vn.edu.center.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CashShiftService {
    private final JdbcTemplate sql;
    public CashShiftService(JdbcTemplate sql) { this.sql=sql; }

    // All shift writes lock the employee before the shift. Payment callers hold this until commit.
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.MANDATORY)
    public String openShiftId(String employee) {
        lockEmployee(employee);
        return sql.queryForList("SELECT id FROM ca_thu_tien WHERE employee_id=? AND status='OPEN' FOR UPDATE",
                String.class,employee).stream().findFirst()
                .orElse(null);
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> collections(int year, int page) {
        if (year < 2000 || year > 9998) throw new IllegalArgumentException("Năm không hợp lệ.");
        var from = LocalDate.of(year, 1, 1).atStartOfDay();
        var end = from.plusYears(1);
        var summary = sql.queryForMap("""
                SELECT COUNT(*) AS receiptCount,COALESCE(SUM(g.amount),0) AS total,
                    COALESCE(SUM(CASE WHEN g.method='CASH' THEN g.amount END),0) AS cash,
                    COALESCE(SUM(CASE WHEN g.method<>'CASH' THEN g.amount END),0) AS transfer
                FROM giao_dich g WHERE g.status='SUCCESS' AND g.paid_at>=? AND g.paid_at<?
                """,from,end);
        var pending = pendingCounterOrders();
        var receipts = sql.queryForList("""
                SELECT g.id,g.reference_code AS reference,g.paid_at AS receivedAt,g.amount,g.method,
                    h.invoice_number AS invoiceNumber,u.full_name AS staffName,n.employee_code AS staffCode,a.username
                FROM giao_dich g JOIN hoa_don h ON h.id=g.invoice_id
                LEFT JOIN nhan_vien n ON n.id=g.collected_by LEFT JOIN nguoi_dung u ON u.id=n.user_id
                LEFT JOIN tai_khoan a ON a.user_id=u.id
                WHERE g.status='SUCCESS' AND g.paid_at>=? AND g.paid_at<?
                ORDER BY g.paid_at DESC,g.id DESC LIMIT 20 OFFSET ?
                """,from,end,(Math.max(page,1)-1L)*20);
        return Map.of("year",year,"summary",summary,"pending",pending,"receipts",receipts);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Map<String,Object> open(String employee,String id,BigDecimal openingCash) {
        lockEmployee(employee);
        var previous=sql.queryForList("SELECT * FROM ca_thu_tien WHERE id=? FOR UPDATE",id);
        if (!previous.isEmpty()) {
            var shift=previous.getFirst();
            if (!employee.equals(shift.get("employee_id"))) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            if (openingCash.compareTo((BigDecimal)shift.get("opening_cash"))!=0) {
                throw new IllegalStateException("Mã mở ca đã được dùng với số tiền khác.");
            }
            return shift;
        }
        if (sql.queryForObject("SELECT COUNT(*) FROM ca_thu_tien WHERE employee_id=? AND status='OPEN'",
                Long.class,employee)>0) throw new IllegalStateException("Bạn đã có ca đang mở.");
        sql.update("INSERT INTO ma_ca_thu_tien () VALUES ()");
        Long sequence = sql.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        sql.update("""
                INSERT INTO ca_thu_tien(id,employee_id,opening_cash,shift_code)
                VALUES (?,?,?,CONCAT('CS-',DATE_FORMAT(CURRENT_DATE,'%Y%m%d'),'-',?))
                """,id,employee,openingCash,String.format(java.util.Locale.ROOT,"%03d",sequence));
        return sql.queryForMap("SELECT * FROM ca_thu_tien WHERE id=?",id);
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> reportInvoice(String id) {
        var invoice=sql.queryForList("""
                SELECT CONCAT('HD',invoice_number) AS invoiceCode,total_paid AS totalPaid,
                       total_due-total_paid AS remainingAmount,status
                FROM hoa_don WHERE id=?
                """,id).stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var history=sql.queryForList("""
                SELECT reference_code AS reference,paid_at AS eventAt,method,amount,status
                FROM giao_dich WHERE invoice_id=?
                UNION ALL
                SELECT id,created_at,method,amount,'REFUNDED'
                FROM hoan_tien_demo WHERE invoice_id=?
                UNION ALL
                SELECT COALESCE(adjustment_refund_reference,reference),resolved_at,'BANK_TRANSFER',adjustment_refund,'REFUNDED'
                FROM bien_nhan_thanh_toan WHERE resolved_invoice_id=? AND adjustment_refund>0
                ORDER BY eventAt DESC,reference DESC LIMIT 20
                """,id,id,id);
        return Map.of("invoice",invoice,"history",history);
    }

    public boolean hasActiveShift(String employee) {
        return Boolean.TRUE.equals(sql.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM ca_thu_tien WHERE employee_id=? AND status='OPEN')
                """,Boolean.class,employee));
    }

    @Transactional(readOnly=true)
    public Map<String,Object> searchInvoices(String query, int page) {
        String term = query.strip();
        if (term.isEmpty()) return Map.of("items", List.of(), "total", 0, "page", 1);
        if (term.length()>100) throw new IllegalArgumentException("Từ khóa quá dài.");
        String number = term.replaceFirst("(?i)^(?:#|HD)[ -]*(?=[0-9])", "");
        String from = """
                FROM hoa_don h JOIN hoc_vien v ON v.id=h.student_id JOIN nguoi_dung u ON u.id=v.user_id
                WHERE h.id=? OR LOCATE(UPPER(?),CONCAT('HD',h.invoice_number))>0
                  OR REPLACE(LOWER(CONVERT(u.full_name USING utf8mb4)),'đ','d') COLLATE utf8mb4_0900_ai_ci
                       LIKE CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci ESCAPE '!'
                  OR LOCATE(?,u.phone)>0
                  OR EXISTS(SELECT 1 FROM don_thanh_toan o WHERE o.invoice_id=h.id
                            AND LOCATE(?,CAST(o.order_code AS CHAR))>0)
                """;
        String namePattern = containsName(term);
        long total = sql.queryForObject("SELECT COUNT(*) " + from, Long.class, term,number,namePattern,term,number);
        int current = (int)Math.max(1,Math.min(page,(total+19)/20));
        var rows = sql.queryForList("""
                SELECT h.id,h.invoice_number AS invoiceNumber,v.id AS studentId,u.full_name AS studentName,v.student_code AS studentCode,
                    u.phone,h.status,h.total_due AS totalDue,h.total_paid AS totalPaid
                """ + from + """
                ORDER BY (h.id=? OR CONCAT('HD',h.invoice_number)=UPPER(?) OR CAST(h.invoice_number AS CHAR)=?) DESC,
                         h.invoice_number DESC
                LIMIT 20 OFFSET ?
                """,term,number,namePattern,term,number,term,term,number,(current-1L)*20);
        return Map.of("items",rows,"total",total,"page",current);
    }

    @Transactional(readOnly=true)
    public List<Map<String,Object>> searchInvoiceClasses(String query) {
        String term = query.strip();
        if (term.isEmpty()) return List.of();
        if (term.length()>100) throw new IllegalArgumentException("Từ khóa quá dài.");
        return sql.queryForList("""
                SELECT c.id,c.class_code AS classCode,m.name AS moduleName,k.name AS courseName,c.status
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
                WHERE REPLACE(LOWER(CONVERT(CONCAT_WS(' ',c.class_code,m.name,k.name) USING utf8mb4)),
                              'đ','d') COLLATE utf8mb4_0900_ai_ci
                       LIKE CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci ESCAPE '!'
                ORDER BY (c.class_code=?) DESC,c.class_code,c.id
                LIMIT 25
                """,containsName(term),term);
    }

    private static String containsName(String term) {
        return "%" + term.toLowerCase(java.util.Locale.ROOT).replace('đ','d')
                .replace("!","!!").replace("%","!%").replace("_","!_") + "%";
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> classInvoices(String classId) {
        var classroom = sql.queryForList("""
                SELECT c.class_code AS classCode,m.name AS moduleName,k.name AS courseName
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
                WHERE c.id=?
                """,classId).stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var rows = sql.queryForList("""
                SELECT v.id AS studentId,v.student_code AS studentCode,u.full_name AS studentName,
                       h.id AS invoiceId,h.invoice_number AS invoiceNumber,h.total_paid AS totalPaid,h.status,
                       payment.method,payment.paid_at AS paidAt
                FROM dang_ky_hoc_phan e JOIN hoc_vien v ON v.id=e.student_id JOIN nguoi_dung u ON u.id=v.user_id
                LEFT JOIN hoa_don h ON h.student_id=v.id AND EXISTS(
                    SELECT 1 FROM chi_tiet_hoa_don d WHERE d.invoice_id=h.id AND d.enrollment_id=e.id)
                LEFT JOIN giao_dich payment ON payment.id=(
                    SELECT g.id FROM giao_dich g WHERE g.invoice_id=h.id AND g.status='SUCCESS'
                    ORDER BY g.paid_at DESC,g.id DESC LIMIT 1
                )
                WHERE e.class_id=? AND e.status IN ('CONFIRMED','COMPLETED')
                ORDER BY u.full_name,v.student_code,h.invoice_number DESC
                """,classId);
        return Map.of("classroom",classroom,"items",rows);
    }

    @Transactional(readOnly=true)
    public Map<String,Object> receiptDetails(String input) {
        return sql.queryForList("""
                SELECT h.id,h.invoice_number AS invoiceNumber,v.student_code AS studentCode,
                    u.full_name AS studentName,k.name AS courseName,
                    h.total_due+h.discount AS tuition,h.discount,h.total_paid AS totalPaid,h.status,
                    p.paid_at AS paidAt,COALESCE(nu.full_name,IF(p.id IS NULL,NULL,'Hệ thống thanh toán')) AS collectorName
                FROM hoa_don h
                JOIN hoc_vien v ON v.id=h.student_id JOIN nguoi_dung u ON u.id=v.user_id
                LEFT JOIN chi_tiet_hoa_don i ON i.id=(SELECT MIN(i2.id) FROM chi_tiet_hoa_don i2 WHERE i2.invoice_id=h.id)
                LEFT JOIN dang_ky_hoc_phan e ON e.id=i.enrollment_id
                LEFT JOIN lop_hoc c ON c.id=COALESCE(e.class_id,(SELECT o.class_id FROM don_thanh_toan o WHERE o.invoice_id=h.id ORDER BY o.order_code DESC LIMIT 1)) LEFT JOIN hoc_phan m ON m.id=c.module_id
                LEFT JOIN khoa_hoc k ON k.id=COALESCE(e.course_id,m.course_id)
                LEFT JOIN giao_dich p ON p.id=(
                    SELECT g.id FROM giao_dich g WHERE g.invoice_id=h.id AND g.status='SUCCESS'
                    ORDER BY g.paid_at DESC,g.id DESC LIMIT 1)
                LEFT JOIN nhan_vien n ON n.id=p.collected_by LEFT JOIN nguoi_dung nu ON nu.id=n.user_id
                WHERE h.id=? OR CONCAT('HD',h.invoice_number)=UPPER(?)
                ORDER BY (h.id=?) DESC LIMIT 1
                """,input,input,input).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy hóa đơn."));
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> shifts(String employee) {
        var rows=sql.queryForList("SELECT * FROM ca_thu_tien WHERE employee_id=? ORDER BY opened_at DESC,id",employee);
        Map<String,Object> current=new LinkedHashMap<>();
        for (var row:rows) {
            if ("OPEN".equals(row.get("status"))) {
                current=new LinkedHashMap<>(row);
                current.putAll(totals((String)row.get("id"),(BigDecimal)row.get("opening_cash")));
                break;
            }
        }
        String shiftId=(String)current.get("id");
        var pendingCash=pendingCounterOrders();
        var staff=staffInShift(shiftId);
        var attributed=attributedInShift(shiftId);
        return Map.of("current",current,"history",rows,"pendingCash",pendingCash,"staff",staff,"staffOrders",attributed);
    }

    private List<Map<String,Object>> pendingCounterOrders() {
        return sql.queryForList("""
                SELECT o.order_code AS orderCode,o.invoice_id AS invoiceId,h.invoice_number AS invoiceNumber,
                       u.full_name AS studentName,k.name AS courseName,k.id AS courseId,
                       h.total_due-h.total_paid AS amount,o.created_at AS createdAt,
                       n.employee_code AS staffCode,nu.full_name AS staffName
                FROM don_thanh_toan o JOIN hoa_don h ON h.id=o.invoice_id
                JOIN hoc_vien v ON v.id=o.student_id JOIN nguoi_dung u ON u.id=v.user_id
                LEFT JOIN lop_hoc c ON c.id=o.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
                JOIN khoa_hoc k ON k.id=COALESCE(o.course_id,m.course_id)
                LEFT JOIN nhan_vien n ON n.id=o.created_by_staff_id LEFT JOIN nguoi_dung nu ON nu.id=n.user_id
                WHERE o.provider='COUNTER' AND o.status='PENDING' AND k.status='ACTIVE' AND h.status IN ('UNPAID','PARTIAL') AND h.total_due>h.total_paid
                ORDER BY o.created_at DESC,o.order_code DESC
                """);
    }

    private List<Map<String,Object>> staffInShift(String shiftId) {
        return sql.queryForList("""
                SELECT n.id AS staffId,n.employee_code AS staffCode,u.full_name AS staffName
                FROM nhan_vien n JOIN nguoi_dung u ON u.id=n.user_id
                WHERE n.id IN (
                    SELECT w.employee_id FROM ca_lam_viec w WHERE w.work_day=CURRENT_DATE
                        AND EXISTS (
                            SELECT 1 FROM tai_khoan a JOIN tai_khoan_vai_tro r ON r.account_id=a.id
                            WHERE a.user_id=n.user_id AND r.role_id='TRAINING_STAFF'
                        )
                    UNION
                    SELECT o.created_by_staff_id FROM don_thanh_toan o
                    WHERE o.provider='COUNTER' AND o.created_at >= CURRENT_DATE
                      AND o.created_at < CURRENT_DATE+INTERVAL 1 DAY
                    UNION
                    SELECT o.created_by_staff_id FROM don_thanh_toan o JOIN giao_dich g ON g.invoice_id=o.invoice_id
                    WHERE o.provider='COUNTER' AND g.shift_id=? AND g.method='CASH' AND g.status='SUCCESS'
                ) ORDER BY u.full_name,n.employee_code
                """,shiftId);
    }

    private List<Map<String,Object>> attributedInShift(String shiftId) {
        return sql.queryForList("""
                SELECT o.created_by_staff_id AS staffId,o.order_code AS orderCode,u.full_name AS studentName,
                       k.name AS courseName,o.amount,o.status,o.created_at AS createdAt,
                       SUM(IF(g.id IS NULL,0,g.amount)) AS cashCollected
                FROM don_thanh_toan o JOIN hoc_vien v ON v.id=o.student_id JOIN nguoi_dung u ON u.id=v.user_id
                LEFT JOIN lop_hoc c ON c.id=o.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
                JOIN khoa_hoc k ON k.id=COALESCE(o.course_id,m.course_id)
                LEFT JOIN giao_dich g ON g.invoice_id=o.invoice_id AND g.shift_id=? AND g.method='CASH' AND g.status='SUCCESS'
                WHERE o.provider='COUNTER' AND o.created_by_staff_id IS NOT NULL
                  AND ((o.created_at >= CURRENT_DATE AND o.created_at < CURRENT_DATE+INTERVAL 1 DAY) OR g.id IS NOT NULL)
                GROUP BY o.created_by_staff_id,o.order_code,u.full_name,k.name,o.amount,o.status,o.created_at
                ORDER BY o.created_at DESC,o.order_code DESC
                """,shiftId);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Map<String,Object> close(String employee,String id,BigDecimal actualCash,String note) {
        lockEmployee(employee);
        var shift=sql.queryForList("SELECT * FROM ca_thu_tien WHERE id=? AND employee_id=? FOR UPDATE",id,employee)
                .stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        String normalized=note==null ? "" : note.strip();
        if ("CLOSED".equals(shift.get("status"))) {
            if (actualCash.compareTo((BigDecimal)shift.get("actual_cash"))==0
                    && normalized.equals(shift.get("close_note"))) return shift;
            throw new IllegalStateException("Ca đã chốt, không được sửa số tiền hoặc ghi chú.");
        }
        var summary=totals(id,(BigDecimal)shift.get("opening_cash"));
        BigDecimal difference=actualCash.subtract(summary.get("expected_cash"));
        if (difference.signum()!=0 && normalized.isBlank()) {
            throw new IllegalStateException("Có chênh lệch quỹ. Bắt buộc ghi lý do trước khi chốt ca.");
        }
        sql.update("""
                UPDATE ca_thu_tien SET status='CLOSED',closed_at=CURRENT_TIMESTAMP,cash_received=?,cash_refunded=?,
                    expected_cash=?,actual_cash=?,difference=?,close_note=? WHERE id=?
                """,summary.get("cash_received"),summary.get("cash_refunded"),summary.get("expected_cash"),
                actualCash,difference,normalized,id);
        return sql.queryForMap("SELECT * FROM ca_thu_tien WHERE id=?",id);
    }

    private Map<String,BigDecimal> totals(String id,BigDecimal opening) {
        BigDecimal received=sql.queryForObject("""
                SELECT COALESCE(SUM(amount),0) FROM giao_dich WHERE shift_id=? AND method='CASH' AND status='SUCCESS'
                """,BigDecimal.class,id);
        BigDecimal refunded=sql.queryForObject("""
                SELECT COALESCE(SUM(amount),0) FROM hoan_tien_demo WHERE shift_id=? AND method='CASH'
                """,BigDecimal.class,id);
        return Map.of("cash_received",received,"cash_refunded",refunded,"expected_cash",opening.add(received).subtract(refunded));
    }

    private void lockEmployee(String employee) {
        if (sql.queryForList("SELECT id FROM nhan_vien WHERE id=? AND status='ACTIVE' AND deleted=false FOR UPDATE",
                String.class,employee).isEmpty()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> revenueTransactions(LocalDate from,LocalDate to,String query,int page) {
        if (to.isBefore(from) || from.getYear()<1000 || to.getYear()>9998 || query.length()>100 || page<1) {
            throw new IllegalArgumentException("Bộ lọc giao dịch không hợp lệ.");
        }
        String scope="""
                FROM (
                    SELECT CONCAT('P-',g.id) AS row_id,g.paid_at AS event_at,g.reference_code AS reference,
                        (SELECT MAX(o.order_code) FROM don_thanh_toan o WHERE o.invoice_id=g.invoice_id) AS order_code,
                        g.invoice_id,h.student_id,g.method,g.amount AS received,0 AS refunded,'RECORDED' AS status,g.collected_by AS collector_id
                    FROM giao_dich g JOIN hoa_don h ON h.id=g.invoice_id WHERE g.status='SUCCESS'
                      AND NOT EXISTS(SELECT 1 FROM bien_nhan_thanh_toan r JOIN don_thanh_toan o ON o.order_code=r.order_code
                          WHERE r.reference=g.reference_code AND COALESCE(r.resolved_invoice_id,o.invoice_id)=g.invoice_id
                            AND (r.reason IS NULL OR r.resolution IN ('TRANSFER','ADJUST')))
                    UNION ALL
                    SELECT CONCAT('O-',r.reference),r.received_at,r.reference,o.order_code,
                        COALESCE(r.resolved_invoice_id,o.invoice_id),o.student_id,'BANK_TRANSFER',r.amount,0,
                        IF(r.reason IS NOT NULL AND r.resolution IS NULL,'REVIEW','RECORDED'),NULL
                    FROM bien_nhan_thanh_toan r JOIN don_thanh_toan o ON o.order_code=r.order_code
                    UNION ALL
                    SELECT CONCAT('F-',f.id),f.created_at,f.id,
                        (SELECT MAX(o.order_code) FROM don_thanh_toan o WHERE o.invoice_id=f.invoice_id),
                        f.invoice_id,h.student_id,f.method,0,f.amount,'REFUNDED',NULL
                    FROM hoan_tien_demo f JOIN hoa_don h ON h.id=f.invoice_id
                    UNION ALL
                    SELECT CONCAT('R-',r.reference),r.resolved_at,COALESCE(r.adjustment_refund_reference,r.reference),o.order_code,o.invoice_id,
                        o.student_id,'BANK_TRANSFER',0,IF(r.resolution='ADJUST',r.adjustment_refund,r.amount),'REFUNDED',r.resolved_by
                    FROM bien_nhan_thanh_toan r JOIN don_thanh_toan o ON o.order_code=r.order_code
                    WHERE r.resolution IN ('REFUND_DEMO','REFUND_CONFIRMED') OR r.adjustment_refund>0
                    UNION ALL
                    SELECT CONCAT('U-',s.reference),s.received_at,COALESCE(s.bank_reference,s.reference),NULL,
                        NULL,NULL,'BANK_TRANSFER',s.amount,0,'REVIEW',NULL
                    FROM sepay_su_kien s WHERE s.status='UNMATCHED'
                ) t
                LEFT JOIN hoc_vien v ON v.id=t.student_id LEFT JOIN nguoi_dung u ON u.id=v.user_id
                LEFT JOIN hoa_don h ON h.id=t.invoice_id
                LEFT JOIN don_thanh_toan linked ON linked.order_code=t.order_code
                LEFT JOIN nhan_vien creator ON creator.id=linked.created_by_staff_id
                LEFT JOIN nguoi_dung creator_user ON creator_user.id=creator.user_id
                LEFT JOIN nhan_vien collector ON collector.id=t.collector_id
                LEFT JOIN nguoi_dung collector_user ON collector_user.id=collector.user_id
                WHERE t.event_at>=? AND t.event_at<?
                  AND LOCATE(CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci,
                      CONVERT(CONCAT_WS(' ',t.reference,t.order_code,u.full_name,t.invoice_id,
                          IF(h.invoice_number IS NULL,NULL,CONCAT('HD',h.invoice_number))) USING utf8mb4)
                      COLLATE utf8mb4_0900_ai_ci)>0
                """;
        var start=from.atStartOfDay();
        var end=to.plusDays(1).atStartOfDay();
        String term=query.strip();
        long total=sql.queryForObject("SELECT COUNT(*) "+scope,Long.class,start,end,term);
        long currentPage=Math.min(page,Math.max(1,(total+19)/20));
        var rows=sql.queryForList("""
                SELECT t.row_id AS id,t.event_at AS eventAt,t.reference,t.order_code AS orderCode,
                       u.full_name AS studentName,t.method,t.received,t.refunded,t.received-t.refunded AS net,
                       t.status,t.invoice_id AS invoiceId,creator_user.full_name AS registeredBy, collector_user.full_name AS collectedBy,
                       IF(h.invoice_number IS NULL,NULL,CONCAT('HD',h.invoice_number)) AS invoiceCode
                """+scope+" ORDER BY t.event_at DESC,t.row_id DESC LIMIT 20 OFFSET ?",start,end,term,(currentPage-1)*20);
        return Map.of("items",rows,"total",total,"page",currentPage);
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> revenue(LocalDate from,LocalDate to) {
        if (to.isBefore(from) || from.getYear()<1000 || to.getYear()>9998) {
            throw new IllegalArgumentException("Khoảng ngày không hợp lệ.");
        }
        // Online receipts keep their original date when reconciled into an invoice later.
        var days=sql.queryForList("""
                SELECT DATE(event_at) AS day,SUM(received) AS received,SUM(refunded) AS refunded,
                       SUM(cash_received) AS cashReceived,SUM(cash_refunded) AS cashRefunded,
                       SUM(pending_review) AS pendingReview,SUM(received-refunded) AS netReceived
                FROM (
                    SELECT g.paid_at AS event_at,g.amount AS received,0 AS refunded,
                           IF(g.method='CASH',g.amount,0) AS cash_received,0 AS cash_refunded,0 AS pending_review
                    FROM giao_dich g WHERE g.status='SUCCESS'
                      AND NOT EXISTS(SELECT 1 FROM bien_nhan_thanh_toan r JOIN don_thanh_toan o ON o.order_code=r.order_code
                          WHERE r.reference=g.reference_code AND COALESCE(r.resolved_invoice_id,o.invoice_id)=g.invoice_id
                            AND (r.reason IS NULL OR r.resolution IN ('TRANSFER','ADJUST')))
                    UNION ALL
                    SELECT r.received_at,r.amount,0,0,0,
                           IF(r.reason IS NOT NULL AND r.resolution IS NULL,r.amount,0)
                    FROM bien_nhan_thanh_toan r
                    UNION ALL
                    SELECT f.created_at,0,f.amount,0,IF(f.method='CASH',f.amount,0),0 FROM hoan_tien_demo f
                    UNION ALL
                    SELECT received_at,amount,0,0,0,amount FROM sepay_su_kien WHERE status='UNMATCHED'
                    UNION ALL
                    SELECT r.resolved_at,0,IF(r.resolution='ADJUST',r.adjustment_refund,r.amount),0,0,0 FROM bien_nhan_thanh_toan r
                    WHERE r.resolution IN ('REFUND_DEMO','REFUND_CONFIRMED') OR r.adjustment_refund>0
                ) movements
                WHERE event_at>=? AND event_at<? GROUP BY DATE(event_at) ORDER BY day
                """,from.atStartOfDay(),to.plusDays(1).atStartOfDay());
        var summary=new LinkedHashMap<String,BigDecimal>();
        for (String key:List.of("received","refunded","cashReceived","cashRefunded","pendingReview","netReceived")) {
            BigDecimal total=BigDecimal.ZERO;
            for (var day:days) total=total.add((BigDecimal)day.get(key));
            summary.put(key,total);
        }
        return Map.of("from",from,"to",to,"summary",summary,"days",days);
    }
}
