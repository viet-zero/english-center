package vn.edu.center.controller;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.center.service.AccountDetailsService.SessionAccount;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final JdbcTemplate sql;


    public AuthController(JdbcTemplate sql) {
        this.sql = sql;
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken csrfToken) {
        return new CsrfResponse(csrfToken.getHeaderName(), csrfToken.getToken());
    }

    @GetMapping("/me")
    public SessionUser me(Authentication authentication) {
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(authority -> authority.substring("ROLE_".length()))
                .sorted()
                .toList();
        var profile = sql.queryForMap("""
                SELECT u.full_name, u.phone, s.student_code, n.employee_code FROM tai_khoan a
                JOIN nguoi_dung u ON u.id=a.user_id LEFT JOIN hoc_vien s ON s.user_id=u.id
                LEFT JOIN nhan_vien n ON n.user_id=u.id WHERE a.username=?
                """, authentication.getName());
        boolean firstLogin = authentication.getPrincipal() instanceof SessionAccount account && account.firstLogin();
        return new SessionUser(authentication.getName(), roles, (String) profile.get("full_name"),
                (String) profile.get("phone"), firstLogin,
                (String) profile.get(roles.contains("STUDENT") ? "student_code" : "employee_code"), null,new vn.edu.center.service.DemoScopeService(sql).actorDataset());
    }

    public record CsrfResponse(String headerName, String token) {}
    public record SessionUser(String username, List<String> roles, String fullName, String phone, boolean mustChangePassword, String userCode, String avatarUrl, String demoDatasetId) {}
}
