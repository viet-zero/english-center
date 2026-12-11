package vn.edu.center.controller;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.HtmlUtils;
import vn.edu.center.service.*;

@RestController
public class CompletionController {
    private final CompletionService completion;
    private final CurrentUserService users;

    public CompletionController(CompletionService completion, CurrentUserService users) {
        this.completion=completion;
        this.users=users;
    }

    @GetMapping("/api/training/completion/classes")
    public List<Map<String,Object>> classes() { return completion.classes(null); }

    @GetMapping("/api/training/completion/classes/{id}")
    public Map<String,Object> preview(@PathVariable String id) { return completion.preview(id,null); }

    @GetMapping("/api/academics/teacher/completion/classes")
    public List<Map<String,Object>> teacherClasses(Principal principal) {
        return completion.classes(users.employeeId(principal));
    }

    @GetMapping("/api/academics/teacher/completion/classes/{id}")
    public Map<String,Object> teacherPreview(Principal principal,@PathVariable String id) {
        return completion.preview(id,users.employeeId(principal));
    }

    @PutMapping("/api/training/completion/classes/{id}/policy")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void policy(@PathVariable String id,@Valid @RequestBody Policy body) {
        completion.policy(id,body.passScore(),body.minimumAttendance(),body.weights());
    }

    @PostMapping("/api/academics/teacher/completion/classes/{id}/submit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void submit(Principal principal,@PathVariable String id) { completion.submitGrades(id,users.employeeId(principal)); }

    @PostMapping("/api/training/completion/classes/{id}/review")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void review(Principal principal,@PathVariable String id) { completion.reviewGrades(id,users.employeeId(principal)); }

    @PostMapping("/api/training/completion/classes/{id}/finalize")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void finalizeClass(Principal principal,@PathVariable String id) {
        completion.finalizeClass(id,users.employeeId(principal));
    }

    @PostMapping("/api/training/completion/classes/{id}/finalize-test")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void finalizeTest(Principal principal,@PathVariable String id) { completion.finalizeClassTest(id,users.employeeId(principal)); }

    @PostMapping("/api/training/completion/classes/{id}/certificates/{enrollment}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void issue(Principal principal,@PathVariable String id,@PathVariable String enrollment) {
        completion.issue(id,enrollment,users.employeeId(principal));
    }

    @GetMapping("/api/academics/student/completion")
    public List<Map<String,Object>> results(Principal principal) { return completion.results(users.studentId(principal)); }

    @GetMapping("/api/academics/student/class-history")
    public List<Map<String,Object>> classHistory(Principal principal) {
        return completion.classHistory(users.studentId(principal));
    }

    @GetMapping("/api/academics/student/certificates")
    public List<Map<String,Object>> certificates(Principal principal) { return completion.certificates(users.studentId(principal)); }

    @GetMapping(value="/api/academics/student/certificates/{id}/pdf",produces=MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(Principal principal,@PathVariable String id,@RequestParam(defaultValue="false") boolean preview) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,(preview ? "inline" : "attachment")+"; filename=certificate.pdf")
                .body(completion.download(users.studentId(principal),id));
    }

    @PostMapping("/api/training/completion/classes/{id}/issue-eligible")
    public Map<String,Integer> issueEligible(Principal p,@PathVariable String id) {return Map.of("issued",completion.issueEligible(id,users.employeeId(p)));}
    @GetMapping("/api/training/certificates")
    public List<Map<String,Object>> issued(@RequestParam(defaultValue="") String code) {return completion.issued(code.strip());}
    @GetMapping(value="/api/training/certificates/{id}/pdf",produces=MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> trainingPdf(@PathVariable String id) {return ResponseEntity.ok().cacheControl(CacheControl.noStore())
        .header(HttpHeaders.CONTENT_DISPOSITION,"inline; filename=certificate.pdf").body(completion.trainingPdf(id));}
    @GetMapping("/api/academics/student/official-exams")
    public List<Map<String,Object>> officialExams(Principal p) {return completion.studentExams(users.studentId(p));}

    public record Policy(@NotNull @DecimalMin("0") @DecimalMax("10") @Digits(integer=2,fraction=2) BigDecimal passScore,
            @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer=3,fraction=2) BigDecimal minimumAttendance,
            @NotNull @Size(max=200) Map<@NotBlank String,@NotNull @DecimalMin("0.01") @DecimalMax("9999.99") @Digits(integer=4,fraction=2) BigDecimal> weights) {}
}
