package vn.edu.center.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.center.entity.Invoice;
import vn.edu.center.entity.Payment;
import vn.edu.center.repository.InvoiceRepository;
import vn.edu.center.repository.PaymentRepository;

@Service
public class PaymentService {
    private final InvoiceRepository invoices;
    private final PaymentRepository payments;

    private final NotificationService notifications;

    private final StaffEnrollmentService staff;
    private final SePayClient sepay;
    private final JdbcTemplate sql;

    public PaymentService(InvoiceRepository invoices, PaymentRepository payments, NotificationService notifications,
            StaffEnrollmentService staff, SePayClient sepay, JdbcTemplate sql) {
        this.invoices = invoices;
        this.payments = payments;
        this.notifications = notifications;
        this.staff = staff;
        this.sepay = sepay;
        this.sql = sql;
    }

    // employeeId must be derived from authentication; this operation records confirmed receipts.
    // A retry must reuse referenceCode. Lock failures require retrying the whole transaction.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Payment recordPayment(String invoiceId, String employeeId, BigDecimal amount,
            String method, String referenceCode) {
        return recordAuthorizedPayment(invoiceId, employeeId, amount, method, referenceCode, false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Payment recordTrainingCash(String invoiceId, String employeeId, BigDecimal amount, String referenceCode) {
        return recordAuthorizedPayment(invoiceId, employeeId, amount, "CASH", referenceCode, true);
    }

    private Payment recordAuthorizedPayment(String invoiceId,String employeeId,BigDecimal amount,String method,String referenceCode,boolean training) {

        if (amount == null || amount.signum() <= 0
                || referenceCode == null || referenceCode.isBlank() || referenceCode.length() > 100
                || !Set.of("CASH", "BANK_TRANSFER").contains(method == null ? "" : method)) {
            throw new IllegalArgumentException("Invalid payment details");
        }
        BigDecimal normalized = amount.setScale(2, RoundingMode.UNNECESSARY);
        if (normalized.precision() > 15) {
            throw new IllegalArgumentException("Amount exceeds supported precision");
        }
        invoices.lockStudentForInvoice(invoiceId);
        var counterCourseStatus = invoices.lockCounterCourseStatus(invoiceId);
        Invoice invoice = invoices.findLockedById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Invoice not found"));
        if (training ? payments.countTrainingRole(employeeId) == 0 : payments.countAccountantRole(employeeId) == 0) {
            throw new IllegalStateException("Active accountant role is required");
        }
        if (!training && sql.queryForObject("""
                SELECT COUNT(*) FROM cash_handover c JOIN don_thanh_toan o ON o.order_code=c.order_code
                WHERE o.invoice_id=? AND c.received_at IS NULL
                """,Long.class,invoiceId)>0) {
            throw new IllegalStateException("Đơn này đang chờ Đào tạo xác nhận đã nhận tiền.");
        }
        Payment previous = payments.findByReferenceCode(referenceCode).orElse(null);
        if (previous != null) {
            if (!invoiceId.equals(previous.getInvoiceId())
                    || !employeeId.equals(previous.getCollectedBy())
                    || normalized.compareTo(previous.getAmount()) != 0
                    || !method.equals(previous.getMethod()) || !"SUCCESS".equals(previous.getStatus())) {
                throw new IllegalStateException("Reference code was already used for another payment");
            }
            return previous;
        }
        if (counterCourseStatus.filter(status -> !"ACTIVE".equals(status)).isPresent()) {
            throw new IllegalStateException("Khóa học đã ngừng đăng ký.");
        }
        BigDecimal collected = payments.sumSuccessfulPayments(invoiceId);
        BigDecimal updatedTotal = collected.add(normalized);
        if ("PAID".equals(invoice.getStatus()) || invoices.countOtherPaidCourseInvoices(invoiceId)>0) {
            throw new IllegalStateException("Học phí của khóa đã được thanh toán.");
        }
        if (updatedTotal.compareTo(invoice.getTotalDue()) != 0) {
            throw new IllegalStateException("Cần thu đúng toàn bộ số tiền còn phải đóng trên hóa đơn.");
        }
        return saveReceipt(invoice, employeeId, normalized, updatedTotal, method, referenceCode);
    }

    public CounterPayment counterStatus(long code) {
        return sql.query("""
                SELECT o.status,o.checkout_url,o.receiving_account,h.total_due-h.total_paid AS balance
                FROM don_thanh_toan o JOIN hoa_don h ON h.id=o.invoice_id
                WHERE o.order_code=? AND o.provider='COUNTER'
                """,(row,index) -> new CounterPayment(row.getString("status"),row.getBigDecimal("balance"),
                row.getString("receiving_account"),"EC"+code,row.getString("checkout_url")),code).stream().findFirst()
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public CounterPayment counterQr(long code) {
        var ids = sql.queryForList("SELECT invoice_id FROM don_thanh_toan WHERE order_code=? AND provider='COUNTER'",
                String.class,code);
        if (ids.isEmpty()) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
        String invoiceId = ids.getFirst();
        invoices.lockStudentForInvoice(invoiceId);
        var courseStatus = invoices.lockCounterCourseStatus(invoiceId);
        invoices.findLockedById(invoiceId).orElseThrow();
        var current = counterStatus(code);
        if (!"PENDING".equals(current.status())) return current;
        if (courseStatus.filter(status -> !"ACTIVE".equals(status)).isPresent()) {
            throw new IllegalStateException("Khóa học đã ngừng đăng ký.");
        }
        int amount;
        try { amount = current.amount().intValueExact(); }
        catch (ArithmeticException invalid) { throw new IllegalStateException("Số tiền VietQR phải là số nguyên VND hợp lệ."); }
        if (amount<=0) throw new IllegalStateException("Hóa đơn không còn số tiền phải thu.");
        String student=sql.queryForObject("SELECT student_id FROM hoa_don WHERE id=?",String.class,invoiceId);

        var link = sepay.create(code,amount);
        sql.update("""
                UPDATE don_thanh_toan SET checkout_url=?,receiving_account=?,link_id=? WHERE order_code=?
                """,link.checkoutUrl(),link.accountNumber(),link.paymentLinkId(),code);
        return counterStatus(code);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public boolean recordCounterTransfer(long code, String invoiceId, String account, long amount, String reference) {

        invoices.lockStudentForInvoice(invoiceId);
        var courseStatus = invoices.lockCounterCourseStatus(invoiceId);
        var invoice = invoices.findLockedById(invoiceId).orElseThrow();
        var current = counterStatus(code);
        BigDecimal verified = BigDecimal.valueOf(amount);
        // Reconcile the first matching bank event against the staff declaration.
        // Later distinct transfers remain unmatched for overpayment review.
        if (Set.of("PAID_PENDING_ASSIGNMENT","ENROLLED").contains(current.status())
                && account.equals(current.receivingAccount())) {
            var declared=payments.findByReferenceCode("SELF-CONFIRMED-COUNTER-"+code);
            if(declared.isPresent() && invoiceId.equals(declared.get().getInvoiceId())
                    && "SUCCESS".equals(declared.get().getStatus())
                    && verified.compareTo(declared.get().getAmount())==0
                    && sql.queryForObject("SELECT COUNT(*) FROM sepay_su_kien WHERE payment_code=? AND status='PROCESSED'",Long.class,"EC"+code)==0)
                return true;
        }

        if (!"PENDING".equals(current.status()) || !account.equals(current.receivingAccount())
                || courseStatus.filter(status -> !"ACTIVE".equals(status)).isPresent()
                || "PAID".equals(invoice.getStatus()) || invoices.countOtherPaidCourseInvoices(invoiceId)>0) {
            return false;
        }
        BigDecimal total = payments.sumSuccessfulPayments(invoiceId).add(verified);
        if (total.compareTo(invoice.getTotalDue())!=0 || verified.compareTo(current.amount())!=0) return false;
        saveReceipt(invoice,null,verified,total,"BANK_TRANSFER",reference);
        return true;
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public CounterPayment reportCounterTransfer(long code) {
        var payment = counterStatus(code);
        if (!"PENDING".equals(payment.status())) return payment;
        if (payment.qrUrl() == null || payment.receivingAccount() == null)
            throw new IllegalStateException("Đơn chưa có mã VietQR.");
        String invoiceId=sql.queryForObject("SELECT invoice_id FROM don_thanh_toan WHERE order_code=? AND provider='COUNTER'",String.class,code);
        if (!recordCounterTransfer(code,invoiceId,payment.receivingAccount(),payment.amount().longValueExact(),
                "SELF-CONFIRMED-COUNTER-"+code) && "PENDING".equals(counterStatus(code).status()))
            throw new IllegalStateException("Không thể xác nhận đơn này. Hãy kiểm tra hóa đơn.");
        return counterStatus(code);
    }

    public record CounterPayment(String status,BigDecimal amount,String receivingAccount,String paymentCode,String qrUrl) {}

    private Payment saveReceipt(Invoice invoice, String employeeId, BigDecimal amount, BigDecimal total,
            String method, String referenceCode) {
        String invoiceId = invoice.getId();
        Payment payment = new Payment();
        payment.setId(UUID.randomUUID().toString());
        payment.setInvoiceId(invoiceId);
        payment.setCollectedBy(employeeId);
        payment.setAmount(amount);
        payment.setPaidAt(LocalDateTime.now());
        payment.setMethod(method);
        payment.setReferenceCode(referenceCode);
        payment.setStatus("SUCCESS");
        // A unique reference constraint also rejects simultaneous requests on different invoices.
        payments.saveAndFlush(payment);
        invoice.setTotalPaid(total);
        invoice.setStatus("PAID");
        invoices.saveAndFlush(invoice);
        boolean waiting = "PAID".equals(invoice.getStatus()) && invoices.markPaidAwaitingAssignment(invoiceId)>0;
        if (waiting && invoices.markCounterOrderPaid(invoiceId)>0) {
            waiting = !staff.tryCounterPlacement(invoiceId);
        }
        if (waiting) notifications.notifyRole("TRAINING_STAFF","invoice-awaiting-placement:"+invoiceId,"PLACEMENT",
                "Đăng ký khóa học đã thanh toán và đang chờ xếp lớp.","placement");
        String message = "Học phí đã cập nhật cho hóa đơn " + InvoiceCode.format(invoices.findNumberById(invoiceId));
        notifications.notifyStudent(invoice.getStudentId(),
                waiting ? message + ". Đăng ký đang chờ xếp lớp." : message);
        return payment;
    }
}
