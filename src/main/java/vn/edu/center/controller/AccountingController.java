package vn.edu.center.controller;

import java.time.LocalDate;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import vn.edu.center.service.*;

@RestController
@RequestMapping("/api/accounting")
public class AccountingController {
    private final AccountingService accounting;
    private final ReceiptPdf receipts;
    private final PaymentService payments;
    public AccountingController(AccountingService accounting,ReceiptPdf receipts,PaymentService payments) {
        this.accounting=accounting;
        this.receipts=receipts;
        this.payments=payments;
    }
    @GetMapping("/counter-payments/{code}")
    public PaymentService.CounterPayment counterStatus(@PathVariable long code) { return payments.counterStatus(code); }

    @PostMapping("/counter-payments/{code}/qr")
    public PaymentService.CounterPayment counterQr(@PathVariable long code) { return payments.counterQr(code); }

    @GetMapping("/tuition/yearly-summary")
    public Map<String,Object> collections(@RequestParam(required=false) Integer year, @RequestParam(defaultValue="1") int page) {
        return accounting.collections(year == null ? LocalDate.now().getYear() : year, page);
    }

    @GetMapping("/revenue")
    public Map<String,Object> report(@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to) {
        return accounting.revenue(from,to);
    }
    @GetMapping("/revenue/transactions")
    public Map<String,Object> transactions(@RequestParam LocalDate from, @RequestParam LocalDate to,
            @RequestParam(defaultValue="") String q, @RequestParam(defaultValue="1") int page) {
        return accounting.revenueTransactions(from,to,q,page);
    }
    @GetMapping("/revenue/invoices/{id}")
    public Map<String,Object> invoice(@PathVariable String id) {
        return accounting.reportInvoice(id);
    }
    @GetMapping("/invoices/search")
    public Map<String,Object> searchInvoices(@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="1") int page,
            @RequestParam(required=false) java.time.LocalDate from, @RequestParam(required=false) java.time.LocalDate to,
            @RequestParam(defaultValue="") String status) {
        return accounting.searchInvoices(q,page,from,to,status);
    }
    @GetMapping("/invoices/classes")
    public java.util.List<Map<String,Object>> invoiceClasses(@RequestParam String q) {
        return accounting.searchInvoiceClasses(q);
    }
    @GetMapping("/invoices/classes/{classId}")
    public Map<String,Object> classInvoices(@PathVariable String classId) {
        return accounting.classInvoices(classId);
    }
    @GetMapping("/invoices/lookup")
    public Map<String,Object> lookupInvoice(@RequestParam String code) {
        return accounting.receiptDetails(code.strip());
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
        var invoice = accounting.receiptDetails(id);
        if (invoice.get("paidAt") == null) throw new IllegalStateException("Hóa đơn chưa có giao dịch để in biên lai.");
        return invoice;
    }


}
