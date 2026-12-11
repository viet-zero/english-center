package vn.edu.center.controller;

import java.security.Principal;
import org.springframework.web.bind.annotation.*;
import vn.edu.center.service.CompletionTestModeService;
import vn.edu.center.service.CurrentUserService;

@RestController
@RequestMapping("/api/admin/completion-test-mode")
public class CompletionTestModeController {
    private final CompletionTestModeService mode;
    private final CurrentUserService users;

    public CompletionTestModeController(CompletionTestModeService mode, CurrentUserService users) {
        this.mode = mode;
        this.users = users;
    }

    @GetMapping
    public Status get() { return new Status(mode.available(), mode.enabled()); }

    @PutMapping
    public Status update(Principal principal, @RequestBody Status body) {
        mode.setEnabled(body.enabled(), users.employeeId(principal));
        return new Status(mode.available(), mode.enabled());
    }

    public record Status(boolean available, boolean enabled) {}
}
