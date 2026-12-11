package vn.edu.center.config;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.edu.center.service.DemoScopeService;
/** Demo employee accounts cannot use general administrative write APIs. Record guards still run in services. */
public class DemoAccountFilter extends OncePerRequestFilter {
 private final DemoScopeService scope;
 public DemoAccountFilter(DemoScopeService scope){this.scope=scope;}
 @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse response,FilterChain chain)throws ServletException,IOException{
  String path=req.getRequestURI();
  if(!path.startsWith("/api/") || req.getUserPrincipal()==null || scope.actorDataset()==null){chain.doFilter(req,response);return;}
  boolean get="GET".equals(req.getMethod());
  boolean common=path.startsWith("/api/auth/")||path.equals("/api/notifications")||path.startsWith("/api/notifications/")
    ||("GET".equals(req.getMethod())&&path.equals("/api/work-queue/counts"));
  boolean allowed=common;
  if(req.isUserInRole("ADMIN"))allowed|=path.equals("/api/admin/demo")||path.startsWith("/api/admin/demo/")||path.equals("/api/admin/completion-test-mode");
  else if(req.isUserInRole("TEACHER"))allowed|=get||path.startsWith("/api/academics/teacher/");
  else if(req.isUserInRole("STUDENT"))allowed=true; // Existing ownership guards and DB demo enrollment boundary apply.
  else if(req.isUserInRole("TRAINING_STAFF"))allowed|=get||path.startsWith("/api/training/completion/classes/")||path.startsWith("/api/training/registrations/")||path.equals("/api/training/registrations")||path.startsWith("/api/training/student-requests/")||path.startsWith("/api/training/cash-handover/");
  else if(req.isUserInRole("ACCOUNTANT"))allowed|=get||path.matches("/api/invoices/[^/]+/payments")||path.startsWith("/api/accounting/cash-handover/")||path.startsWith("/api/payments/student-refunds/");
  if(!allowed){response.setStatus(403);return;}
  chain.doFilter(req,response);
 }
}
