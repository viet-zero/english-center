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
public class AccountingService {
    private final JdbcTemplate sql;
    public AccountingService(JdbcTemplate sql) { this.sql=sql; }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> collections(int year, int page) {
        if (year < 2000 || year > 9998) throw new IllegalArgumentException("Năm không hợp lệ.");
        var from = LocalDate.of(year, 1, 1).atStartOfDay();
        var end = from.plusYears(1);
        var summary = sql.queryForMap(new DemoScopeService(sql).scopeRead("""
                SELECT COUNT(*) AS receiptCount,COALESCE(SUM(g.amount),0) AS total,
                    COALESCE(SUM(CASE WHEN g.method='CASH' THEN g.amount END),0) AS cash,
                    COALESCE(SUM(CASE WHEN g.method<>'CASH' THEN g.amount END),0) AS transfer
                FROM report_giao_dich g WHERE g.status='SUCCESS' AND g.paid_at>=? AND g.paid_at<?
                """,true),from,end);
        var receipts = sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT g.id,g.reference_code AS reference,g.paid_at AS receivedAt,g.amount,g.method,
                    h.invoice_number AS invoiceNumber,u.full_name AS staffName,n.employee_code AS staffCode,a.username
                FROM report_giao_dich g JOIN hoa_don h ON h.id=g.invoice_id
                LEFT JOIN nhan_vien n ON n.id=g.collected_by LEFT JOIN nguoi_dung u ON u.id=n.user_id
                LEFT JOIN tai_khoan a ON a.user_id=u.id
                WHERE g.status='SUCCESS' AND g.paid_at>=? AND g.paid_at<?
                ORDER BY g.paid_at DESC,g.id DESC LIMIT 20 OFFSET ?
                """,true),from,end,(Math.max(page,1)-1L)*20);
        return Map.of("year",year,"summary",summary,"receipts",receipts);
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> reportInvoice(String id) {
        var invoice=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT CONCAT('HD',LPAD(invoice_number,2,'0')) AS invoiceCode,total_paid AS totalPaid,
                       total_due-total_paid AS remainingAmount,status
                FROM hoa_don WHERE id=?
                """,true),id).stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var history=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT reference_code AS reference,paid_at AS eventAt,method,amount,status
                FROM report_giao_dich WHERE invoice_id=?
                UNION ALL
                SELECT id,created_at,method,amount,'REFUNDED'
                FROM report_hoan_tien WHERE invoice_id=?
                UNION ALL
                SELECT COALESCE(adjustment_refund_reference,reference),resolved_at,'BANK_TRANSFER',adjustment_refund,'REFUNDED'
                FROM report_bien_nhan WHERE resolved_invoice_id=? AND adjustment_refund>0
                ORDER BY eventAt DESC,reference DESC LIMIT 20
                """,true),id,id,id);
        return Map.of("invoice",invoice,"history",history);
    }

    @Transactional(readOnly=true)
    public Map<String,Object> searchInvoices(String query, int page, java.time.LocalDate start,
            java.time.LocalDate end, String status) {
        String term = query.strip();
        if (term.length()>100) throw new IllegalArgumentException("Từ khóa quá dài.");
        if (start != null && end != null && start.isAfter(end)) {
            throw new IllegalArgumentException("Khoảng ngày không hợp lệ.");
        }
        String number = term.replaceFirst("(?i)^(?:#|HD)[ -]*(?=[0-9])", "");
        String refunded = "EXISTS(SELECT 1 FROM report_hoan_tien f WHERE f.invoice_id=h.id)";
        String date = "(SELECT MAX(g.paid_at) FROM report_giao_dich g WHERE g.invoice_id=h.id AND g.status='SUCCESS')";
        StringBuilder from = new StringBuilder("""
                FROM hoa_don h JOIN hoc_vien v ON v.id=h.student_id JOIN nguoi_dung u ON u.id=v.user_id
                WHERE (?='' OR h.id=? OR LOCATE(UPPER(?),CONCAT('HD',LPAD(h.invoice_number,2,'0')))>0
                  OR REPLACE(LOWER(CONVERT(u.full_name USING utf8mb4)),'đ','d') COLLATE utf8mb4_0900_ai_ci
                       LIKE CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci ESCAPE '!'
                  OR LOCATE(?,u.phone)>0
                  OR EXISTS(SELECT 1 FROM don_thanh_toan o WHERE o.invoice_id=h.id
                            AND LOCATE(?,CAST(o.order_code AS CHAR))>0))
                """);
        var args = new java.util.ArrayList<Object>(List.of(term, term, number, containsName(term), term, number));
        if ("REFUNDED".equals(status)) from.append(" AND ").append(refunded);
        if ("PAID".equals(status)) from.append(" AND h.status='PAID' AND NOT ").append(refunded);
        if (start != null) { from.append(" AND ").append(date).append(">=?"); args.add(start.atStartOfDay()); }
        if (end != null) { from.append(" AND ").append(date).append("<?"); args.add(end.plusDays(1).atStartOfDay()); }
        long total = sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) " + from,true), Long.class, args.toArray());
        int current = (int)Math.max(1,Math.min(page,(total+19)/20));
        args.add((current-1L)*20);
        var rows = sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT h.id,h.invoice_number AS invoiceNumber,v.id AS studentId,u.full_name AS studentName,v.student_code AS studentCode,
                    u.phone,CASE WHEN %s THEN 'REFUNDED' ELSE h.status END AS status,
                    h.total_due AS totalDue,h.total_paid AS totalPaid,%s AS paidAt,
                    (SELECT GROUP_CONCAT(DISTINCT CONCAT_WS(' · ',k.name,c.class_code) ORDER BY k.name SEPARATOR ', ')
                     FROM chi_tiet_hoa_don d LEFT JOIN dang_ky_hoc_phan e ON e.id=d.enrollment_id
                     LEFT JOIN lop_hoc c ON c.id=e.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
                     LEFT JOIN khoa_hoc k ON k.id=COALESCE(e.course_id,m.course_id) WHERE d.invoice_id=h.id) AS courseName
                """.formatted(refunded,date) + from + " ORDER BY h.invoice_number DESC LIMIT 20 OFFSET ?",true),args.toArray());
        return Map.of("items",rows,"total",total,"page",current);
    }

    @Transactional(readOnly=true)
    public List<Map<String,Object>> searchInvoiceClasses(String query) {
        String term = query.strip();
        if (term.isEmpty()) return List.of();
        if (term.length()>100) throw new IllegalArgumentException("Từ khóa quá dài.");
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT c.id,c.class_code AS classCode,m.name AS moduleName,k.name AS courseName,c.status
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
                WHERE REPLACE(LOWER(CONVERT(CONCAT_WS(' ',c.class_code,m.name,k.name) USING utf8mb4)),
                              'đ','d') COLLATE utf8mb4_0900_ai_ci
                       LIKE CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci ESCAPE '!'
                ORDER BY (c.class_code=?) DESC,c.class_code,c.id
                LIMIT 25
                """,true),containsName(term),term);
    }

    private static String containsName(String term) {
        return "%" + term.toLowerCase(java.util.Locale.ROOT).replace('đ','d')
                .replace("!","!!").replace("%","!%").replace("_","!_") + "%";
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> classInvoices(String classId) {
        var classroom = sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT c.class_code AS classCode,m.name AS moduleName,k.name AS courseName
                FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
                WHERE c.id=?
                """,true),classId).stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var rows = sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT v.id AS studentId,v.student_code AS studentCode,u.full_name AS studentName,
                       h.id AS invoiceId,h.invoice_number AS invoiceNumber,h.total_paid AS totalPaid,h.status,
                       payment.method,payment.paid_at AS paidAt
                FROM dang_ky_hoc_phan e JOIN hoc_vien v ON v.id=e.student_id JOIN nguoi_dung u ON u.id=v.user_id
                LEFT JOIN hoa_don h ON h.student_id=v.id AND EXISTS(
                    SELECT 1 FROM chi_tiet_hoa_don d WHERE d.invoice_id=h.id AND d.enrollment_id=e.id)
                LEFT JOIN giao_dich payment ON payment.id=(
                    SELECT g.id FROM report_giao_dich g WHERE g.invoice_id=h.id AND g.status='SUCCESS'
                    ORDER BY g.paid_at DESC,g.id DESC LIMIT 1
                )
                WHERE e.class_id=? AND e.status IN ('CONFIRMED','COMPLETED')
                ORDER BY u.full_name,v.student_code,h.invoice_number DESC
                """,true),classId);
        return Map.of("classroom",classroom,"items",rows);
    }

    @Transactional(readOnly=true)
    public Map<String,Object> receiptDetails(String input) {
        return sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT h.id,h.invoice_number AS invoiceNumber,v.student_code AS studentCode,
                    u.full_name AS studentName,u.phone AS studentPhone,i.enrollment_id AS enrollmentId,
                    k.name AS courseName,cp.code AS couponCode,
                    h.total_due+h.discount+h.retention_credit_applied AS tuition,h.discount,
                    h.retention_credit_applied AS retentionCreditApplied,h.total_due AS totalDue,h.total_paid AS totalPaid,h.status,
                    p.paid_at AS paidAt,p.method AS paymentMethod,p.reference_code AS transactionCode,
                    i.enrollment_id AS enrollmentId,e.preferred_shift AS preferredShift,e.preferred_days AS preferredDays,
                    u.phone AS studentPhone,h.total_due-h.total_paid AS balance,nu.full_name AS collectorName
                FROM hoa_don h
                JOIN hoc_vien v ON v.id=h.student_id JOIN nguoi_dung u ON u.id=v.user_id
                LEFT JOIN chi_tiet_hoa_don i ON i.id=(SELECT MIN(i2.id) FROM chi_tiet_hoa_don i2 WHERE i2.invoice_id=h.id)
                LEFT JOIN dang_ky_hoc_phan e ON e.id=i.enrollment_id
                LEFT JOIN ma_giam_gia cp ON cp.id=h.voucher_id
                LEFT JOIN don_thanh_toan linked_order ON linked_order.invoice_id=h.id
                LEFT JOIN lop_hoc c ON c.id=COALESCE(e.class_id,linked_order.class_id) LEFT JOIN hoc_phan m ON m.id=c.module_id
                LEFT JOIN khoa_hoc k ON k.id=COALESCE(e.course_id,linked_order.course_id,m.course_id)
                LEFT JOIN giao_dich p ON p.id=(
                    SELECT g.id FROM report_giao_dich g WHERE g.invoice_id=h.id AND g.status='SUCCESS'
                    ORDER BY g.paid_at DESC,g.id DESC LIMIT 1)
                LEFT JOIN nhan_vien n ON n.id=p.collected_by LEFT JOIN nguoi_dung nu ON nu.id=n.user_id
                WHERE h.id=? OR CONCAT('HD',LPAD(h.invoice_number,2,'0'))=UPPER(?)
                ORDER BY (h.id=?) DESC LIMIT 1
                """,true),input,input,input).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy hóa đơn."));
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
                    FROM report_giao_dich g JOIN hoa_don h ON h.id=g.invoice_id WHERE g.status='SUCCESS'
                      AND NOT EXISTS(SELECT 1 FROM report_bien_nhan r JOIN don_thanh_toan o ON o.order_code=r.order_code
                          WHERE r.reference=g.reference_code AND COALESCE(r.resolved_invoice_id,o.invoice_id)=g.invoice_id
                            AND (r.reason IS NULL OR r.resolution IN ('TRANSFER','ADJUST')))
                    UNION ALL
                    SELECT CONCAT('O-',r.reference),r.received_at,r.reference,o.order_code,
                        COALESCE(r.resolved_invoice_id,o.invoice_id),o.student_id,'BANK_TRANSFER',r.amount,0,
                        IF(r.reason IS NOT NULL AND r.resolution IS NULL,'REVIEW','RECORDED'),NULL
                    FROM report_bien_nhan r JOIN don_thanh_toan o ON o.order_code=r.order_code
                    UNION ALL
                    SELECT CONCAT('F-',f.id),f.created_at,f.id,
                        (SELECT MAX(o.order_code) FROM don_thanh_toan o WHERE o.invoice_id=f.invoice_id),
                        f.invoice_id,h.student_id,f.method,0,f.amount,'REFUNDED',NULL
                    FROM report_hoan_tien f JOIN hoa_don h ON h.id=f.invoice_id
                    UNION ALL
                    SELECT CONCAT('R-',r.reference),r.resolved_at,COALESCE(r.adjustment_refund_reference,r.reference),o.order_code,o.invoice_id,
                        o.student_id,'BANK_TRANSFER',0,IF(r.resolution='ADJUST',r.adjustment_refund,r.amount),'REFUNDED',r.resolved_by
                    FROM report_bien_nhan r JOIN don_thanh_toan o ON o.order_code=r.order_code
                    WHERE r.resolution IN ('REFUND_DEMO','REFUND_CONFIRMED') OR r.adjustment_refund>0
                    UNION ALL
                    SELECT CONCAT('U-',s.reference),s.received_at,COALESCE(s.bank_reference,s.reference),NULL,
                        NULL,NULL,'BANK_TRANSFER',s.amount,0,'REVIEW',NULL
                    FROM report_sepay s WHERE s.status='UNMATCHED'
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
                          IF(h.invoice_number IS NULL,NULL,CONCAT('HD',LPAD(h.invoice_number,2,'0')))) USING utf8mb4)
                      COLLATE utf8mb4_0900_ai_ci)>0
                """;
        var start=from.atStartOfDay();
        var end=to.plusDays(1).atStartOfDay();
        String term=query.strip();
        long total=sql.queryForObject(new DemoScopeService(sql).scopeRead("SELECT COUNT(*) "+scope,true),Long.class,start,end,term);
        long currentPage=Math.min(page,Math.max(1,(total+19)/20));
        var rows=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT t.row_id AS id,t.event_at AS eventAt,t.reference,t.order_code AS orderCode,
                       u.full_name AS studentName,t.method,t.received,t.refunded,t.received-t.refunded AS net,
                       t.status,t.invoice_id AS invoiceId,creator_user.full_name AS registeredBy, collector_user.full_name AS collectedBy,
                       IF(h.invoice_number IS NULL,NULL,CONCAT('HD',LPAD(h.invoice_number,2,'0'))) AS invoiceCode
                """+scope+" ORDER BY t.event_at DESC,t.row_id DESC LIMIT 20 OFFSET ?",true),start,end,term,(currentPage-1)*20);
        return Map.of("items",rows,"total",total,"page",currentPage);
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> revenue(LocalDate from,LocalDate to) {
        if (to.isBefore(from) || from.getYear()<1000 || to.getYear()>9998) {
            throw new IllegalArgumentException("Khoảng ngày không hợp lệ.");
        }
        // Online receipts keep their original date when reconciled into an invoice later.
        var days=sql.queryForList(new DemoScopeService(sql).scopeRead("""
                SELECT DATE(event_at) AS day,SUM(received) AS received,SUM(refunded) AS refunded,
                       SUM(cash_received) AS cashReceived,SUM(cash_refunded) AS cashRefunded,
                       SUM(pending_review) AS pendingReview,SUM(received-refunded) AS netReceived
                FROM (
                    SELECT g.paid_at AS event_at,g.amount AS received,0 AS refunded,
                           IF(g.method='CASH',g.amount,0) AS cash_received,0 AS cash_refunded,0 AS pending_review
                    FROM report_giao_dich g WHERE g.status='SUCCESS'
                      AND NOT EXISTS(SELECT 1 FROM report_bien_nhan r JOIN don_thanh_toan o ON o.order_code=r.order_code
                          WHERE r.reference=g.reference_code AND COALESCE(r.resolved_invoice_id,o.invoice_id)=g.invoice_id
                            AND (r.reason IS NULL OR r.resolution IN ('TRANSFER','ADJUST')))
                    UNION ALL
                    SELECT r.received_at,r.amount,0,0,0,
                           IF(r.reason IS NOT NULL AND r.resolution IS NULL,r.amount,0)
                    FROM report_bien_nhan r
                    UNION ALL
                    SELECT f.created_at,0,f.amount,0,IF(f.method='CASH',f.amount,0),0 FROM report_hoan_tien f
                    UNION ALL
                    SELECT received_at,amount,0,0,0,amount FROM report_sepay WHERE status='UNMATCHED'
                    UNION ALL
                    SELECT r.resolved_at,0,IF(r.resolution='ADJUST',r.adjustment_refund,r.amount),0,0,0 FROM report_bien_nhan r
                    WHERE r.resolution IN ('REFUND_DEMO','REFUND_CONFIRMED') OR r.adjustment_refund>0
                ) movements
                WHERE event_at>=? AND event_at<? GROUP BY DATE(event_at) ORDER BY day
                """,true),from.atStartOfDay(),to.plusDays(1).atStartOfDay());
        var summary=new LinkedHashMap<String,BigDecimal>();
        for (String key:List.of("received","refunded","cashReceived","cashRefunded","pendingReview","netReceived")) {
            BigDecimal total=BigDecimal.ZERO;
            for (var day:days) total=total.add((BigDecimal)day.get(key));
            summary.put(key,total);
        }
        return Map.of("from",from,"to",to,"summary",summary,"days",days);
    }
}
