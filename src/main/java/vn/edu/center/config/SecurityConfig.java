package vn.edu.center.config;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, vn.edu.center.service.AccountDetailsService accounts, vn.edu.center.service.LoginAttemptService attempts, vn.edu.center.service.DemoScopeService demoScope) throws Exception {
        http.userDetailsService(accounts);
        http.csrf(csrf -> csrf.ignoringRequestMatchers("/api/payments/sepay/webhook"));
        http.authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.GET, "/", "/index.html", "/favicon.ico",
                        "/api/auth/csrf").permitAll()
                .requestMatchers(HttpMethod.GET, "/assets/**", "/courses/**", "/course-cover.jpg",
                        "/red-english-logo.png").permitAll()
                .requestMatchers(HttpMethod.GET, vn.edu.center.controller.FrontendController.ROUTES).permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/password/forgot", "/api/auth/password/reset").permitAll()
                .requestMatchers("/api/admin/work-schedule", "/api/admin/work-schedule/**").hasRole("ADMIN")
                .requestMatchers("/api/admin/completion-test-mode", "/api/admin/demo", "/api/admin/demo/**",
                        "/api/training/completion/classes/*/finalize-test").denyAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/auth/password").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/admin/catalog/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/accounting/revenue", "/api/accounting/revenue/**").hasAnyRole("ACCOUNTANT", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/accounting/retention-credits").hasRole("ACCOUNTANT")
                .requestMatchers("/api/accounting/**").hasRole("ACCOUNTANT")
                .requestMatchers(HttpMethod.GET, "/api/staff/students", "/api/staff/search").hasAnyRole("TRAINING_STAFF", "ACCOUNTANT")
                .requestMatchers("/api/training/registrations", "/api/training/registrations/**").hasRole("TRAINING_STAFF")
                .requestMatchers("/api/admin/discounts", "/api/admin/discounts/**").hasRole("ADMIN")
                .requestMatchers("/api/admin/accounts", "/api/admin/accounts/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/users/students", "/api/v1/students/quick-create").hasRole("TRAINING_STAFF")
                .requestMatchers(HttpMethod.POST, "/api/users/employees").hasRole("ADMIN")
                .requestMatchers("/api/notifications/**", "/api/work-queue/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/payments/sepay/webhook").permitAll()
                .requestMatchers("/api/payments/reviews", "/api/payments/reviews/**", "/api/payments/sepay/unmatched",
                        "/api/payments/payos/reviews", "/api/payments/payos/reviews/**").hasRole("ACCOUNTANT")
                .requestMatchers("/api/payments/student-refunds", "/api/payments/student-refunds/**").hasRole("ACCOUNTANT")
                .requestMatchers(HttpMethod.POST, "/api/academics/student/requests").hasRole("STUDENT")
                .requestMatchers(HttpMethod.POST, "/api/academics/student/resume-requests").hasRole("STUDENT")
                .requestMatchers("/api/enrollments", "/api/enrollments/**").hasRole("STUDENT")
                .requestMatchers(HttpMethod.POST, "/api/invoices/*/payments").hasRole("ACCOUNTANT")
                .requestMatchers(HttpMethod.GET, "/api/invoices", "/api/invoices/**").hasRole("STUDENT")
                .requestMatchers(HttpMethod.GET, "/api/catalog/**").hasRole("STUDENT")
                .requestMatchers(HttpMethod.GET, "/api/training/courses").hasAnyRole("TRAINING_STAFF", "ADMIN")
                .requestMatchers("/api/training/**").hasRole("TRAINING_STAFF")
                .requestMatchers("/api/academics/teacher/**").hasRole("TEACHER")
                .requestMatchers(HttpMethod.PUT, "/api/academics/student/classes/*/assignments/*/submission").hasRole("STUDENT")
                .requestMatchers(HttpMethod.GET, "/api/academics/student/**").hasRole("STUDENT")
                .requestMatchers(HttpMethod.PUT, "/api/academics/student/mock-exams/*").hasRole("STUDENT")
                .requestMatchers(HttpMethod.PUT, "/api/academics/student/notifications/*/read").hasRole("STUDENT")
                .anyRequest().denyAll());
        http.addFilterBefore(new AccountSessionFilter(accounts),
                org.springframework.security.web.access.intercept.AuthorizationFilter.class);
        http.addFilterBefore(new DemoAccountFilter(demoScope), org.springframework.security.web.access.intercept.AuthorizationFilter.class);
        http.requestCache(cache -> cache.disable());
        http.exceptionHandling(errors -> errors
                .authenticationEntryPoint((request, response, exception) ->
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED))
                .accessDeniedHandler((request, response, exception) ->
                        response.setStatus(HttpServletResponse.SC_FORBIDDEN)));
        http.formLogin(login -> login
                .loginProcessingUrl("/api/auth/login")
                .successHandler((request, response, authentication) -> {
                    if (attempts.succeeded(authentication)) response.setStatus(HttpServletResponse.SC_NO_CONTENT);
                    else {
                        var session=request.getSession(false);
                        if (session!=null) session.invalidate();
                        org.springframework.security.core.context.SecurityContextHolder.clearContext();
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    }
                })
                .failureHandler((request, response, exception) -> {
                    attempts.failed(request.getParameter("username"),exception);
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                }));
        http.logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler((request, response, authentication) ->
                        response.setStatus(HttpServletResponse.SC_NO_CONTENT)));
        return http.build();
    }
}
