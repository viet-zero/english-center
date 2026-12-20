package vn.edu.center.service;
import java.util.*;
import java.time.*;
import java.nio.file.*;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.MediaType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={"app.demonstration.enabled=true","sepay.demo=true","auth.email-demo=true","auth.reset-base-url=http://localhost:8080"})
@AutoConfigureMockMvc
@ActiveProfiles({"production","local-qa"})
 @EnabledIfEnvironmentVariable(named="DEMO_TEST_DB_URL",matches="jdbc:mysql://127\\.0\\.0\\.1:(?:3306|33318)/red_english_rehearsal_.*")
 @EnabledIfEnvironmentVariable(named="DEMO_TEST_DB_PASSWORD",matches=".+")
class DemonstrationMySqlTest {
 @DynamicPropertySource static void database(DynamicPropertyRegistry r){r.add("spring.datasource.url",()->System.getenv("DEMO_TEST_DB_URL"));r.add("spring.datasource.username",()->System.getenv().getOrDefault("DEMO_TEST_DB_USERNAME","qa_runner"));r.add("spring.datasource.password",()->System.getenv("DEMO_TEST_DB_PASSWORD"));}
 @Autowired JdbcTemplate sql;@Autowired MockMvc mvc;@Autowired ObjectMapper json;@Autowired PasswordEncoder passwords;
 JsonNode body(MvcResult result)throws Exception{return json.readTree(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));}
 MockHttpSession login(String username,String password)throws Exception{
  var csrf=mvc.perform(get("/api/auth/csrf")).andReturn();var token=body(csrf);
  var result=mvc.perform(post("/api/auth/login").session((MockHttpSession)csrf.getRequest().getSession()).header(token.get("headerName").asText(),token.get("token").asText()).param("username",username).param("password",password)).andReturn();
  assertThat(result.getResponse().getStatus()).as("login").isEqualTo(204);return (MockHttpSession)result.getRequest().getSession();
 }
 MvcResult send(MockHttpSession session,String method,String path,Object data)throws Exception{
  var csrf=body(mvc.perform(get("/api/auth/csrf").session(session)).andReturn());
  return mvc.perform(request(org.springframework.http.HttpMethod.valueOf(method),path).session(session).header(csrf.get("headerName").asText(),csrf.get("token").asText()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(data))).andReturn();
 }
 void ok(MvcResult result,int status)throws Exception{assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(status);}
 String credential(JsonNode data,String role,String key){for(var a:data.get("accounts"))if(a.get("role").asText().equals(role))return a.get(key).asText();throw new AssertionError(role);}
 String seedRetentionCredit(String student,String sourceEnrollment,java.math.BigDecimal balance) {
  String request=UUID.randomUUID().toString(),retention=UUID.randomUUID().toString();
  sql.update("INSERT INTO yeu_cau_hoc_vien(id,enrollment_id,kind,reason,status,reviewed_at,paid_amount,remaining_value,total_lessons,elapsed_lessons) VALUES(?,?,'HOLD','Local QA retention fixture','APPROVED',CURRENT_TIMESTAMP,?,?,10,0)",request,sourceEnrollment,balance,balance);
  sql.update("INSERT INTO gia_tri_bao_luu(id,source_enrollment_id,source_request_id,student_id,original_paid,original_value,remaining_value,expires_at,status) VALUES(?,?,?,?,?,?,?,DATE_ADD(CURRENT_TIMESTAMP,INTERVAL 6 MONTH),'AVAILABLE')",retention,sourceEnrollment,request,student,balance,balance,balance);
  return retention;
 }
 String retentionTargetClass(String template,int offsetDays,String dataset) {
  String id=UUID.randomUUID().toString(),code="QA-RET-"+UUID.randomUUID().toString().substring(0,8);
  sql.update("INSERT INTO lop_hoc(id,course_id,teacher_id,class_code,start_date,end_date,max_students,status,grading_model,completion_pass_score,completion_attendance,final_only,midterm_weight) SELECT ?,course_id,teacher_id,?,DATE_ADD(start_date,INTERVAL ? DAY),DATE_ADD(end_date,INTERVAL ? DAY),max_students,'OPEN',grading_model,completion_pass_score,completion_attendance,final_only,midterm_weight FROM lop_hoc WHERE id=?",id,code,offsetDays,offsetDays,template);
  sql.update("INSERT INTO lich_hoc(id,class_id,room_id,lesson_date,start_time,end_time,status) SELECT UUID(),?,room_id,DATE_ADD(lesson_date,INTERVAL ? DAY),start_time,end_time,'SCHEDULED' FROM lich_hoc WHERE class_id=?",id,offsetDays,template);
  sql.update("INSERT INTO demo_member(entity_type,entity_id,dataset_id) VALUES('CLASS',?,?)",id,dataset);
  sql.update("INSERT INTO demo_class_clock(class_id,dataset_id,business_now,stage,updated_by) SELECT ?,dataset_id,business_now,'BEFORE',updated_by FROM demo_class_clock WHERE class_id=?",id,template);
  return id;
 }
 @Test void defenseWorkflowUsesRealValidationAndNeverChangesProductionCopyRows()throws Exception{
  assertThat(sql.queryForObject("SELECT DATABASE()",String.class)).startsWith("red_english_rehearsal_");
  String run=UUID.randomUUID().toString().substring(0,8),person=UUID.randomUUID().toString(),account=UUID.randomUUID().toString(),employee=UUID.randomUUID().toString(),phone="0003"+String.format("%08d",new java.security.SecureRandom().nextInt(100000000)),password="LocalDefense!"+UUID.randomUUID().toString().replace("-","").substring(0,12);
  sql.update("INSERT INTO nguoi_dung(id,full_name,phone) VALUES(?, 'Local QA defense operator',?)",person,phone);
  sql.update("INSERT INTO tai_khoan(id,user_id,username,password_hash,status) VALUES(?,?,?,?,'ACTIVE')",account,person,"qa.defense."+run,passwords.encode(password));
  sql.update("INSERT INTO tai_khoan_vai_tro(account_id,role_id) VALUES(?,'ADMIN')",account);
  sql.update("INSERT INTO nhan_vien(id,user_id,employee_code,status) VALUES(?,?,?,'ACTIVE')",employee,person,"QA-DEF-"+run);
  var admin=login("qa.defense."+run,password);
  String trainingPerson=UUID.randomUUID().toString(),trainingAccount=UUID.randomUUID().toString(),trainingEmployee=UUID.randomUUID().toString(),trainingPhone="0004"+String.format("%08d",new java.security.SecureRandom().nextInt(100000000)),trainingPassword="LocalTraining!"+UUID.randomUUID().toString().replace("-","").substring(0,12);
  sql.update("INSERT INTO nguoi_dung(id,full_name,phone) VALUES(?, 'Local QA training operator',?)",trainingPerson,trainingPhone);
  sql.update("INSERT INTO tai_khoan(id,user_id,username,password_hash,status) VALUES(?,?,?,?,'ACTIVE')",trainingAccount,trainingPerson,"qa.training."+run,passwords.encode(trainingPassword));
  sql.update("INSERT INTO tai_khoan_vai_tro(account_id,role_id) VALUES(?,'TRAINING_STAFF')",trainingAccount);
  sql.update("INSERT INTO nhan_vien(id,user_id,employee_code,status) VALUES(?,?,?,'ACTIVE')",trainingEmployee,trainingPerson,"QA-TRN-"+run);
  var ordinaryTraining=login("qa.training."+run,trainingPassword);
  String blockedSignupPhone="0006"+String.format("%08d",new java.security.SecureRandom().nextInt(100000000));
  ok(send(ordinaryTraining,"POST","/api/v1/students/quick-create",Map.of("fullName","Học viên QA chờ email "+run,"phone",blockedSignupPhone,"email","blocked."+run+"@example.invalid","username","qa.blocked."+run)),503);
  assertThat(sql.queryForObject("SELECT COUNT(*) FROM nguoi_dung WHERE phone=?",Long.class,blockedSignupPhone)).isZero();
  ok(send(admin,"PUT","/api/admin/completion-test-mode",Map.of("enabled",true)),200);
  var beforeRevenue=sql.queryForObject("SELECT COALESCE(SUM(amount),0) FROM report_giao_dich",java.math.BigDecimal.class);
  var prepared=send(admin,"POST","/api/admin/demo/datasets",Map.of());ok(prepared,200);var data=body(prepared);
  assertThat(data.get("classes").size()).isEqualTo(5);assertThat(data.get("accounts").size()).isEqualTo(5);
  assertThat(sql.queryForObject("SELECT COALESCE(SUM(amount),0) FROM report_giao_dich",java.math.BigDecimal.class)).isEqualByComparingTo(beforeRevenue);
  String dataset=data.get("datasetId").asText();
  var teacher=login(credential(data,"TEACHER","username"),credential(data,"TEACHER","password"));
  var training=login(credential(data,"TRAINING_STAFF","username"),credential(data,"TRAINING_STAFF","password"));
  var student=login(credential(data,"STUDENT","username"),credential(data,"STUDENT","password"));
  var studentSummary=body(mvc.perform(get("/api/enrollments/tuition-summary").session(student)).andReturn());
  assertThat(studentSummary.path("courses").asInt()).isEqualTo(4);
  var demoAdmin=login(credential(data,"ADMIN","username"),credential(data,"ADMIN","password"));
  var accountant=login(credential(data,"ACCOUNTANT","username"),credential(data,"ACCOUNTANT","password"));
  String signupPhone="0005"+String.format("%08d",new java.security.SecureRandom().nextInt(100000000)),signupPassword="SignupQA!"+UUID.randomUUID().toString().replace("-","").substring(0,12),signupUsername="qa.signup."+run;
  var signup=send(ordinaryTraining,"POST","/api/users/students",Map.of("account",Map.of("fullName","Học viên QA đăng ký "+run,"phone",signupPhone,"email","signup."+run+"@example.invalid","username",signupUsername,"password",signupPassword),"studentCode","HV-QA-"+run,"emailActivation",false));
  ok(signup,201);var signupResult=body(signup);String signupAccount=signupResult.path("accountId").asText();
  assertThat(signupResult.path("delivery").asText()).isEqualTo("NONE");
  assertThat(passwords.matches(signupPassword,sql.queryForObject("SELECT password_hash FROM tai_khoan WHERE id=?",String.class,signupAccount))).isTrue();
  var signupSession=login(signupResult.path("username").asText(),signupPassword);var signupProfile=body(mvc.perform(get("/api/auth/me").session(signupSession)).andReturn());
  assertThat(signupProfile.path("roles").toString()).contains("STUDENT");
  assertThat(signupProfile.path("phone").asText()).isEqualTo(signupPhone);
  ok(mvc.perform(get("/api/admin/accounts").session(signupSession)).andReturn(),403);
  ok(mvc.perform(get("/api/admin/demo").session(student)).andReturn(),403);
  ok(mvc.perform(get("/api/admin/accounts").session(demoAdmin)).andReturn(),403);
  ok(send(student,"POST","/api/enrollments/checkout/1/demo-payment",Map.of()),403);
  String classId=data.get("classes").get(0).get("id").asText();
  String lesson=sql.queryForObject("SELECT id FROM lich_hoc WHERE class_id=? ORDER BY lesson_date LIMIT 1",String.class,classId);
  String enrollment=sql.queryForObject("SELECT e.id FROM dang_ky_hoc e JOIN hoc_vien s ON s.id=e.student_id JOIN nguoi_dung u ON u.id=s.user_id WHERE e.class_id=? AND u.phone=?",String.class,classId,credential(data,"STUDENT","phone"));
  ok(send(teacher,"PUT","/api/academics/teacher/classes/"+classId+"/lessons/"+lesson+"/attendance/"+enrollment,Map.of("status","PRESENT")),409);
  String alternateClass=UUID.randomUUID().toString(),alternateRoom=UUID.randomUUID().toString(),alternateCode="QA-XFER-"+run;
  sql.update("INSERT INTO phong_hoc(id,name,capacity,status) VALUES(?,?,20,'AVAILABLE')",alternateRoom,"Phòng QA đổi lớp "+run);
  sql.update("INSERT INTO lop_hoc(id,course_id,teacher_id,class_code,start_date,end_date,max_students,status) SELECT ?,course_id,teacher_id,?,DATE_ADD(start_date,INTERVAL 1 DAY),DATE_ADD(end_date,INTERVAL 1 DAY),max_students,'OPEN' FROM lop_hoc WHERE id=?",alternateClass,alternateCode,classId);
  sql.update("INSERT INTO lich_hoc(id,class_id,room_id,lesson_date,start_time,end_time,status) SELECT UUID(),?,?,DATE_ADD(lesson_date,INTERVAL 1 DAY),start_time,end_time,'SCHEDULED' FROM lich_hoc WHERE class_id=?",alternateClass,alternateRoom,classId);
  sql.update("INSERT INTO demo_member(entity_type,entity_id,dataset_id) VALUES('ROOM',?,?),( 'CLASS',?,?)",alternateRoom,dataset,alternateClass,dataset);
  sql.update("INSERT INTO demo_class_clock(class_id,dataset_id,business_now,stage,updated_by) SELECT ?,dataset_id,business_now,'BEFORE',updated_by FROM demo_class_clock WHERE class_id=?",alternateClass,classId);
  var transferChoices=body(mvc.perform(get("/api/academics/student/request-enrollments/"+enrollment+"/classes").session(student)).andReturn());
  assertThat(transferChoices.toString()).contains(alternateClass);
  String transferId=body(send(student,"POST","/api/academics/student/requests",Map.of("enrollmentId",enrollment,"kind","TRANSFER","reason","QA đổi sang lớp khác lịch"))).get("id").asText();
  ok(send(training,"PUT","/api/training/student-requests/"+transferId,Map.of("approved",true,"note","QA xếp lớp khác lịch","targetClassId",alternateClass)),204);
  assertThat(sql.queryForObject("SELECT class_id FROM dang_ky_hoc WHERE id=?",String.class,enrollment)).isEqualTo(alternateClass);
  String transferBackId=body(send(student,"POST","/api/academics/student/requests",Map.of("enrollmentId",enrollment,"kind","TRANSFER","reason","QA trả về lớp ban đầu"))).get("id").asText();
  ok(send(training,"PUT","/api/training/student-requests/"+transferBackId,Map.of("approved",true,"note","QA hoàn nguyên lớp kiểm thử","targetClassId",classId)),204);
  assertThat(sql.queryForObject("SELECT class_id FROM dang_ky_hoc WHERE id=?",String.class,enrollment)).isEqualTo(classId);
  String realClass=sql.queryForList("SELECT id FROM lop_hoc WHERE id NOT IN(SELECT class_id FROM demo_class_clock) LIMIT 1",String.class).stream().findFirst().orElse(null);
  if(realClass!=null){ok(send(admin,"PUT","/api/admin/demo/classes/"+realClass+"/stage",Map.of("stage","EXAMS_END","revision",0)),404);ok(send(training,"POST","/api/training/completion/classes/"+realClass+"/review",Map.of()),403);}
  long revision=0;
  for(String stage:List.of("START","LEARNING","MIDPOINT")){ok(send(admin,"PUT","/api/admin/demo/classes/"+classId+"/stage",Map.of("stage",stage,"revision",revision++)),200);}
  assertThat(sql.queryForObject("SELECT business_now FROM demo_class_clock WHERE class_id=?",LocalDateTime.class,classId)).isEqualTo(sql.queryForObject("SELECT TIMESTAMP(lesson_date,start_time)+INTERVAL 1 MINUTE FROM lich_hoc WHERE class_id=? ORDER BY lesson_date,start_time LIMIT 1 OFFSET 3",LocalDateTime.class,classId));
  ok(send(admin,"PUT","/api/admin/demo/classes/"+classId+"/stage",Map.of("stage","EXAMS_END","revision",revision)),409);
  ok(send(teacher,"PUT","/api/academics/teacher/classes/"+classId+"/lessons/"+lesson+"/attendance/"+enrollment,Map.of("status","PRESENT")),204);
  var end=sql.queryForObject("SELECT end_date FROM lop_hoc WHERE id=?",LocalDate.class,classId);String room=sql.queryForObject("SELECT p.name FROM lich_hoc l JOIN phong_hoc p ON p.id=l.room_id WHERE l.class_id=? LIMIT 1",String.class,classId);
  var examResult=send(teacher,"POST","/api/academics/teacher/classes/"+classId+"/exams",Map.of("examKind","FINAL","startsAt",end.atTime(12,0).toString(),"endsAt",end.atTime(13,0).toString(),"room",room));ok(examResult,201);
  String exam=sql.queryForObject("SELECT id FROM lich_thi WHERE class_id=? AND exam_kind='FINAL'",String.class,classId);
  ok(send(teacher,"PUT","/api/academics/teacher/classes/"+classId+"/exams/"+exam+"/grades/"+enrollment,Map.of("score",8)),403);
  ok(send(admin,"PUT","/api/admin/demo/classes/"+classId+"/stage",Map.of("stage","SCHEDULE_END","revision",revision++)),200);
  ok(send(teacher,"POST","/api/academics/teacher/completion/classes/"+classId+"/submit",Map.of()),409);
  ok(send(admin,"PUT","/api/admin/demo/classes/"+classId+"/stage",Map.of("stage","EXAMS_END","revision",revision++)),200);
  ok(send(teacher,"POST","/api/academics/teacher/completion/classes/"+classId+"/submit",Map.of()),409);
  var candidates=sql.queryForList("SELECT e.id,u.full_name FROM dang_ky_hoc e JOIN hoc_vien s ON s.id=e.student_id JOIN nguoi_dung u ON u.id=s.user_id WHERE e.class_id=?",classId);
  for(var candidate:candidates){int score=candidate.get("full_name").toString().contains("Trượt")?4:8;ok(send(teacher,"PUT","/api/academics/teacher/classes/"+classId+"/exams/"+exam+"/grades/"+candidate.get("id"),Map.of("score",score)),204);}
  ok(send(teacher,"POST","/api/academics/teacher/completion/classes/"+classId+"/submit",Map.of()),204);
  ok(send(training,"POST","/api/training/completion/classes/"+classId+"/review",Map.of()),204);
  ok(send(training,"POST","/api/training/completion/classes/"+classId+"/finalize",Map.of()),204);
  ok(send(training,"POST","/api/training/completion/classes/"+classId+"/certificates/"+enrollment,Map.of()),204);
  ok(send(training,"POST","/api/training/completion/classes/"+classId+"/certificates/"+enrollment,Map.of()),409);
  for(var candidate:candidates)if(candidate.get("full_name").toString().contains("Trượt")||candidate.get("full_name").toString().contains("Thiếu học phí"))ok(send(training,"POST","/api/training/completion/classes/"+classId+"/certificates/"+candidate.get("id"),Map.of()),409);
  var certificates=body(mvc.perform(get("/api/academics/student/certificates").session(student)).andReturn());assertThat(certificates.size()).isGreaterThanOrEqualTo(2);
  assertThat(sql.queryForObject("SELECT COALESCE(SUM(amount),0) FROM report_giao_dich",java.math.BigDecimal.class)).isEqualByComparingTo(beforeRevenue);
  assertThat(sql.queryForObject("SELECT COUNT(*) FROM ket_qua_cuoi_khoa r JOIN dang_ky_hoc e ON e.id=r.enrollment_id WHERE e.class_id=? AND r.final_score=10",Long.class,classId)).isZero();
  for(int classIndex:List.of(1,2)){
   String international=data.get("classes").get(classIndex).get("id").asText();
   String iexam;
   if(classIndex==1){var iend=sql.queryForObject("SELECT end_date FROM lop_hoc WHERE id=?",LocalDate.class,international);String iroom=sql.queryForObject("SELECT p.name FROM lich_hoc l JOIN phong_hoc p ON p.id=l.room_id WHERE l.class_id=? LIMIT 1",String.class,international);ok(send(teacher,"POST","/api/academics/teacher/classes/"+international+"/exams",Map.of("examKind","FINAL","startsAt",iend.atTime(7,0).toString(),"endsAt",iend.atTime(8,0).toString(),"room",iroom)),201);ok(send(admin,"PUT","/api/admin/demo/classes/"+international+"/stage",Map.of("stage","EXAMS_END","revision",0)),200);}
   iexam=sql.queryForObject("SELECT id FROM lich_thi WHERE class_id=? AND exam_kind='FINAL'",String.class,international);
   var icandidates=sql.queryForList("SELECT e.id,u.full_name FROM dang_ky_hoc e JOIN hoc_vien s ON s.id=e.student_id JOIN nguoi_dung u ON u.id=s.user_id WHERE e.class_id=?",international);String iEnrollment=null;
   for(var candidate:icandidates){boolean fail=candidate.get("full_name").toString().contains("Trượt");boolean main=candidate.get("full_name").toString().endsWith("STUDENT");if(main)iEnrollment=(String)candidate.get("id");
    Map<String,Object> values=classIndex==1?Map.of("listening",fail?100:300,"reading",fail?100:350):Map.of("listening",fail?3:7.5,"reading",fail?3:7,"writing",fail?3:6.5,"speaking",fail?3:6);
    ok(send(teacher,"PUT","/api/academics/teacher/classes/"+international+"/exams/"+iexam+"/grades/"+candidate.get("id"),values),204);
   }
   ok(send(teacher,"PUT","/api/academics/teacher/classes/"+international+"/exams/"+iexam+"/grades/"+iEnrollment,classIndex==1?Map.of("listening",-5,"reading",350):Map.of("listening",9.5,"reading",7,"writing",6.5,"speaking",6)),400);
   ok(send(teacher,"POST","/api/academics/teacher/completion/classes/"+international+"/submit",Map.of()),204);ok(send(training,"POST","/api/training/completion/classes/"+international+"/review",Map.of()),204);ok(send(training,"POST","/api/training/completion/classes/"+international+"/finalize",Map.of()),204);ok(send(training,"POST","/api/training/completion/classes/"+international+"/certificates/"+iEnrollment,Map.of()),204);
   assertThat(sql.queryForObject("SELECT final_score FROM ket_qua_cuoi_khoa WHERE enrollment_id=?",java.math.BigDecimal.class,iEnrollment)).isEqualByComparingTo(classIndex==1?"650":"7");
  }
  var ownCertificates=body(mvc.perform(get("/api/academics/student/certificates").session(student)).andReturn());assertThat(ownCertificates.size()).isGreaterThanOrEqualTo(4);
  String ownCertificate=sql.queryForObject("SELECT cc.id FROM chung_chi cc JOIN hoc_vien s ON s.id=cc.student_id JOIN nguoi_dung u ON u.id=s.user_id WHERE u.phone=? LIMIT 1",String.class,credential(data,"STUDENT","phone"));var pdf=mvc.perform(get("/api/academics/student/certificates/"+ownCertificate+"/pdf").session(student)).andReturn();ok(pdf,200);assertThat(new String(pdf.getResponse().getContentAsByteArray(),0,4,java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("%PDF");
  var visibleCourses=body(mvc.perform(get("/api/catalog/courses").session(student)).andReturn());assertThat(visibleCourses.size()).isEqualTo(5);
  ok(mvc.perform(get("/api/accounting/revenue").param("from",LocalDate.now().withDayOfYear(1).toString()).param("to",LocalDate.now().toString()).session(accountant)).andReturn(),200);
  String emptyClass=data.get("classes").get(4).get("id").asText();String emptyCourse=sql.queryForObject("SELECT c.course_id FROM lop_hoc c WHERE c.id=?",String.class,emptyClass);
  var checkout=send(student,"POST","/api/enrollments/course-checkout",Map.of("courseId",emptyCourse,"preferredShift","MORNING","preferredDays",List.of(2,4,6)));ok(checkout,200);long order=body(checkout).get("orderCode").asLong();
  ok(send(student,"POST","/api/admin/demo/orders/"+order+"/pay",Map.of()),403);
  ok(send(admin,"POST","/api/admin/demo/orders/"+order+"/pay",Map.of()),200);ok(send(admin,"POST","/api/admin/demo/orders/"+order+"/pay",Map.of()),200);
  assertThat(sql.queryForObject("SELECT COUNT(*) FROM bien_nhan_thanh_toan WHERE reference=?",Long.class,"DEMO-ADMIN-"+order)).isEqualTo(1);
  String paidEnrollment=sql.queryForObject("SELECT e.id FROM dang_ky_hoc e JOIN hoa_don it ON it.enrollment_id=e.id JOIN don_thanh_toan o ON o.invoice_id=it.id WHERE o.order_code=?",String.class,order);
  ok(send(training,"POST","/api/training/registrations/"+paidEnrollment+"/assign",Map.of("targetClassId",emptyClass)),204);
  var hold=send(student,"POST","/api/academics/student/requests",Map.of("enrollmentId",paidEnrollment,"kind","HOLD","reason","Kiểm thử bảo lưu trong bộ demo"));ok(hold,200);String holdId=body(hold).get("id").asText();
  ok(send(training,"PUT","/api/training/student-requests/"+holdId,Map.of("approved",true,"note","Bảo lưu dữ liệu demo")),204);
  var credits=body(mvc.perform(get("/api/academics/student/retention-credits").session(student)).andReturn());assertThat(credits.size()).isGreaterThan(0);
  String credit=credits.get(0).get("retentionId").asText();
  var resume=send(student,"POST","/api/academics/student/resume-requests",Map.of("retentionId",credit,"courseId",emptyCourse,"reason","Kiểm thử học trở lại bằng giá trị bảo lưu"));ok(resume,200);String resumeId=body(resume).get("id").asText();
  ok(send(training,"PUT","/api/training/student-requests/"+resumeId,Map.of("approved",true,"note","Học lại bằng giá trị bảo lưu","targetClassId",emptyClass)),204);
  String equalInvoice=sql.queryForObject("SELECT target_invoice_id FROM su_dung_bao_luu WHERE request_id=?",String.class,resumeId);
  assertThat(sql.queryForObject("SELECT amount FROM su_dung_bao_luu WHERE request_id=?",java.math.BigDecimal.class,resumeId)).isEqualByComparingTo("100000");
  assertThat(sql.queryForObject("SELECT total_due FROM hoa_don WHERE id=?",java.math.BigDecimal.class,equalInvoice)).isEqualByComparingTo("0");
  assertThat(sql.queryForObject("SELECT total_paid FROM hoa_don WHERE id=?",java.math.BigDecimal.class,equalInvoice)).isEqualByComparingTo("0");
  assertThat(sql.queryForObject("SELECT retention_credit_applied FROM hoa_don WHERE id=?",java.math.BigDecimal.class,equalInvoice)).isEqualByComparingTo("100000");
  assertThat(sql.queryForObject("SELECT COUNT(*) FROM giao_dich WHERE invoice_id=?",Long.class,equalInvoice)).isZero();
  assertThat(sql.queryForObject("SELECT remaining_value FROM gia_tri_bao_luu WHERE id=?",java.math.BigDecimal.class,credit)).isEqualByComparingTo("0");

  String demoStudent=sql.queryForObject("SELECT student_id FROM dang_ky_hoc WHERE id=?",String.class,paidEnrollment);
  var sourceEnrollments=sql.queryForList("SELECT e.id FROM dang_ky_hoc e WHERE e.student_id=? AND e.id<>? AND NOT EXISTS(SELECT 1 FROM gia_tri_bao_luu g WHERE g.source_enrollment_id=e.id) AND NOT EXISTS(SELECT 1 FROM yeu_cau_hoc_vien r WHERE r.enrollment_id=e.id AND r.status='PENDING') ORDER BY e.registered_at LIMIT 2",String.class,demoStudent,paidEnrollment);
  assertThat(sourceEnrollments).hasSize(2);
  String highCredit=seedRetentionCredit(demoStudent,sourceEnrollments.get(0),new java.math.BigDecimal("100000"));
  String lowCredit=seedRetentionCredit(demoStudent,sourceEnrollments.get(1),new java.math.BigDecimal("150000"));
  String highClass=retentionTargetClass(emptyClass,90,dataset),lowClass=retentionTargetClass(emptyClass,180,dataset);
  java.math.BigDecimal originalTuition=sql.queryForObject("SELECT tuition FROM khoa_hoc WHERE id=?",java.math.BigDecimal.class,emptyCourse);
  try {
   sql.update("UPDATE khoa_hoc SET tuition=150000 WHERE id=?",emptyCourse);
   var highAllocation=RetentionMath.allocate(new java.math.BigDecimal("100000"),new java.math.BigDecimal("150000"));
   String highRequest=body(send(student,"POST","/api/academics/student/resume-requests",Map.of("retentionId",highCredit,"courseId",emptyCourse,"reason","QA học phí mới cao hơn bảo lưu"))).get("id").asText();
   ok(send(training,"PUT","/api/training/student-requests/"+highRequest,Map.of("approved",true,"note","QA chênh lệch phải thu","targetClassId",highClass)),204);
   String highInvoice=sql.queryForObject("SELECT target_invoice_id FROM su_dung_bao_luu WHERE request_id=?",String.class,highRequest);
   assertThat(highAllocation.amountDue()).isEqualByComparingTo("50000");
   assertThat(sql.queryForObject("SELECT amount FROM su_dung_bao_luu WHERE request_id=?",java.math.BigDecimal.class,highRequest)).isEqualByComparingTo("100000");
   assertThat(sql.queryForObject("SELECT total_due FROM hoa_don WHERE id=?",java.math.BigDecimal.class,highInvoice)).isEqualByComparingTo("50000");
   assertThat(sql.queryForObject("SELECT retention_credit_applied FROM hoa_don WHERE id=?",java.math.BigDecimal.class,highInvoice)).isEqualByComparingTo("100000");
   assertThat(sql.queryForObject("SELECT amount FROM don_thanh_toan WHERE invoice_id=?",java.math.BigDecimal.class,highInvoice)).isEqualByComparingTo("50000");
   assertThat(sql.queryForObject("SELECT retention_credit_applied FROM don_thanh_toan WHERE invoice_id=?",java.math.BigDecimal.class,highInvoice)).isEqualByComparingTo("100000");
   assertThat(sql.queryForObject("SELECT status FROM hoa_don WHERE id=?",String.class,highInvoice)).isEqualTo("UNPAID");
   assertThat(sql.queryForObject("SELECT remaining_value FROM gia_tri_bao_luu WHERE id=?",java.math.BigDecimal.class,highCredit)).isEqualByComparingTo("0");
   assertThat(sql.queryForObject("SELECT COUNT(*) FROM giao_dich WHERE invoice_id=?",Long.class,highInvoice)).isZero();

   sql.update("UPDATE khoa_hoc SET tuition=? WHERE id=?",originalTuition,emptyCourse);
   var lowAllocation=RetentionMath.allocate(new java.math.BigDecimal("150000"),originalTuition);
   String lowRequest=body(send(student,"POST","/api/academics/student/resume-requests",Map.of("retentionId",lowCredit,"courseId",emptyCourse,"reason","QA học phí mới thấp hơn bảo lưu"))).get("id").asText();
   ok(send(training,"PUT","/api/training/student-requests/"+lowRequest,Map.of("approved",true,"note","QA giữ số dư còn lại","targetClassId",lowClass)),204);
   String lowInvoice=sql.queryForObject("SELECT target_invoice_id FROM su_dung_bao_luu WHERE request_id=?",String.class,lowRequest);
   assertThat(lowAllocation.remaining()).isEqualByComparingTo("50000");
   assertThat(sql.queryForObject("SELECT amount FROM su_dung_bao_luu WHERE request_id=?",java.math.BigDecimal.class,lowRequest)).isEqualByComparingTo("100000");
   assertThat(sql.queryForObject("SELECT total_due FROM hoa_don WHERE id=?",java.math.BigDecimal.class,lowInvoice)).isEqualByComparingTo("0");
   assertThat(sql.queryForObject("SELECT total_paid FROM hoa_don WHERE id=?",java.math.BigDecimal.class,lowInvoice)).isEqualByComparingTo("0");
   assertThat(sql.queryForObject("SELECT retention_credit_applied FROM hoa_don WHERE id=?",java.math.BigDecimal.class,lowInvoice)).isEqualByComparingTo("100000");
   assertThat(sql.queryForObject("SELECT amount FROM don_thanh_toan WHERE invoice_id=?",java.math.BigDecimal.class,lowInvoice)).isEqualByComparingTo("0");
   assertThat(sql.queryForObject("SELECT retention_credit_applied FROM don_thanh_toan WHERE invoice_id=?",java.math.BigDecimal.class,lowInvoice)).isEqualByComparingTo("100000");
   assertThat(sql.queryForObject("SELECT remaining_value FROM gia_tri_bao_luu WHERE id=?",java.math.BigDecimal.class,lowCredit)).isEqualByComparingTo("50000");
   assertThat(sql.queryForObject("SELECT status FROM gia_tri_bao_luu WHERE id=?",String.class,lowCredit)).isEqualTo("PARTIAL");
   assertThat(sql.queryForObject("SELECT COUNT(*) FROM giao_dich WHERE invoice_id=?",Long.class,lowInvoice)).isZero();
   assertThat(sql.queryForObject("SELECT COALESCE(SUM(amount),0) FROM report_giao_dich",java.math.BigDecimal.class)).isEqualByComparingTo(beforeRevenue);
  } finally {
   sql.update("UPDATE khoa_hoc SET tuition=? WHERE id=?",originalTuition,emptyCourse);
  }
  var studentInbox=body(mvc.perform(get("/api/notifications").session(student)).andReturn());assertThat(studentInbox.get("unread").asLong()).isGreaterThan(0);
  String resumeNotice=null;for(JsonNode item:studentInbox.get("items"))if(item.path("message").asText().contains("tiếp nhận yêu cầu học trở lại")){resumeNotice=item.path("id").asText();break;}
  assertThat(resumeNotice).isNotBlank();var otherInboxResponse=mvc.perform(get("/api/notifications").session(demoAdmin)).andReturn();ok(otherInboxResponse,200);
  var otherInbox=body(otherInboxResponse);assertThat(otherInbox.path("items").toString()).doesNotContain("tiếp nhận yêu cầu học trở lại");
  ok(mvc.perform(get("/api/work-queue/counts").param("role","ADMIN").session(demoAdmin)).andReturn(),200);
  ok(mvc.perform(get("/api/work-queue/counts").param("role","ADMIN").session(student)).andReturn(),403);
  ok(send(demoAdmin,"PUT","/api/notifications/"+resumeNotice+"/read",Map.of()),204);
  assertThat(sql.queryForObject("SELECT read_at IS NULL FROM thong_bao WHERE id=?",Boolean.class,Long.parseLong(resumeNotice.substring(6)))).isTrue();
  ok(send(student,"PUT","/api/notifications/"+resumeNotice+"/read",Map.of()),204);
  ok(send(student,"PUT","/api/notifications/read-all",Map.of()),204);
  assertThat(body(mvc.perform(get("/api/notifications").session(student)).andReturn()).get("unread").asLong()).isZero();
  assertThat(sql.queryForObject("SELECT COALESCE(SUM(amount),0) FROM report_giao_dich",java.math.BigDecimal.class)).isEqualByComparingTo(beforeRevenue);
  String cashStudent=sql.queryForObject("SELECT e.student_id FROM dang_ky_hoc e JOIN hoc_vien st ON st.id=e.student_id JOIN nguoi_dung u ON u.id=st.user_id WHERE e.class_id=? AND u.full_name LIKE '%Trượt%'",String.class,classId);
  var cash=send(training,"POST","/api/training/registrations/counter",Map.of("studentId",cashStudent,"courseId",emptyCourse,"preferredShift","MORNING","preferredDays",List.of(2,4,6),"method","CASH"));ok(cash,200);long cashCode=body(cash).get("orderCode").asLong();
  ok(send(training,"POST","/api/training/cash-handover/"+cashCode+"/receive",Map.of()),204);
  String cashInvoice=sql.queryForObject("SELECT invoice_id FROM don_thanh_toan WHERE order_code=?",String.class,cashCode);assertThat(sql.queryForObject("SELECT status FROM hoa_don WHERE id=?",String.class,cashInvoice)).isEqualTo("PAID");
  long batch=sql.queryForObject("SELECT order_code FROM cash_handover WHERE order_code=?",Long.class,cashCode);
  ok(send(accountant,"POST","/api/accounting/cash-handover/"+batch+"/confirm",Map.of("actualAmount",100000,"reason","Bàn giao tiền demo")),204);
  ok(send(accountant,"POST","/api/accounting/cash-handover/"+batch+"/confirm",Map.of("actualAmount",100000,"reason","Bàn giao tiền demo")),409);
  assertThat(sql.queryForObject("SELECT COUNT(*) FROM giao_dich WHERE invoice_id=? AND status='SUCCESS'",Long.class,cashInvoice)).isEqualTo(1);
  String cashPerson=sql.queryForObject("SELECT user_id FROM hoc_vien WHERE id=?",String.class,cashStudent),cashPhone="0004"+String.format("%08d",new java.security.SecureRandom().nextInt(100000000));
  String cashAccount=UUID.randomUUID().toString(),cashLogin="LocalQA!"+UUID.randomUUID().toString().replace("-","").substring(0,12);
  sql.update("UPDATE nguoi_dung SET phone=?,email=? WHERE id=?",cashPhone,"qa."+run+"@example.invalid",cashPerson);
  sql.update("INSERT INTO tai_khoan(id,user_id,username,password_hash,status) VALUES(?,?,?,?,'ACTIVE')",cashAccount,cashPerson,"qa.refund."+run,passwords.encode(cashLogin));
  sql.update("INSERT INTO tai_khoan_vai_tro(account_id,role_id) VALUES(?,'STUDENT')",cashAccount);sql.update("INSERT INTO demo_member(entity_type,entity_id,dataset_id) VALUES('ACCOUNT',?,?)",cashAccount,dataset);
  var cashStudentSession=login("qa.refund."+run,cashLogin);
  String cashEnrollment=sql.queryForObject("SELECT id FROM dang_ky_hoc WHERE student_id=? AND course_id=? AND status='PAID_PENDING_ASSIGNMENT' ORDER BY registered_at DESC LIMIT 1",String.class,cashStudent,emptyCourse);
  var cancel=send(cashStudentSession,"POST","/api/academics/student/requests",Map.of("enrollmentId",cashEnrollment,"kind","CANCEL","reason","QA hủy khóa sau khi thanh toán"));ok(cancel,200);String cancelId=body(cancel).get("id").asText();
  ok(send(cashStudentSession,"POST","/api/academics/student/requests",Map.of("enrollmentId",cashEnrollment,"kind","CANCEL","reason","QA gửi trùng")),409);
  ok(send(training,"PUT","/api/training/student-requests/"+cancelId,Map.of("approved",true,"note","QA duyệt hủy")),204);
  ok(mvc.perform(get("/api/payments/student-refunds").session(cashStudentSession)).andReturn(),403);
  var refundQueue=body(mvc.perform(get("/api/payments/student-refunds").session(accountant)).andReturn()).get("items");
  assertThat(refundQueue.toString()).contains(cancelId);
  ok(send(accountant,"POST","/api/payments/student-refunds/"+cancelId,Map.of("note","QA hoàn tiền","method","BANK_TRANSFER")),204);
  ok(send(accountant,"POST","/api/payments/student-refunds/"+cancelId,Map.of("note","QA hoàn tiền lặp","method","BANK_TRANSFER")),204);
  assertThat(sql.queryForObject("SELECT COUNT(*) FROM hoan_tien WHERE request_id=?",Long.class,cancelId)).isEqualTo(1);
  assertThat(sql.queryForObject("SELECT status FROM yeu_cau_hoc_vien WHERE id=?",String.class,cancelId)).isEqualTo("REFUNDED");
  assertThat(sql.queryForObject("SELECT amount FROM hoan_tien WHERE request_id=?",java.math.BigDecimal.class,cancelId)).isEqualByComparingTo("100000");
  assertThat(sql.queryForObject("SELECT COALESCE(SUM(amount),0) FROM report_giao_dich",java.math.BigDecimal.class)).isEqualByComparingTo(beforeRevenue);
  String resetPhone=credential(data,"STUDENT","phone"),resetAccount=sql.queryForObject("SELECT a.id FROM tai_khoan a JOIN nguoi_dung u ON u.id=a.user_id WHERE u.phone=?",String.class,resetPhone);
  var csrfResponse=mvc.perform(get("/api/auth/csrf")).andReturn();var csrfBody=body(csrfResponse);var anonymous=(MockHttpSession)csrfResponse.getRequest().getSession();
  String resetUsername=credential(data,"STUDENT","username");
  var forgot=mvc.perform(post("/api/auth/password/forgot").session(anonymous).header(csrfBody.get("headerName").asText(),csrfBody.get("token").asText()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("username",resetUsername)))).andReturn();ok(forgot,200);
  String resetUrl=sql.queryForObject("SELECT reset_url FROM demo_email_outbox WHERE account_id=? ORDER BY created_at DESC LIMIT 1",String.class,resetAccount);
  String resetToken=java.net.URI.create(resetUrl).getRawQuery().substring("reset_token=".length()),newPassword="Recovery!"+UUID.randomUUID().toString().replace("-","").substring(0,12);
  var reset=send(anonymous,"POST","/api/auth/password/reset",Map.of("token",resetToken,"newPassword",newPassword,"confirmPassword",newPassword));ok(reset,200);assertThat(body(reset).path("phone").asText()).isEqualTo(resetPhone);
  var recovered=login(resetUsername,newPassword);assertThat(body(mvc.perform(get("/api/auth/me").session(recovered)).andReturn()).get("username").asText()).isEqualTo(resetUsername);
  String output=System.getenv("DEMO_TEST_RESULT");if(output!=null)Files.writeString(Path.of(output),json.writerWithDefaultPrettyPrinter().writeValueAsString(data));
 }
}
