package vn.edu.center.service;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
@Service
public class DemoScopeService {
 private final JdbcTemplate sql;
 public DemoScopeService(JdbcTemplate sql){this.sql=sql;}
 public String dataset(String type,String id){
  if(id==null)return null;
  var rows=sql.queryForList("SELECT dataset_id FROM demo_member WHERE entity_type=? AND entity_id=?",String.class,type,id);
  return rows.isEmpty()?null:rows.getFirst();
 }
 public String actorDataset(){
  var auth=SecurityContextHolder.getContext().getAuthentication();
  if(auth==null || !auth.isAuthenticated())return null;
  var rows=sql.queryForList("SELECT d.dataset_id FROM demo_member d JOIN tai_khoan a ON a.id=d.entity_id JOIN nguoi_dung u ON u.id=a.user_id WHERE d.entity_type='ACCOUNT' AND a.username=?",String.class,auth.getName());
  return rows.isEmpty()?null:rows.getFirst();
 }
 public void actorTarget(String type,String id){
  String actor=actorDataset();
  if(actor!=null && !actor.equals(dataset(type,id)))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Tài khoản demo chỉ được thao tác trong bộ dữ liệu demo của mình.");
 }
 public void actorEnrollment(String id){
  String actor=actorDataset();if(actor==null)return;
  var students=sql.queryForList("SELECT student_id FROM dang_ky_hoc_phan WHERE id=?",String.class,id);
  if(students.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  actorTarget("STUDENT",students.getFirst());
 }
 public void actorInvoice(String id){
  if(actorDataset()==null)return;
  var students=sql.queryForList("SELECT student_id FROM hoa_don WHERE id=?",String.class,id);
  if(students.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  actorTarget("STUDENT",students.getFirst());
 }
 public void requirePair(String student,String course){
  actorTarget("STUDENT",student);actorTarget("COURSE",course);
  if(!Objects.equals(dataset("STUDENT",student),dataset("COURSE",course)))throw new ResponseStatusException(HttpStatus.CONFLICT,"Không thể đăng ký lẫn dữ liệu demo và dữ liệu thật.");
 }
 public void forbidDemoCreate(){if(actorDataset()!=null)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Tạo dữ liệu demo bằng chức năng Chuẩn bị bộ demo của Quản trị viên.");}
 public String scopeRead(String query,boolean financialReport){
  String actor=actorDataset();if(actor==null&&!financialReport)return query;
  if(actor!=null&&!actor.matches("[0-9a-fA-F-]{36}"))throw new ResponseStatusException(HttpStatus.FORBIDDEN);
  var entity=Map.of("hoc_vien","STUDENT","khoa_hoc","COURSE","lop_hoc","CLASS","phong_hoc","ROOM","nhan_vien","EMPLOYEE","tai_khoan","ACCOUNT");
  var matcher=java.util.regex.Pattern.compile("(?i)\\b(FROM|JOIN)\\s+(report_giao_dich|report_bien_nhan|report_hoan_tien|report_sepay|hoc_vien|khoa_hoc|lop_hoc|phong_hoc|nhan_vien|tai_khoan|dang_ky_hoc_phan|don_thanh_toan|hoa_don|gia_tri_bao_luu)\\b").matcher(query);
  var result=new StringBuffer();
  while(matcher.find()){
   String table=matcher.group(2),type=entity.getOrDefault(table,"STUDENT"),column=entity.containsKey(table)?"id":"student_id";
   String exists="EXISTS(SELECT 1 FROM demo_member scope_member WHERE scope_member.entity_type='"+type+"' AND scope_member.entity_id=scope_base."+column+(actor==null?"":" AND scope_member.dataset_id='"+actor+"'")+")";
   String source;
   if(table.startsWith("report_")){
    if(actor==null)continue;
    if(table.equals("report_sepay"))source="SELECT * FROM sepay_su_kien WHERE 1=0";
    else {
     String base=table.equals("report_giao_dich")?"giao_dich":table.equals("report_bien_nhan")?"bien_nhan_thanh_toan":"hoan_tien_demo";
     String owner=table.equals("report_bien_nhan")?"don_thanh_toan":"hoa_don";
     String link=table.equals("report_bien_nhan")?"scope_owner.order_code=scope_base.order_code":"scope_owner.id=scope_base.invoice_id";
     source="SELECT scope_base.* FROM "+base+" scope_base JOIN "+owner+" scope_owner ON "+link+" WHERE EXISTS(SELECT 1 FROM demo_member sm WHERE sm.entity_type='STUDENT' AND sm.entity_id=scope_owner.student_id AND sm.dataset_id='"+actor+"')";
    }
   }else source="SELECT scope_base.* FROM "+table+" scope_base WHERE "+(actor==null?"NOT ":"")+exists;
   String next=query.substring(matcher.end()).stripLeading();
   boolean hasAlias=next.matches("(?is)^(?!(WHERE|JOIN|LEFT|RIGHT|INNER|OUTER|CROSS|ORDER|GROUP|LIMIT|UNION|FOR|ON|HAVING)\\b)[A-Za-z_][A-Za-z0-9_]*.*");
   String replacement=matcher.group(1)+" ("+source+")"+(hasAlias?"":" "+table);
   matcher.appendReplacement(result,java.util.regex.Matcher.quoteReplacement(replacement));
  }
  matcher.appendTail(result);return result.toString();
 }
}
