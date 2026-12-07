package vn.edu.center.controller;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.center.service.StaffEnrollmentService;

@RestController
public class StaffEnrollmentController {
    private final StaffEnrollmentService staff;
    private final vn.edu.center.service.PaymentService payments;
    private final vn.edu.center.service.CurrentUserService users;

    public StaffEnrollmentController(StaffEnrollmentService staff, vn.edu.center.service.CurrentUserService users, vn.edu.center.service.PaymentService payments) {
        this.staff = staff;
        this.payments = payments;
        this.users = users;
    }

    @GetMapping("/api/staff/search")
    public Map<String,Object> search(@RequestParam String q) { return staff.search(q); }

    @GetMapping("/api/staff/students")
    public List<Map<String, Object>> students(@RequestParam String q) {
        return staff.students(q);
    }

    @GetMapping("/api/training/registrations/counts")
    public List<Map<String, Object>> counts() { return staff.placementCounts(); }

    @GetMapping("/api/training/registrations/shift-summary")
    public List<Map<String, Object>> shiftSummary(@RequestParam String courseId) {
        return staff.shiftSummary(courseId);
    }

    @GetMapping("/api/training/registrations/student")
    public Map<String,Object> studentRegistrations(@RequestParam String studentId) {
        return staff.studentRegistrations(studentId);
    }

    @GetMapping("/api/training/registrations/paid-courses")
    public vn.edu.center.service.EnrollmentService.OrderPage paidCourses(
            @RequestParam String studentId, @RequestParam(defaultValue = "1") int page) {
        return staff.paidCourses(studentId, page);
    }

    @GetMapping("/api/training/registrations")
    public List<Map<String, Object>> registrations(@RequestParam(required = false) String studentId,
            @RequestParam(required = false) String courseId,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "false") boolean includeAssigned) {
        return staff.registrations(studentId, courseId, page, includeAssigned);
    }

    @GetMapping("/api/training/registrations/open-classes")
    public List<Map<String,Object>> openClasses(@RequestParam String courseId) { return staff.openClasses(courseId); }

    @PostMapping("/api/training/registrations/counter")
    @org.springframework.transaction.annotation.Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Object counter(java.security.Principal principal, @jakarta.validation.Valid @RequestBody CounterRegistration body) {
        String employee = users.employeeId(principal);
        var days = body.preferredDays();
        Integer sessions = body.preferredSessions();
        if (days != null && !days.isEmpty()) sessions = days.size();
        boolean bankTransfer = "BANK_TRANSFER".equals(body.method());
        var order = staff.openCounter(body.studentId(),body.courseId(),body.classId(),body.preferredShift(),sessions,employee,bankTransfer && body.autoPlace());
        if ((days != null && !days.isEmpty()) || bankTransfer) {
            staff.requireOwnCounter(order.orderCode(), employee);
        }
        if (days != null && !days.isEmpty()) staff.savePreferredDays(order.invoiceId(), days);
        if (!bankTransfer) return order;
        var qr = payments.counterQr(order.orderCode());
        if ("PENDING".equals(qr.status()) && qr.qrUrl() == null) {
            throw new IllegalStateException("Chưa có QR chuyển khoản tại quầy. Kiểm tra cấu hình SePay.");
        }
        return Map.of("orderCode", order.orderCode(), "payment", qr);
    }

    @GetMapping("/api/training/registrations/counter/{code}")
    public vn.edu.center.service.PaymentService.CounterPayment counterStatus(java.security.Principal principal,
            @PathVariable long code) {
        staff.requireOwnCounter(code, users.employeeId(principal));
        return payments.counterStatus(code);
    }

    @PostMapping("/api/training/registrations/counter/{code}/report-transfer")
    public vn.edu.center.service.PaymentService.CounterPayment reportTransfer(java.security.Principal principal,
            @PathVariable long code) {
        staff.requireOwnCounter(code, users.employeeId(principal));
        return payments.reportCounterTransfer(code, staff.allowsSelfConfirmation());
    }

    public record CounterRegistration(@jakarta.validation.constraints.NotBlank String studentId,
            @jakarta.validation.constraints.Size(max=36) String courseId,
            @jakarta.validation.constraints.Size(max=36) String classId,
            @jakarta.validation.constraints.Pattern(regexp="MORNING|AFTERNOON|EVENING") String preferredShift,
            @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(7) Integer preferredSessions, boolean autoPlace,
            @jakarta.validation.constraints.Size(max=7) java.util.Set<@jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Min(2) @jakarta.validation.constraints.Max(8) Integer> preferredDays,
            @jakarta.validation.constraints.Pattern(regexp="CASH|BANK_TRANSFER") String method) {}

    @GetMapping("/api/training/registrations/{id}/classes")
    public List<Map<String, Object>> classes(@PathVariable String id) {
        return staff.classes(id);
    }

    @PostMapping("/api/training/registrations/{id}/assign")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void assign(@PathVariable String id, @RequestBody Assignment body) {
        staff.assign(id, body.expectedClassId(), body.targetClassId());
    }

    public record Assignment(String expectedClassId, String targetClassId) {}
}
