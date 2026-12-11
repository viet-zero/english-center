package vn.edu.center.service;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DemoPreparationService {
 private final JdbcTemplate sql;private final PasswordEncoder passwords;private final CompletionTestModeService mode;
 private final BusinessTimeService time;private final CompletionService completion;private final DemoScopeService scope;
 public DemoPreparationService(JdbcTemplate sql,PasswordEncoder passwords,CompletionTestModeService mode,BusinessTimeService time,CompletionService completion,DemoScopeService scope){
  this.sql=sql;this.passwords=passwords;this.mode=mode;this.time=time;this.completion=completion;this.scope=scope;
 }
 private String id(){return UUID.randomUUID().toString();}
 private void member(String dataset,String type,String id){sql.update("INSERT INTO demo_member(entity_type,entity_id,dataset_id) VALUES(?,?,?)",type,id,dataset);}
 @Transactional
 public Map<String,Object> prepare(String employee){
  if(!mode.available() || !mode.enabled())throw new ResponseStatusException(HttpStatus.CONFLICT,"Bật chế độ Test trước khi chuẩn bị dữ liệu demo.");
  scope.forbidDemoCreate();
  String dataset=id(),tag=dataset.substring(0,6).toUpperCase(Locale.ROOT),password="Demo"+UUID.randomUUID().toString().replace("-","").substring(0,10)+"!2026";
  sql.update("INSERT INTO demo_dataset(id,name,created_by) VALUES(?,?,?)",dataset,"Bảo vệ đồ án "+tag,employee);
  var credentials=new ArrayList<Map<String,Object>>();var actors=new HashMap<String,String>();
  for(String role:List.of("ADMIN","TRAINING_STAFF","ACCOUNTANT","TEACHER","STUDENT")){
   String person=id(),account=id(),profile=id(),phone;
   do{phone="0002"+String.format("%08d",new java.security.SecureRandom().nextInt(100000000));}while(sql.queryForObject("SELECT COUNT(*) FROM nguoi_dung WHERE phone=?",Long.class,phone)>0);
   sql.update("INSERT INTO nguoi_dung(id,full_name,phone) VALUES(?,?,?)",person,"DEMO "+tag+" "+role,phone);
   sql.update("UPDATE nguoi_dung SET email=? WHERE id=?","demo."+tag+"."+role.toLowerCase(Locale.ROOT)+"@example.invalid",person);
   sql.update("INSERT INTO tai_khoan(id,user_id,username,password_hash,status,is_first_login) VALUES(?,?,?,?,'ACTIVE',0)",account,person,"demo."+tag+"."+role.toLowerCase(Locale.ROOT),passwords.encode(password));
   sql.update("INSERT INTO tai_khoan_vai_tro(account_id,role_id) VALUES(?,?)",account,role);member(dataset,"ACCOUNT",account);
   if(role.equals("STUDENT")){
    sql.update("INSERT INTO hoc_vien(id,user_id,student_code,entrance_score,entrance_grading_model,enrollment_date,status) VALUES(?,?,?,7,'GENERAL_10',?,'ACTIVE')",profile,person,"DEMO-HV-"+tag,LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")));member(dataset,"STUDENT",profile);
   }else{
    sql.update("INSERT INTO nhan_vien(id,user_id,employee_code,position,qualifications,hire_date,status) VALUES(?,?,?,?,?,?, 'ACTIVE')",profile,person,"DEMO-"+role.substring(0,2)+"-"+tag,role,"Dữ liệu trình diễn",LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")));member(dataset,"EMPLOYEE",profile);
   }
   actors.put(role,profile);credentials.add(Map.of("role",role,"phone",phone,"password",password));
  }
  var dates=new ArrayList<LocalDate>();var cursor=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusMonths(1);
  while(dates.size()<6){if(Set.of(DayOfWeek.MONDAY,DayOfWeek.WEDNESDAY,DayOfWeek.FRIDAY).contains(cursor.getDayOfWeek()))dates.add(cursor);cursor=cursor.plusDays(1);}
  var classes=new ArrayList<Map<String,Object>>();
  for(int index=0;index<5;index++){
   String model=index==1?"TOEIC_LR":index==2?"IELTS":"GENERAL_10",course=id(),module=id(),classId=id(),room=id();
   var classDates=index==3?dates.stream().map(d->d.minusWeeks(8)).toList():index==4?dates.stream().map(d->d.plusWeeks(3)).toList():dates;
   int threshold=index==1?550:index==2?6:5;String code="DEMO-"+tag+"-"+(index+1);
   member(dataset,"COURSE",course);member(dataset,"CLASS",classId);member(dataset,"ROOM",room);
   sql.update("INSERT INTO khoa_hoc(id,name,description,status,tuition,course_code,duration_hours,entry_score,pass_score,grading_model) VALUES(?,?,?,'ACTIVE',100000,?,18,?,?,?)",course,"DEMO "+tag+" · "+(index==3?"Chứng nhận":index==4?"Đăng ký và thanh toán":model),"Dữ liệu bảo vệ đồ án, tách khỏi báo cáo thật",code,model.equals("TOEIC_LR")?10:0,threshold,model);
   sql.update("INSERT INTO hoc_phan(id,course_id,name,sequence_number,tuition,duration_hours,status) VALUES(?,?,?,1,100000,18,'ACTIVE')",module,course,"Học phần trình diễn "+tag+" "+index);
   sql.update("INSERT INTO phong_hoc(id,name,capacity,status) VALUES(?,?,20,'AVAILABLE')",room,"Phòng DEMO "+tag+" "+index);
   String teacher=actors.get("TEACHER");
   // The fourth fixture has its own instructor so no real or demo room/teacher is double-booked.
   if(index==3){String profile=id(),person=id();sql.update("INSERT INTO nguoi_dung(id,full_name) VALUES(?,?)",person,"DEMO "+tag+" giảng viên mẫu chứng nhận");sql.update("INSERT INTO nhan_vien(id,user_id,employee_code,position,qualifications,status) VALUES(?,?,?,'Teacher','DEMO','ACTIVE')",profile,person,"DEMO-CERT-"+tag);member(dataset,"EMPLOYEE",profile);teacher=profile;}
   sql.update("INSERT INTO lop_hoc(id,module_id,teacher_id,class_code,start_date,end_date,max_students,status,grading_model,completion_pass_score,completion_attendance,final_only,midterm_weight) VALUES(?,?,?,?,?,?,20,'OPEN',?,?,0,1,0)",classId,module,teacher,code,classDates.getFirst(),classDates.getLast(),model,threshold);
   int hour=index==1?14:index==2?18:8;var start=LocalTime.of(hour,index==0||index==3?30:0);var end=start.plusHours(3);
   var lessons=new ArrayList<LocalDateTime[]>();
   for(var date:classDates){sql.update("INSERT INTO lich_hoc(id,class_id,room_id,lesson_date,start_time,end_time,status,booked_by) VALUES(?,?,?,?,?,?,'SCHEDULED',?)",id(),classId,room,date,start,end,employee);lessons.add(new LocalDateTime[]{date.atTime(start),date.atTime(end)});}
   var exams=new ArrayList<LocalDateTime[]>();String exam=null;
   if(index==2 || index==3){exam=id();var examStart=classDates.getLast().atTime(end.plusMinutes(15));var examEnd=examStart.plusHours(1);sql.update("INSERT INTO lich_thi(id,class_id,title,starts_at,ends_at,room,exam_kind) VALUES(?,?,'Thi cuối khóa',?,?,?,'FINAL')",exam,classId,examStart,examEnd,"Phòng DEMO "+tag+" "+index);exams.add(new LocalDateTime[]{examStart,examEnd});}
   String stage=index==0||index==4?"BEFORE":index==1?"START":"EXAMS_END";
   var clock=BusinessTimeService.milestone(stage,lessons,exams);
   sql.update("INSERT INTO demo_class_clock(class_id,dataset_id,business_now,stage,updated_by) VALUES(?,?,?,?,?)",classId,dataset,clock,stage,employee);
   int count=index==4?0:index==3?1:4;String mainEnrollment=null;
   for(int candidate=0;candidate<count;candidate++){
    String student;
    if(candidate==0)student=actors.get("STUDENT");else{student=id();String person=id();sql.update("INSERT INTO nguoi_dung(id,full_name) VALUES(?,?)",person,"DEMO "+tag+" "+index+" · "+(candidate==1?"Trượt":candidate==2?"Thiếu điểm":"Thiếu học phí"));sql.update("INSERT INTO hoc_vien(id,user_id,student_code,entrance_grading_model,status) VALUES(?,?,?,?,'ACTIVE')",student,person,"DEMO-"+tag+"-"+index+"-"+candidate,model);member(dataset,"STUDENT",student);}
    String enrollment=id(),invoice=id();if(candidate==0)mainEnrollment=enrollment;
    sql.update("INSERT INTO dang_ky_hoc_phan(id,student_id,class_id,course_id,applied_tuition,status,course_priced,preferred_shift,preferred_days,preferred_sessions) VALUES(?,?,?,?,100000,'CONFIRMED',1,?,'2,4,6',3)",enrollment,student,classId,course,index==1?"AFTERNOON":index==2?"EVENING":"MORNING");
    boolean paid=candidate!=3;
    sql.update("INSERT INTO hoa_don(id,student_id,total_due,total_paid,status) VALUES(?,?,100000,?,?)",invoice,student,paid?100000:0,paid?"PAID":"UNPAID");
    sql.update("INSERT INTO chi_tiet_hoa_don(id,invoice_id,enrollment_id,amount,total) VALUES(?,?,?,100000,100000)",id(),invoice,enrollment);
    if(paid)sql.update("INSERT INTO giao_dich(id,invoice_id,amount,method,reference_code,status) VALUES(?,?,100000,'BANK_TRANSFER',?,'SUCCESS')",id(),invoice,"DEMO-SEED-"+invoice);
    if(exam!=null && candidate!=2){
     BigDecimal score=BigDecimal.valueOf(candidate==1?3:index==2?7:8);
     if(index==2)sql.update("INSERT INTO diem_thi(exam_id,enrollment_id,score,listening,reading_score,writing,speaking) VALUES(?,?,?,?,?,?,?)",exam,enrollment,score,score,score,score,score);
     else sql.update("INSERT INTO diem_thi(exam_id,enrollment_id,score) VALUES(?,?,?)",exam,enrollment,score);
    }
   }
   if(index==3){completion.submitGrades(classId,teacher);completion.reviewGrades(classId,employee);completion.finalizeClass(classId,employee);completion.issue(classId,mainEnrollment,employee);}
   classes.add(Map.of("id",classId,"classCode",code,"model",model,"stage",stage));
  }
  return Map.of("datasetId",dataset,"name","Bảo vệ đồ án "+tag,"accounts",credentials,"classes",classes);
 }
 public List<Map<String,Object>> pendingPayments(){
  if(!mode.available())return List.of();
  String actor=scope.actorDataset();
  return sql.queryForList("""
   SELECT o.order_code AS orderCode,o.amount,u.full_name AS studentName,k.name AS courseName,o.created_at AS createdAt,
    o.checkout_expires_at AS expiresAt,d.dataset_id AS datasetId
   FROM don_thanh_toan o JOIN demo_member d ON d.entity_type='STUDENT' AND d.entity_id=o.student_id
   JOIN hoc_vien s ON s.id=o.student_id JOIN nguoi_dung u ON u.id=s.user_id LEFT JOIN khoa_hoc k ON k.id=o.course_id
   WHERE o.status='PENDING' AND o.provider IN ('SEPAY','COUNTER') AND o.link_id LIKE 'sepay-demo-%'
   """+(actor==null?"":" AND d.dataset_id=?")+" ORDER BY o.created_at DESC LIMIT 30",actor==null?new Object[]{}:new Object[]{actor});
 }
}
