package vn.edu.center.controller;

import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vn.edu.center.service.CurrentUserService;
import vn.edu.center.service.NotificationService;

@RestController
@RequestMapping("/api/notifications")
public class PortalNotificationController {
    private final NotificationService notifications;
    private final CurrentUserService users;

    public PortalNotificationController(NotificationService notifications,CurrentUserService users) {
        this.notifications=notifications;
        this.users=users;
    }

    @GetMapping
    public NotificationService.PortalInbox inbox(Principal principal,Authentication authentication,
            @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="8") int size) {
        String student=hasRole(authentication,"STUDENT") ? users.studentId(principal) : null;
        return notifications.portalInbox(users.userId(principal),student,page,size);
    }

    @PutMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(Principal principal,Authentication authentication,@PathVariable String id) {
        String student=hasRole(authentication,"STUDENT") ? users.studentId(principal) : null;
        notifications.markPortalRead(users.userId(principal),student,id);
    }

    @PutMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead(Principal principal,Authentication authentication) {
        String student=hasRole(authentication,"STUDENT") ? users.studentId(principal) : null;
        notifications.markAllPortalRead(users.userId(principal),student);
    }

    private static boolean hasRole(Authentication authentication,String role) {
        return authentication!=null && authentication.getAuthorities().stream()
                .anyMatch(authority->("ROLE_"+role).equals(authority.getAuthority()));
    }
}
