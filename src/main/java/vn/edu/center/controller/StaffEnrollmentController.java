package vn.edu.center.controller;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import vn.edu.center.service.StaffEnrollmentService;
import vn.edu.center.service.StaffEnrollmentService.Placement;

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

    @GetMapping("/api/training/registrations/placement-overview")
    public Map<String,Object> placementOverview() { return staff.placementOverview(); }

    @PutMapping("/api/training/registrations/{id}/placement-preference")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updatePreference(@PathVariable String id,@jakarta.validation.Valid @RequestBody PlacementPreference body) {
        staff.updatePlacementPreference(id,body.shift(),body.days(),body.entranceScore());
    }

    public record PlacementPreference(
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp="MORNING|AFTERNOON|EVENING") String shift,
            @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Size(max=7)
            java.util.Set<@jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Min(2)
                @jakarta.validation.constraints.Max(8) Integer> days,
            @jakarta.validation.constraints.Digits(integer=3,fraction=2) java.math.BigDecimal entranceScore) {}

    @GetMapping("/api/training/registrations/placement-queue")
    public List<Map<String,Object>> placementQueue(@RequestParam String courseId,
            @RequestParam(required=false) String classId) {
        return staff.placementQueue(courseId,classId);
    }

    @GetMapping("/api/training/registrations/placement-exclusions")
    public List<Map<String,Object>> placementExclusions(@RequestParam String courseId,@RequestParam String classId) {
        return staff.placementExclusions(courseId,classId);
    }

    @GetMapping("/api/training/registrations/placement-roster")
    public List<Map<String,Object>> placementRoster(@RequestParam String classId) {
        return staff.placementRoster(classId);
    }

    @GetMapping("/api/training/registrations/placement-history")
    public List<Map<String,Object>> placementHistory(@RequestParam String classId,
            @RequestParam(required=false) Long beforeId) {
        return staff.placementHistory(classId,beforeId);
    }

    @GetMapping("/api/training/registrations/open-classes")
    public List<Map<String,Object>> openClasses(@RequestParam String courseId,
            @RequestParam(defaultValue="false") boolean includeFull) { return staff.openClasses(courseId,includeFull); }

    @PostMapping("/api/training/registrations/schedule-check")
    public vn.edu.center.service.EnrollmentService.ScheduleCheck scheduleCheck(
            @jakarta.validation.Valid @RequestBody RegistrationSchedule body) {
        return staff.checkSchedule(body.studentId(),body.courseId(),body.preferredShift(),body.preferredDays());
    }

    public record RegistrationSchedule(
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=36) String studentId,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=36) String courseId,
            @jakarta.validation.constraints.NotBlank
            @jakarta.validation.constraints.Pattern(regexp="MORNING|AFTERNOON|EVENING") String preferredShift,
            @jakarta.validation.constraints.NotEmpty @jakarta.validation.constraints.Size(max=7)
            java.util.Set<@jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Min(2)
                @jakarta.validation.constraints.Max(8) Integer> preferredDays) {}

    @PostMapping("/api/training/registrations/counter")
    @org.springframework.transaction.annotation.Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Object counter(java.security.Principal principal, @jakarta.validation.Valid @RequestBody CounterRegistration body) {
        String employee = users.employeeId(principal);
        var days = body.preferredDays();
        Integer sessions = body.preferredSessions();
        days = vn.edu.center.service.StudySchedule.requirePreferredDays(days);
        sessions = days.size();
        staff.validateRequestedEntrance(body.courseId(),body.classId(),body.entranceScore());
        boolean bankTransfer = "BANK_TRANSFER".equals(body.method());
        var order = staff.openCounter(body.studentId(),body.courseId(),body.classId(),body.preferredShift(),sessions,employee,bankTransfer && body.autoPlace(),days,"CASH".equals(body.method()),body.couponCode());
        if ((days != null && !days.isEmpty()) || bankTransfer) {
            staff.requireOwnCounter(order.orderCode(), employee);
        }
        staff.validateOrderEntrance(body.studentId(),body.entranceScore(),order.orderCode());
        if (days != null && !days.isEmpty()) staff.savePreferredDays(order.invoiceId(), days);
        if (body.preferenceNote()!=null && !body.preferenceNote().isBlank()) {
            staff.requireOwnCounter(order.orderCode(),employee);
            staff.savePreferenceNote(order.invoiceId(),body.preferenceNote());
        }
        if (body.entranceScore()!=null) {
            staff.requireOwnCounter(order.orderCode(),employee);
            staff.saveEntranceScore(body.studentId(),body.entranceScore(),order.orderCode());
        }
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
        return payments.reportCounterTransfer(code);
    }

    public record CounterRegistration(@jakarta.validation.constraints.NotBlank String studentId,
            @jakarta.validation.constraints.Size(max=36) String courseId,
            @jakarta.validation.constraints.Size(max=30)
            @jakarta.validation.constraints.Pattern(regexp="^$|[A-Za-z0-9_-]{3,30}") String couponCode,
            @jakarta.validation.constraints.Size(max=36) String classId,
            @jakarta.validation.constraints.NotBlank
            @jakarta.validation.constraints.Pattern(regexp="MORNING|AFTERNOON|EVENING") String preferredShift,
            @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(7) Integer preferredSessions, boolean autoPlace,
            @jakarta.validation.constraints.NotEmpty @jakarta.validation.constraints.Size(max=7)
            java.util.Set<@jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Min(2) @jakarta.validation.constraints.Max(8) Integer> preferredDays,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp="CASH|BANK_TRANSFER") String method,
            @jakarta.validation.constraints.Size(max=500) String preferenceNote,
            @jakarta.validation.constraints.DecimalMin("0") @jakarta.validation.constraints.DecimalMax("990")
            @jakarta.validation.constraints.Digits(integer=3,fraction=2) java.math.BigDecimal entranceScore) {}

    @GetMapping("/api/training/registrations/{id}/classes")
    public List<Map<String, Object>> classes(@PathVariable String id) {
        return staff.classes(id);
    }

    @PostMapping("/api/training/registrations/{id}/assign")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void assign(java.security.Principal principal,@PathVariable String id, @RequestBody Assignment body) {
        staff.place(id, body.expectedClassId(), body.targetClassId(),users.employeeId(principal));
    }

    @PostMapping("/api/training/registrations/assign-batch")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void batch(java.security.Principal principal,@jakarta.validation.Valid @RequestBody BatchPlacement body) {
        staff.placeBatch(body.targetClassId(),body.items(),users.employeeId(principal));
    }

    @PostMapping("/api/training/registrations/{id}/unassign")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void unassign(java.security.Principal principal,@PathVariable String id,
            @jakarta.validation.Valid @RequestBody Unassign body) {
        staff.unassign(id,body.expectedClassId(),users.employeeId(principal));
    }

    public record BatchPlacement(@jakarta.validation.constraints.NotBlank String targetClassId,
            @jakarta.validation.constraints.NotEmpty @jakarta.validation.constraints.Size(max=50)
            List<@jakarta.validation.constraints.NotNull @jakarta.validation.Valid Placement> items) {}
    public record Unassign(@jakarta.validation.constraints.NotBlank String expectedClassId) {}

    public record Assignment(String expectedClassId, String targetClassId) {}
}
