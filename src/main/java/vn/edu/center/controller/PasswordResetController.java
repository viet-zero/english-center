package vn.edu.center.controller;

import java.security.Principal;
import java.util.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import vn.edu.center.service.PasswordResetService;

@RestController
public class PasswordResetController {
    private final PasswordResetService resets;
    public PasswordResetController(PasswordResetService resets) { this.resets=resets; }

    @PostMapping("/api/auth/password/forgot")
    public Map<String,String> forgot(@Valid @RequestBody Forgot body) {
        String username=resets.forgot(body.username());
        return Map.of("message",PasswordResetService.MESSAGE,"username",username);
    }

    @PostMapping("/api/auth/password/reset")
    public PasswordResetService.ResetIdentity reset(Principal principal,HttpServletRequest http,@Valid @RequestBody Reset body) {
        var identity=resets.reset(body.token(),body.newPassword(),body.confirmPassword(),body.username());
        if (principal!=null && identity.username().equals(principal.getName())) {
            var session=http.getSession(false);
            if (session!=null) session.invalidate();
            SecurityContextHolder.clearContext();
        }
        return identity;
    }

    public record Forgot(@NotBlank @Size(max=100) String username) {}
    @ExceptionHandler(PasswordResetService.RecoveryInputException.class)
    public org.springframework.http.ResponseEntity<org.springframework.http.ProblemDetail> recoveryInput(PasswordResetService.RecoveryInputException error) {
        return org.springframework.http.ResponseEntity.badRequest().body(org.springframework.http.ProblemDetail.forStatusAndDetail(
                org.springframework.http.HttpStatus.BAD_REQUEST,error.getMessage()));
    }

    public record Reset(@NotBlank @jakarta.validation.constraints.Pattern(regexp="[A-Za-z0-9_-]{43}") String token,
            @NotBlank @Size(min=8,max=72) String newPassword,
            @NotBlank @Size(max=72) String confirmPassword, @Size(max=100) String username) {
        public Reset(String token,String newPassword,String confirmPassword){this(token,newPassword,confirmPassword,null);}
        @Override public String toString() { return "Reset[redacted]"; }
    }
}
