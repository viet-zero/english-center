package vn.edu.center.controller;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.center.service.*;

@RestController
public class StudentRequestController {
    private final StudentRequestService requests;
    private final CurrentUserService users;
    private final SePayClient payments;

    public StudentRequestController(StudentRequestService requests, CurrentUserService users, SePayClient payments) {
        this.requests = requests; this.users = users; this.payments = payments;
    }

    @GetMapping("/api/academics/student/requests")
    public List<Map<String, Object>> student(Principal principal) {
        return requests.studentRequests(users.studentId(principal));
    }

    @GetMapping("/api/academics/student/request-enrollments")
    public List<Map<String, Object>> enrollments(Principal principal) {
        return requests.enrollments(users.studentId(principal));
    }

    @GetMapping("/api/academics/student/request-enrollments/{enrollmentId}/classes")
    public List<Map<String,Object>> transferClasses(Principal principal,@PathVariable String enrollmentId) {
        return requests.studentTransferClasses(users.studentId(principal),enrollmentId);
    }

    @GetMapping("/api/academics/student/retention-credits")
    public List<Map<String,Object>> retentionCredits(Principal principal) {
        return requests.retentionCredits(users.studentId(principal));
    }

    @GetMapping("/api/academics/student/retention-credits/{retentionId}/courses")
    public List<Map<String,Object>> resumeCourses(Principal principal,@PathVariable String retentionId) {
        return requests.resumeCourses(retentionId,users.studentId(principal));
    }

    @PostMapping("/api/academics/student/resume-requests")
    public Map<String,String> submitResume(Principal principal,@Valid @RequestBody ResumeSubmission body) {
        return Map.of("id",requests.submitResume(users.studentId(principal),body.retentionId(),body.courseId(),body.reason()));
    }

    @PostMapping("/api/academics/student/requests")
    public Map<String, String> submit(Principal principal, @Valid @RequestBody Submission body) {
        return Map.of("id", requests.submit(users.studentId(principal), body.enrollmentId(), body.kind(), body.reason()));
    }

    @GetMapping("/api/training/student-requests")
    public List<Map<String, Object>> training() { return requests.trainingRequests(); }

    @GetMapping("/api/training/student-requests/{id}/classes")
    public List<Map<String,Object>> resumeClasses(@PathVariable String id) { return requests.resumeClasses(id); }

    @PutMapping("/api/training/student-requests/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void review(Principal principal, @PathVariable String id, @Valid @RequestBody Decision body) {
        requests.review(id, users.employeeId(principal), body.approved(), body.note(), body.targetClassId());
    }

    @GetMapping("/api/payments/student-refunds")
    public Map<String, Object> refunds() {
        return Map.of("demo", payments.isDemo(), "items", requests.refunds());
    }

    @GetMapping("/api/accounting/retention-credits")
    public Map<String,Object> retentionAccounting() { return requests.retentionAccounting(); }

    @PostMapping("/api/payments/student-refunds/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void refund(Principal principal, @PathVariable String id, @Valid @RequestBody Refund body) {
        if (!payments.isDemo()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        requests.refund(id, users.employeeId(principal), body.note(),body.method()==null ? "BANK_TRANSFER" : body.method());
    }

    public record Submission(@NotBlank @Size(max=36) String enrollmentId,
            @NotBlank @Pattern(regexp="CANCEL|HOLD|TRANSFER") String kind,
            @NotBlank @Size(max=1000) String reason) {}
    public record ResumeSubmission(@NotBlank @Size(max=36) String retentionId,
            @NotBlank @Size(max=36) String courseId,@NotBlank @Size(max=1000) String reason) {}
    public record Decision(@NotNull Boolean approved, @NotBlank @Size(max=1000) String note, @Size(max=36) String targetClassId) {}
    public record Refund(@NotBlank @Size(max=1000) String note,
            @Pattern(regexp="CASH|BANK_TRANSFER") String method) {}
}
