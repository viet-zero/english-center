package vn.edu.center.controller;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.util.Map;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import vn.edu.center.service.*;

@RestController
@RequestMapping("/api/accounting")
public class CashShiftController {
    private final CashShiftService shifts;
    private final CurrentUserService users;
    private final ReceiptPdf receipts;
    private final PaymentService payments;
    public CashShiftController(CashShiftService shifts,CurrentUserService users,ReceiptPdf receipts,PaymentService payments) {
        this.shifts=shifts;
        this.users=users;
        this.receipts=receipts;
        this.payments=payments;
    }
    @GetMapping("/counter-payments/{code}")
    public PaymentService.CounterPayment counterStatus(@PathVariable long code) { return payments.counterStatus(code); }

    @PostMapping("/counter-payments/{code}/qr")
    public PaymentService.CounterPayment counterQr(@PathVariable long code) { return payments.counterQr(code); }

    @GetMapping("/tuition/yearly-summary")
    public Map<String,Object> collections(@RequestParam(required=false) Integer year, @RequestParam(defaultValue="1") int page) {
        return shifts.collections(year == null ? LocalDate.now().getYear() : year, page);
    }

    @GetMapping("/shifts")
    public Map<String,Object> list(Principal principal) { return shifts.shifts(users.employeeId(principal)); }
    @GetMapping("/shifts/current-status")
    public Map<String,Boolean> currentStatus(Principal principal) {
        return Map.of("has_active_shift",shifts.hasActiveShift(users.employeeId(principal)));
    }
    @PostMapping("/shifts")
    public Map<String,Object> open(Principal principal,@Valid @RequestBody Open body) {
        return shifts.open(users.employeeId(principal),body.id(),body.openingCash());
    }
    @PostMapping("/shifts/{id}/close")
    public Map<String,Object> close(Principal principal,@PathVariable String id,@Valid @RequestBody Close body) {
        return shifts.close(users.employeeId(principal),id,body.actualCash(),body.note());
    }
    @GetMapping("/revenue")
    public Map<String,Object> report(@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to) {
        return shifts.revenue(from,to);
    }
    @GetMapping("/revenue/transactions")
    public Map<String,Object> transactions(@RequestParam LocalDate from, @RequestParam LocalDate to,
            @RequestParam(defaultValue="") String q, @RequestParam(defaultValue="1") int page) {
        return shifts.revenueTransactions(from,to,q,page);
    }
    @GetMapping("/revenue/invoices/{id}")
    public Map<String,Object> invoice(@PathVariable String id) {
        return shifts.reportInvoice(id);
    }
    @GetMapping("/invoices/search")
    public Map<String,Object> searchInvoices(@RequestParam String q,@RequestParam(defaultValue="1") int page) {
        return shifts.searchInvoices(q,page);
    }
    @GetMapping("/invoices/classes")
    public java.util.List<Map<String,Object>> invoiceClasses(@RequestParam String q) {
        return shifts.searchInvoiceClasses(q);
    }
    @GetMapping("/invoices/classes/{classId}")
    public Map<String,Object> classInvoices(@PathVariable String classId) {
        return shifts.classInvoices(classId);
    }
    @GetMapping("/invoices/lookup")
    public Map<String,Object> lookupInvoice(@RequestParam String code) {
        return shifts.receiptDetails(code.strip());
    }
    @GetMapping(value="/invoices/{id}/receipt", produces="application/pdf")
    public org.springframework.http.ResponseEntity<byte[]> receipt(@PathVariable String id) {
        var invoice = paidInvoice(id);
        return org.springframework.http.ResponseEntity.ok()
                .header("X-Frame-Options","SAMEORIGIN")
                .header("Content-Disposition","inline; filename=receipt-HD"+invoice.get("invoiceNumber")+".pdf")
                .body(receipts.create(invoice));
    }
    @GetMapping(value="/invoices/{id}/receipt-preview", produces="image/png")
    public org.springframework.http.ResponseEntity<byte[]> preview(@PathVariable String id) {
        return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                .body(receipts.preview(paidInvoice(id)));
    }

    private Map<String,Object> paidInvoice(String id) {
        var invoice = shifts.receiptDetails(id);
        if (invoice.get("paidAt") == null) throw new IllegalStateException("Hóa đơn chưa có giao dịch để in biên lai.");
        return invoice;
    }

    public record Open(@NotBlank @Pattern(regexp="[0-9a-fA-F-]{36}") String id,
            @NotNull @DecimalMin("0") @Digits(integer=13,fraction=2) BigDecimal openingCash) {}
    public record Close(@NotNull @DecimalMin("0") @Digits(integer=13,fraction=2) BigDecimal actualCash,
            @Size(max=1000) String note) {}
}
