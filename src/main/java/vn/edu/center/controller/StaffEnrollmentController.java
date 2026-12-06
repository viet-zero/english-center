package vn.edu.center.controller;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import vn.edu.center.service.StaffEnrollmentService;

@RestController
public class StaffEnrollmentController {
    private final StaffEnrollmentService staff;
    private final vn.edu.center.service.CurrentUserService users;

    public StaffEnrollmentController(StaffEnrollmentService staff, vn.edu.center.service.CurrentUserService users) {
        this.staff = staff;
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

    @GetMapping("/api/training/registrations")
    public List<Map<String, Object>> registrations(@RequestParam(required = false) String studentId,
            @RequestParam(required = false) String courseId,
            @RequestParam(defaultValue = "1") int page) {
        return staff.registrations(studentId, courseId, page);
    }

    @GetMapping("/api/training/registrations/open-classes")
    public List<Map<String,Object>> openClasses(@RequestParam String courseId) { return staff.openClasses(courseId); }

    @PostMapping("/api/training/registrations/counter")
    public Object counter(java.security.Principal principal, @jakarta.validation.Valid @RequestBody CounterRegistration body) {
        return staff.openCounter(body.studentId(),body.courseId(),body.classId(),body.preferredShift(),body.preferredSessions(),users.employeeId(principal),body.autoPlace());
    }

    public record CounterRegistration(@jakarta.validation.constraints.NotBlank String studentId,
            @jakarta.validation.constraints.Size(max=36) String courseId,
            @jakarta.validation.constraints.Size(max=36) String classId,
            @jakarta.validation.constraints.Pattern(regexp="MORNING|AFTERNOON|EVENING") String preferredShift,
            @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(7) Integer preferredSessions, boolean autoPlace) {}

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
