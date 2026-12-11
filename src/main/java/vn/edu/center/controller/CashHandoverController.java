package vn.edu.center.controller;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.center.service.CurrentUserService;
import vn.edu.center.service.PaymentService;

@RestController
public class CashHandoverController {
    private final JdbcTemplate sql;
    private final PaymentService payments;
    private final CurrentUserService users;

    public CashHandoverController(JdbcTemplate sql, PaymentService payments, CurrentUserService users) {
        this.sql = sql;
        this.payments = payments;
        this.users = users;
    }

    public record ConfirmRequest(BigDecimal actualAmount, String reason) {}

    private static final String PEOPLE = """
        FROM cash_handover c JOIN don_thanh_toan o ON o.order_code=c.order_code
        JOIN hoa_don h ON h.id=o.invoice_id JOIN hoc_vien s ON s.id=o.student_id
        JOIN nguoi_dung u ON u.id=s.user_id JOIN khoa_hoc k ON k.id=COALESCE(o.course_id,
            (SELECT m.course_id FROM lop_hoc cl JOIN hoc_phan m ON m.id=cl.module_id WHERE cl.id=o.class_id))
        LEFT JOIN nhan_vien n ON n.id=c.received_by LEFT JOIN nguoi_dung nu ON nu.id=n.user_id
        LEFT JOIN (SELECT invoice_id,SUM(amount) amount FROM giao_dich WHERE status='SUCCESS' AND method='CASH' GROUP BY invoice_id) p ON p.invoice_id=h.id
        """;

    private List<Map<String,Object>> invoices(String where, Object... args) {
        return sql.queryForList("""
            SELECT o.order_code AS orderCode,o.invoice_id AS invoiceId,h.invoice_number AS invoiceNumber,
                   u.full_name AS studentName,k.name AS courseName,h.total_due AS amount,
                   p.amount AS paidCash,c.received_at AS receivedAt,c.handed_at AS handedAt,
                   n.employee_code AS employeeCode,nu.full_name AS employeeName
            """ + PEOPLE + " WHERE o.provider='COUNTER' AND o.checkout_url IS NULL AND " + where
                + " ORDER BY o.created_at DESC,o.order_code", args);
    }

    @GetMapping("/api/training/cash-handover")
    public Map<String,Object> training(Principal principal) {
        users.employeeId(principal); // Enforce training-staff identity before exposing counter requests.
        return Map.of("pending", invoices("o.status='PENDING' AND c.received_at IS NULL AND o.transfer_reported_at IS NULL"));
    }

    @GetMapping("/api/accounting/cash-handover")
    public List<Map<String,Object>> accounting() {
        return batches("1=1");
    }

    @PostMapping("/api/training/cash-handover/{code}/receive")
    @Transactional(isolation=Isolation.READ_COMMITTED)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void receive(Principal principal, @PathVariable long code) {
        String employee = users.employeeId(principal);
        var rows = sql.queryForList("""
            SELECT o.invoice_id,o.status,o.checkout_url,o.transfer_reported_at,c.received_by,
                   h.total_due-h.total_paid AS remaining
            FROM cash_handover c JOIN don_thanh_toan o ON o.order_code=c.order_code
            JOIN hoa_don h ON h.id=o.invoice_id WHERE c.order_code=? AND o.provider='COUNTER' FOR UPDATE
            """, code);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var row = rows.getFirst();
        new vn.edu.center.service.DemoScopeService(sql).actorInvoice((String)row.get("invoice_id"));
        if (row.get("checkout_url") != null || row.get("transfer_reported_at") != null)
            throw new IllegalStateException("Đơn chuyển khoản không thuộc quy trình thu tiền mặt.");
        if (row.get("received_by") != null) throw new IllegalStateException("Đơn đã được xác nhận nhận tiền.");
        if (!"PENDING".equals(row.get("status"))) throw new IllegalStateException("Đơn không còn chờ xác nhận.");
        payments.recordTrainingCash((String)row.get("invoice_id"), employee,
                (BigDecimal)row.get("remaining"), "TRAINING-CASH-" + code);
        sql.update("UPDATE cash_handover SET received_by=?,received_at=CURRENT_TIMESTAMP WHERE order_code=?", employee, code);
        BigDecimal amount = (BigDecimal)row.get("remaining");
        if (amount == null || amount.signum() <= 0) throw new IllegalStateException("Hóa đơn không còn số tiền mặt cần bàn giao.");
        if (amount.precision() > 15) throw new IllegalArgumentException("Số tiền vượt giới hạn.");
        var key = new org.springframework.jdbc.support.GeneratedKeyHolder();
        sql.update(connection -> {
            var statement=connection.prepareStatement("INSERT INTO cash_handover_batch(created_by,declared_total) VALUES (?,?)",
                    java.sql.Statement.RETURN_GENERATED_KEYS);
            statement.setString(1,employee);
            statement.setBigDecimal(2,amount);
            return statement;
        },key);
        Long batchId = key.getKey().longValue();
        sql.update("INSERT INTO cash_handover_batch_item(batch_id,order_code,invoice_id,amount) VALUES (?,?,?,?)",
                batchId, code, row.get("invoice_id"), amount);
    }

    @PostMapping("/api/accounting/cash-handover/batches/{batchId}/confirm")
    @Transactional(isolation=Isolation.READ_COMMITTED)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(Principal principal, @PathVariable long batchId, @RequestBody ConfirmRequest request) {
        String accountant = users.employeeId(principal);
        if (request == null || request.actualAmount() == null || request.actualAmount().signum() < 0)
            throw new IllegalArgumentException("Nhập số tiền thực tế đã nhận hợp lệ.");
        BigDecimal actual;
        try { actual = request.actualAmount().setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException invalid) { throw new IllegalArgumentException("Số tiền chỉ được có tối đa 2 chữ số thập phân."); }
        if (actual.precision() > 15) throw new IllegalArgumentException("Số tiền vượt giới hạn.");
        String demoDataset=new vn.edu.center.service.DemoScopeService(sql).actorDataset();
        if(demoDataset!=null && sql.queryForObject("SELECT COUNT(*) FROM cash_handover_batch_item bi JOIN hoa_don h ON h.id=bi.invoice_id WHERE bi.batch_id=? AND NOT EXISTS(SELECT 1 FROM demo_member d WHERE d.entity_type='STUDENT' AND d.entity_id=h.student_id AND d.dataset_id=?)",Long.class,batchId,demoDataset)>0)throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        var found = sql.queryForList("SELECT status,declared_total FROM cash_handover_batch WHERE batch_id=? FOR UPDATE", batchId);
        if (found.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var batch = found.getFirst();
        if (!"PENDING".equals(batch.get("status"))) throw new IllegalStateException("Phiếu bàn giao đã được xác nhận trước đó.");
        String reason = request.reason() == null ? "" : request.reason().trim();
        if(reason.length()>1000) throw new IllegalArgumentException("Lý do chênh lệch tối đa 1.000 ký tự.");
        if (actual.compareTo((BigDecimal)batch.get("declared_total")) != 0 && reason.isBlank())
            throw new IllegalArgumentException("Ghi rõ lý do chênh lệch khi tiền thực nhận thiếu hoặc thừa.");
        int itemCount = sql.queryForObject("SELECT COUNT(*) FROM cash_handover_batch_item WHERE batch_id=?", Integer.class, batchId);
        if (itemCount == 0) throw new IllegalStateException("Phiếu bàn giao chưa có hóa đơn.");
        sql.update("""
            UPDATE cash_handover_batch SET status='CONFIRMED',actual_received_total=?,discrepancy_reason=NULLIF(?,''),
                confirmed_by=?,confirmed_at=CURRENT_TIMESTAMP WHERE batch_id=? AND status='PENDING'
            """, actual, reason, accountant, batchId);
        int updated = sql.update("""
            UPDATE cash_handover c JOIN cash_handover_batch_item bi ON bi.order_code=c.order_code
            SET c.handed_to=?,c.handed_at=CURRENT_TIMESTAMP WHERE bi.batch_id=? AND c.received_at IS NOT NULL AND c.handed_at IS NULL
            """, accountant, batchId);
        if (updated != itemCount) throw new IllegalStateException("Một hóa đơn trong phiếu đã đổi trạng thái. Chưa xác nhận sổ quỹ.");
        sql.update("INSERT INTO cash_handover_cashbook(batch_id,amount,recorded_by) VALUES (?,?,?)", batchId, actual, accountant);
    }

    private List<Map<String,Object>> batches(String where, Object... args) {
        var result = sql.queryForList("""
            SELECT b.batch_id AS batchId,b.status,b.declared_total AS declaredTotal,b.actual_received_total AS actualReceivedTotal,
                   b.discrepancy_reason AS discrepancyReason,b.created_at AS createdAt,b.confirmed_at AS confirmedAt,
                   tu.full_name AS trainingName,te.employee_code AS trainingCode,au.full_name AS accountantName,
                   ae.employee_code AS accountantCode,cb.recorded_at AS cashbookAt
            FROM cash_handover_batch b JOIN nhan_vien te ON te.id=b.created_by JOIN nguoi_dung tu ON tu.id=te.user_id
            LEFT JOIN nhan_vien ae ON ae.id=b.confirmed_by LEFT JOIN nguoi_dung au ON au.id=ae.user_id
            LEFT JOIN cash_handover_cashbook cb ON cb.batch_id=b.batch_id
            WHERE """ + " " + where + " ORDER BY b.created_at DESC,b.batch_id DESC", args);
        for (var batch : result) {
            batch.put("items", sql.queryForList("""
                SELECT bi.order_code AS orderCode,bi.invoice_id AS invoiceId,bi.amount,
                       h.invoice_number AS invoiceNumber,u.full_name AS studentName,k.name AS courseName,
                       staffUser.full_name AS collectorName,collector.employee_code AS collectorCode,
                       c.received_at AS receivedAt
                FROM cash_handover_batch_item bi JOIN don_thanh_toan o ON o.order_code=bi.order_code
                JOIN hoa_don h ON h.id=bi.invoice_id JOIN hoc_vien s ON s.id=o.student_id JOIN nguoi_dung u ON u.id=s.user_id
                JOIN cash_handover c ON c.order_code=bi.order_code
                JOIN nhan_vien collector ON collector.id=c.received_by JOIN nguoi_dung staffUser ON staffUser.id=collector.user_id
                LEFT JOIN lop_hoc cl ON cl.id=o.class_id LEFT JOIN hoc_phan m ON m.id=cl.module_id
                JOIN khoa_hoc k ON k.id=COALESCE(o.course_id,m.course_id)
                WHERE bi.batch_id=? ORDER BY bi.order_code
                """, batch.get("batchId")));
        }
        return result;
    }
}
