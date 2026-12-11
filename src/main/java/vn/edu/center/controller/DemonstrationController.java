package vn.edu.center.controller;
import java.security.Principal;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.center.service.*;
@RestController
@RequestMapping("/api/admin/demo")
public class DemonstrationController {
 private final BusinessTimeService time;private final DemoPreparationService preparation;private final CurrentUserService users;
 private final DemoScopeService scope;private final CompletionTestModeService mode;private final SePayClient sepay;private final EnrollmentService enrollments;private final PaymentService payments;private final JdbcTemplate sql;
 public DemonstrationController(BusinessTimeService time,DemoPreparationService preparation,CurrentUserService users,DemoScopeService scope,CompletionTestModeService mode,SePayClient sepay,EnrollmentService enrollments,PaymentService payments,JdbcTemplate sql){this.time=time;this.preparation=preparation;this.users=users;this.scope=scope;this.mode=mode;this.sepay=sepay;this.enrollments=enrollments;this.payments=payments;this.sql=sql;}
 @GetMapping public Map<String,Object> view(){
  if(!mode.available())throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  String actor=scope.actorDataset();
  return Map.of("enabled",mode.enabled(),"classes",time.demoClasses().stream().filter(c->actor==null||actor.equals(c.get("datasetId"))).toList(),"orders",preparation.pendingPayments(),"canPrepare",actor==null,"paymentDemo",sepay.isDemo());
 }
 @PostMapping("/datasets") public Map<String,Object> prepare(Principal principal){return preparation.prepare(users.employeeId(principal));}
 @PutMapping("/classes/{id}/stage") public Map<String,Object> move(Principal principal,@PathVariable String id,@Valid @RequestBody Move body){scope.actorTarget("CLASS",id);return time.move(id,body.stage(),body.revision(),users.employeeId(principal));}
 public record Move(@NotBlank @Pattern(regexp="BEFORE|START|LEARNING|MIDPOINT|SCHEDULE_END|EXAMS_END") String stage,@Min(0) long revision){}
 @PostMapping("/orders/{code}/pay") @Transactional
 public EnrollmentService.Checkout simulate(Principal principal,@PathVariable long code){
  if(!mode.available()||!mode.enabled()||!sepay.isDemo())throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  var rows=sql.queryForList("SELECT * FROM don_thanh_toan WHERE order_code=? FOR UPDATE",code);
  if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  var order=rows.getFirst();String student=(String)order.get("student_id");scope.actorTarget("STUDENT",student);
  if(scope.dataset("STUDENT",student)==null || !Set.of("SEPAY","COUNTER").contains(order.get("provider")) || !Objects.equals("sepay-demo-"+code,order.get("link_id")))throw new ResponseStatusException(HttpStatus.CONFLICT,"Chỉ giả lập đơn DEMO, không áp dụng giao dịch ngân hàng thật.");
  var checkout=enrollments.checkout(student,code);
  if(!"PENDING".equals(checkout.status()))return checkout;
  if(checkout.expired())throw new ResponseStatusException(HttpStatus.CONFLICT,"Đơn đã hết hạn. Hãy tạo mã mới.");
  if(checkout.amount()==0)return enrollments.confirmFree(student,code);
  // Reuse existing settlement/idempotency. No bank webhook is invented or transmitted.
  if("COUNTER".equals(order.get("provider"))){long balance=payments.counterStatus(code).amount().longValueExact();if(!payments.recordCounterTransfer(code,(String)order.get("invoice_id"),(String)order.get("receiving_account"),balance,"DEMO-ADMIN-"+code))throw new IllegalStateException("Đơn cần đối soát, chưa ghi nhận giả lập.");}
  else enrollments.settle(code,(String)order.get("link_id"),"DEMO-ADMIN-"+code,checkout.amount());
  sql.update("INSERT INTO demo_payment_audit(order_code,performed_by,reference) VALUES(?,?,?) ON DUPLICATE KEY UPDATE order_code=order_code",code,users.employeeId(principal),"DEMO-ADMIN-"+code);
  return enrollments.checkout(student,code);
 }
}
