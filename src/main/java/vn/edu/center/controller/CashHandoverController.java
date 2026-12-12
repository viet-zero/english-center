package vn.edu.center.controller;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.Principal;
import java.util.LinkedHashMap;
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

    private static final String DETAILS = """
        FROM cash_handover c JOIN don_thanh_toan o ON o.order_code=c.order_code
        JOIN hoa_don h ON h.id=o.invoice_id JOIN hoc_vien s ON s.id=o.student_id
        JOIN nguoi_dung u ON u.id=s.user_id LEFT JOIN lop_hoc cl ON cl.id=o.class_id
        JOIN khoa_hoc k ON k.id=COALESCE(o.course_id,cl.course_id)
        LEFT JOIN nhan_vien collector ON collector.id=c.received_by
        LEFT JOIN nguoi_dung collector_user ON collector_user.id=collector.user_id
        LEFT JOIN nhan_vien accountant ON accountant.id=c.handed_to
        LEFT JOIN nguoi_dung accountant_user ON accountant_user.id=accountant.user_id
        LEFT JOIN (SELECT invoice_id,SUM(amount) amount FROM giao_dich
                   WHERE status='SUCCESS' AND method='CASH' GROUP BY invoice_id) cash ON cash.invoice_id=h.id
        """;

    @GetMapping("/api/training/cash-handover")
    public Map<String,Object> training(Principal principal) {
        users.employeeId(principal);
        return Map.of("pending", sql.queryForList(new vn.edu.center.service.DemoScopeService(sql).scopeRead("""
            SELECT o.order_code AS orderCode,o.invoice_id AS invoiceId,h.invoice_number AS invoiceNumber,
                   u.full_name AS studentName,k.name AS courseName,h.total_due-h.total_paid AS amount,
                   cash.amount AS paidCash,c.received_at AS receivedAt
            """ + DETAILS + """
            WHERE o.provider='COUNTER' AND o.checkout_url IS NULL AND o.transfer_reported_at IS NULL
              AND o.status='PENDING' AND c.received_at IS NULL ORDER BY o.created_at DESC,o.order_code
            """, false)));
    }

    @GetMapping("/api/accounting/cash-handover")
    public List<Map<String,Object>> accounting() {
        var rows=sql.queryForList(new vn.edu.center.service.DemoScopeService(sql).scopeRead("""
            SELECT o.order_code AS orderCode,o.invoice_id AS invoiceId,
                   CASE WHEN c.handed_at IS NULL THEN 'PENDING' ELSE 'CONFIRMED' END AS status,
                   COALESCE(c.declared_amount,cash.amount,h.total_due) AS declaredTotal,
                   c.actual_handed_amount AS actualReceivedTotal,c.discrepancy_reason AS discrepancyReason,
                   c.received_at AS createdAt,c.handed_at AS confirmedAt,
                   trainer_user.full_name AS trainingName,trainer.employee_code AS trainingCode,
                   accountant_user.full_name AS accountantName,accountant.employee_code AS accountantCode,
                   c.received_at AS receivedAt,c.handed_at AS handedAt,
                   collector_user.full_name AS collectorName,collector.employee_code AS collectorCode,
                   u.full_name AS studentName,k.name AS courseName,h.invoice_number AS invoiceNumber,
                   COALESCE(c.declared_amount,cash.amount,h.total_due) AS amount
            """ + DETAILS + """
            LEFT JOIN nhan_vien trainer ON trainer.id=c.received_by
            LEFT JOIN nguoi_dung trainer_user ON trainer_user.id=trainer.user_id
            WHERE o.provider='COUNTER' AND c.received_at IS NOT NULL
            ORDER BY (c.handed_at IS NULL) DESC,c.received_at DESC,o.order_code
            """, false));
        for (var row:rows) {
            var item = new LinkedHashMap<String,Object>();
            item.put("orderCode",row.get("orderCode"));
            item.put("invoiceId",row.get("invoiceId"));
            item.put("invoiceNumber",row.get("invoiceNumber"));
            item.put("studentName",row.get("studentName"));
            item.put("courseName",row.get("courseName"));
            item.put("collectorName",row.get("collectorName"));
            item.put("collectorCode",row.get("collectorCode"));
            item.put("amount",row.get("amount"));
            row.put("items",List.of(item));
        }
        return rows;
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
        BigDecimal amount=(BigDecimal)row.get("remaining");
        if (amount == null || amount.signum() <= 0) throw new IllegalStateException("Hóa đơn không còn số tiền mặt cần bàn giao.");
        payments.recordTrainingCash((String)row.get("invoice_id"), employee, amount, "TRAINING-CASH-" + code);
        sql.update("UPDATE cash_handover SET received_by=?,received_at=CURRENT_TIMESTAMP,declared_amount=? WHERE order_code=?",
                employee,amount,code);
    }

    @PostMapping("/api/accounting/cash-handover/{orderCode}/confirm")
    @Transactional(isolation=Isolation.READ_COMMITTED)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(Principal principal, @PathVariable long orderCode, @RequestBody ConfirmRequest request) {
        String accountant = users.employeeId(principal);
        if (request == null || request.actualAmount() == null || request.actualAmount().signum() < 0)
            throw new IllegalArgumentException("Nhập số tiền thực tế đã nhận hợp lệ.");
        BigDecimal actual;
        try { actual = request.actualAmount().setScale(2, RoundingMode.UNNECESSARY); }
        catch (ArithmeticException invalid) { throw new IllegalArgumentException("Số tiền chỉ được có tối đa 2 chữ số thập phân."); }
        if (actual.precision() > 15) throw new IllegalArgumentException("Số tiền vượt giới hạn.");
        var found=sql.queryForList("""
            SELECT c.declared_amount,c.received_at,c.handed_at,h.id AS invoice_id
            FROM cash_handover c JOIN don_thanh_toan o ON o.order_code=c.order_code
            JOIN hoa_don h ON h.id=o.invoice_id WHERE c.order_code=? FOR UPDATE
            """,orderCode);
        if(found.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var row=found.getFirst();
        new vn.edu.center.service.DemoScopeService(sql).actorInvoice((String)row.get("invoice_id"));
        if(row.get("received_at")==null)throw new IllegalStateException("Đào tạo chưa xác nhận đã thu khoản tiền này.");
        if(row.get("handed_at")!=null)throw new IllegalStateException("Khoản tiền đã được kế toán xác nhận trước đó.");
        String reason=request.reason()==null?"":request.reason().trim();
        if(reason.length()>1000)throw new IllegalArgumentException("Lý do chênh lệch tối đa 1.000 ký tự.");
        if(actual.compareTo((BigDecimal)row.get("declared_amount"))!=0 && reason.isBlank())
            throw new IllegalArgumentException("Ghi rõ lý do chênh lệch khi tiền thực nhận thiếu hoặc thừa.");
        int updated=sql.update("""
            UPDATE cash_handover SET handed_to=?,handed_at=CURRENT_TIMESTAMP,actual_handed_amount=?,
                discrepancy_reason=NULLIF(?, '')
            WHERE order_code=? AND received_at IS NOT NULL AND handed_at IS NULL
            """,accountant,actual,reason,orderCode);
        if(updated!=1)throw new IllegalStateException("Khoản bàn giao đã được xử lý ở phiên khác.");
    }
}
