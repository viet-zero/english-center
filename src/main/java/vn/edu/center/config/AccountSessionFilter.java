package vn.edu.center.config;

import java.io.IOException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.edu.center.service.AccountDetailsService;
import vn.edu.center.service.AccountDetailsService.SessionAccount;

public class AccountSessionFilter extends OncePerRequestFilter {
    private final AccountDetailsService accounts;

    public AccountSessionFilter(AccountDetailsService accounts) {
        this.accounts = accounts;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && !(authentication instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)
                && !(authentication.getPrincipal() instanceof SessionAccount)) {
            expire(request, response, chain);
            return;
        }
        if (authentication != null && authentication.getPrincipal() instanceof SessionAccount previous) {
            try {
                var current = (SessionAccount) accounts.loadUserByUsername(previous.getUsername());
                if (!current.isEnabled() || current.version() != previous.version()) {
                    expire(request, response, chain);
                    return;
                }
                if (current.firstLogin() && request.getServletPath().startsWith("/api/") && !allowsFirstLogin(request)) {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    return;
                }
            } catch (UsernameNotFoundException missing) {
                expire(request, response, chain);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private boolean allowsFirstLogin(HttpServletRequest request) {
        String path = request.getServletPath();
        return switch (request.getMethod()) {
            case "GET" -> path.equals("/api/auth/me") || path.equals("/api/auth/csrf");
            case "PUT" -> path.equals("/api/auth/password");
            case "POST" -> path.equals("/api/auth/logout") || path.equals("/api/auth/password/forgot")
                    || path.equals("/api/auth/password/reset");
            default -> false;
        };
    }

    private void expire(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var session = request.getSession(false);
        if (session != null) session.invalidate();
        SecurityContextHolder.clearContext();
        if (java.util.Set.of("/api/auth/csrf","/api/auth/password/forgot","/api/auth/password/reset").contains(request.getServletPath())) {
            chain.doFilter(request,response);
        } else {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        }
    }
}
