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

    @GetMapping("/api/training/registrations")
    public List<Map<String, Object>> registrations(@RequestParam(required = false) String studentId,
            @RequestParam(required = false) String courseId,
            @RequestParam(defaultValue = "1") int page) {
        return staff.registrations(studentId, courseId, page);
    }

    @PostMapping("/api/training/registrations/counter")
    public Object counter(java.security.Principal principal, @jakarta.validation.Valid @RequestBody CounterRegistration body) {
        return staff.openCounter(body.studentId(),body.classId(),body.preferredShift(),users.employeeId(principal));
    }

    public record CounterRegistration(@jakarta.validation.constraints.NotBlank String studentId,
            @jakarta.validation.constraints.NotBlank String classId,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp="MORNING|AFTERNOON|EVENING") String preferredShift) {}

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
