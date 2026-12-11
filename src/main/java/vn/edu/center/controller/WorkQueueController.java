package vn.edu.center.controller;

import java.security.Principal;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import vn.edu.center.service.CurrentUserService;
import vn.edu.center.service.WorkQueueService;

@RestController
@RequestMapping("/api/work-queue")
public class WorkQueueController {
    private static final java.util.Set<String> ROLES=java.util.Set.of("STUDENT","TEACHER","TRAINING_STAFF","ACCOUNTANT","ADMIN");
    private final CurrentUserService users;
    private final WorkQueueService queues;
    public WorkQueueController(CurrentUserService users,WorkQueueService queues) { this.users=users;this.queues=queues; }

    @GetMapping("/counts")
    public Map<String,Long> counts(Principal principal,Authentication authentication,@RequestParam String role) {
        if(!ROLES.contains(role) || authentication==null || authentication.getAuthorities().stream()
                .noneMatch(authority->("ROLE_"+role).equals(authority.getAuthority()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if("STUDENT".equals(role)) return queues.counts(role,users.studentId(principal),null);
        return queues.counts(role,null,users.employeeId(principal));
    }
}
