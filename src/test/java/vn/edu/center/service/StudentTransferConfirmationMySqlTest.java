package vn.edu.center.service;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.*;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@EnabledIfSystemProperty(named="identity.test.port",matches="[0-9]+")
class StudentTransferConfirmationMySqlTest {
    @Autowired JdbcTemplate sql;
    @Autowired MockMvc web;
    @Autowired AccountDetailsService accounts;
    @Autowired PasswordEncoder passwords;
    @Autowired EnrollmentService enrollments;
    @Autowired WorkQueueService queues;
    @Autowired SePayWebhookService webhooks;
    @Autowired PaymentService payments;
    @Autowired AccountingService accounting;
    @Autowired StaffEnrollmentService placements;
    String student,other,course,username,trainingUser;
    long code;

    @BeforeEach void fixture() {
        // The runner uses an entirely new local MySQL process; the test is gated by its port.
        String jdbc=System.getenv().getOrDefault("SPRING_DATASOURCE_URL","");
        assertThat(jdbc).startsWith("jdbc:mysql://127.0.0.1:"+System.getProperty("identity.test.port")+"/red_english_installqa_");
        student=person("STUDENT");other=person("STUDENT");
        username="transfer."+student;trainingUser=person("TRAINING_STAFF");
        course=UUID.randomUUID().toString();
        sql.update("INSERT INTO khoa_hoc(id,name,tuition,duration_hours,pass_score) VALUES(?, 'Transfer QA',100000,24,5)",course);
        code=1_000_000_000_000L+Math.floorMod(UUID.randomUUID().getLeastSignificantBits(),1_000_000_000_000L);
        sql.update("""
                INSERT INTO don_thanh_toan(order_code,student_id,course_id,amount,tuition_amount,provider,link_id,
                  checkout_url,receiving_account,preferred_shift,preferred_days,checkout_expires_at)
                VALUES(?,?,?,100000,100000,'SEPAY',?,?,'0123456789','MORNING','2,4,6',TIMESTAMPADD(MINUTE,5,CURRENT_TIMESTAMP(6)))
                """,code,student,course,"sepay-"+code,"https://vietqr.app/img?des=EC"+code);
    }
    private String person(String role) {
        String id=UUID.randomUUID().toString();
        sql.update("INSERT INTO nguoi_dung(id,full_name) VALUES(?, 'Transfer QA')",id);
        sql.update("INSERT INTO tai_khoan(id,user_id,username,password_hash,is_first_login) VALUES(?,?,?,?,FALSE)",
                id,id,"transfer."+id,passwords.encode("TransferFixture2026!"));
        sql.update("INSERT INTO tai_khoan_vai_tro(account_id,role_id) VALUES(?,?)",id,role);
        if(role.equals("STUDENT"))sql.update("INSERT INTO hoc_vien(id,user_id,student_code) VALUES(?,?,?)",id,id,"QA"+id.substring(0,8));
        return id;
    }
    private void click(String login,int expected) throws Exception {
        web.perform(authenticatedPost(login))
                .andExpect(status().is(expected));
    }
    private MockHttpServletRequestBuilder authenticatedPost(String login) throws Exception {
        var json=new ObjectMapper();
        var first=web.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        var token=json.readTree(first.getResponse().getContentAsString());
        var logged=web.perform(post("/api/auth/login").session((MockHttpSession)first.getRequest().getSession())
                .header(token.get("headerName").asText(),token.get("token").asText())
                .param("username",login).param("password","TransferFixture2026!"))
                .andExpect(status().isNoContent()).andReturn();
        var session=(MockHttpSession)logged.getRequest().getSession();
        var fresh=web.perform(get("/api/auth/csrf").session(session)).andExpect(status().isOk()).andReturn();
        token=json.readTree(fresh.getResponse().getContentAsString());
        return post("/api/enrollments/checkout/"+code+"/report-transfer").session(session)
                .header(token.get("headerName").asText(),token.get("token").asText());
    }
    private long count(String table){return sql.queryForObject("SELECT COUNT(*) FROM "+table+" WHERE "+switch(table){
        case "giao_dich" -> "invoice_id=(SELECT invoice_id FROM don_thanh_toan WHERE order_code="+code+")";
        case "dang_ky_hoc","hoa_don" -> "student_id='"+student+"'";
        default -> "order_code="+code;
    },Long.class);}
    private BigDecimal revenue() {
        var today=java.time.LocalDate.now();
        var summary=(java.util.Map<?,?>)accounting.revenue(today.minusDays(1),today.plusDays(1)).get("summary");
        return (BigDecimal)summary.get("received");
    }
    @Test void clickCreditsTuitionAndNotifiesPlacementImmediately() throws Exception {
        long before=queues.counts("TRAINING_STAFF",null,null).get("placement");
        BigDecimal revenueBefore=revenue();
        web.perform(authenticatedPost(username))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAID_PENDING_ASSIGNMENT"));
        assertThat(count("hoa_don")).isEqualTo(1);assertThat(count("dang_ky_hoc")).isEqualTo(1);
        assertThat(count("giao_dich")).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT total_paid FROM hoa_don WHERE student_id=?",BigDecimal.class,student)).isEqualByComparingTo("100000");
        assertThat(enrollments.tuitionSummary(student).get("paid").toString()).isEqualTo("100000.00");
        assertThat(queues.counts("TRAINING_STAFF",null,null).get("placement")).isEqualTo(before+1);
        assertThat(placements.placementCounts()).anySatisfy(row->{
            assertThat(row.get("courseId")).isEqualTo(course);
            assertThat(((Number)row.get("pending")).longValue()).isEqualTo(1);
        });
        assertThat(revenue()).isEqualByComparingTo(revenueBefore.add(new BigDecimal("100000")));
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM thong_bao WHERE recipient_user_id=? AND type='PLACEMENT'",Long.class,trainingUser)).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT reference_code FROM giao_dich WHERE invoice_id=(SELECT invoice_id FROM don_thanh_toan WHERE order_code=?)",String.class,code)).isEqualTo("SELF-CONFIRMED-"+code);
    }
    @Test void repeatedClicksDoNotDuplicateMoneyEnrollmentOrNotices() throws Exception {
        click(username,200);click(username,200);click(username,200);
        assertThat(count("hoa_don")).isEqualTo(1);assertThat(count("dang_ky_hoc")).isEqualTo(1);
        assertThat(count("giao_dich")).isEqualTo(1);assertThat(count("bien_nhan_thanh_toan")).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM thong_bao WHERE recipient_user_id=? AND type='PLACEMENT'",Long.class,trainingUser)).isEqualTo(1);
    }
    @Test void previouslyReportedOrderCanBeConfirmedWithoutWaitingForSePay() throws Exception {
        sql.update("UPDATE don_thanh_toan SET transfer_reported_at=CURRENT_TIMESTAMP,checkout_expires_at=TIMESTAMPADD(DAY,-1,CURRENT_TIMESTAMP) WHERE order_code=?",code);
        click(username,200);assertThat(count("giao_dich")).isEqualTo(1);
    }
    @Test void cashStillRequiresStaffAndAccountant() throws Exception {
        sql.update("UPDATE don_thanh_toan SET provider='COUNTER',checkout_url=NULL,link_id=NULL WHERE order_code=?",code);
        sql.update("INSERT INTO cash_handover(order_code,declared_amount) VALUES(?,100000)",code);
        web.perform(authenticatedPost(username)).andExpect(status().is4xxClientError());
        assertThat(sql.queryForObject("SELECT status FROM don_thanh_toan WHERE order_code=?",String.class,code)).isEqualTo("PENDING");
        assertThat(count("hoa_don")).isZero();assertThat(count("dang_ky_hoc")).isZero();
    }
    @Test void otherStudentCannotConfirmThisOrder() throws Exception {
        click("transfer."+other,404);assertThat(count("hoa_don")).isZero();
    }
    @Test void expiredUnreportedCheckoutDoesNotCreditMoney() throws Exception {
        sql.update("UPDATE don_thanh_toan SET checkout_expires_at=TIMESTAMPADD(DAY,-1,CURRENT_TIMESTAMP) WHERE order_code=?",code);
        web.perform(authenticatedPost(username)).andExpect(status().is4xxClientError());
        assertThat(count("hoa_don")).isZero();
    }
    @Test void laterBankEventDoesNotCreditDeclaredPaymentAgain() throws Exception {
        click(username,200);
        BigDecimal declaredRevenue=revenue();
        var event=new SePayWebhookService.Event(code,"0123456789","in",new BigDecimal("100000"),"EC"+code,"EC"+code,"BANK-QA-"+code);
        webhooks.accept(event);webhooks.accept(event);
        assertThat(count("giao_dich")).isEqualTo(1);assertThat(count("bien_nhan_thanh_toan")).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT resolution_note FROM bien_nhan_thanh_toan WHERE order_code=?",String.class,code)).contains("SEPAY-"+code);
        assertThat(sql.queryForObject("SELECT status FROM sepay_su_kien WHERE transaction_id=?",String.class,code)).isEqualTo("PROCESSED");
        assertThat(revenue()).isEqualByComparingTo(declaredRevenue);
        // Another distinct incoming transfer is a real overpayment to reconcile.
        webhooks.accept(new SePayWebhookService.Event(code+1,"0123456789","in",new BigDecimal("100000"),"EC"+code,"EC"+code,"BANK-QA-EXTRA"));
        assertThat(count("giao_dich")).isEqualTo(1);assertThat(count("bien_nhan_thanh_toan")).isEqualTo(2);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM bien_nhan_thanh_toan WHERE order_code=? AND reason IS NOT NULL",Long.class,code)).isEqualTo(1);
    }
    @Test void archivedNonBusinessHistoryIsPreservedButExcludedFromRevenue() throws Exception {
        BigDecimal before=revenue();click(username,200);
        assertThat(revenue()).isEqualByComparingTo(before.add(new BigDecimal("100000")));
        sql.update("UPDATE hoc_vien SET reporting_excluded=TRUE WHERE id=?",student);
        assertThat(revenue()).isEqualByComparingTo(before);
        assertThat(count("giao_dich")).isEqualTo(1);assertThat(count("hoa_don")).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT total_paid FROM hoa_don WHERE student_id=?",BigDecimal.class,student)).isEqualByComparingTo("100000");
    }
    @Test void placementOverviewCountsRegistrationsSeparatelyFromReservationsAndShowsUnspecifiedShift() {
        String teacher=person("TEACHER"),room=UUID.randomUUID().toString(),course2=UUID.randomUUID().toString();
        sql.update("INSERT INTO nhan_vien(id,user_id,employee_code) VALUES(?,?,?)",teacher,teacher,"NV"+teacher.substring(0,8));
        sql.update("INSERT INTO phong_hoc(id,name,capacity) VALUES(?, 'Placement statistics QA',5)",room);
        sql.update("INSERT INTO khoa_hoc(id,name,tuition,duration_hours,pass_score) VALUES(?, 'Second course QA',100000,24,5)",course2);
        String morning=placementClass(course,teacher,room,"08:30:00","11:30:00");
        String evening=placementClass(course2,teacher,room,"18:00:00","20:00:00");
        // One person enrolled in two courses occupies two actual placements.
        for(var pair:java.util.List.of(new String[]{course,morning},new String[]{course2,evening})) {
            sql.update("INSERT INTO dang_ky_hoc(id,student_id,course_id,class_id,status,applied_tuition) VALUES(?,?,?,?,'CONFIRMED',100000)",
                    UUID.randomUUID().toString(),student,pair[0],pair[1]);
        }
        String reservation=person("STUDENT");
        sql.update("INSERT INTO dang_ky_hoc(id,student_id,course_id,class_id,status,applied_tuition) VALUES(?,?,?,?,'PENDING_PAYMENT',100000)",
                UUID.randomUUID().toString(),reservation,course,morning);
        sql.update("UPDATE don_thanh_toan SET student_id=? WHERE order_code=?",other,code);
        enrollments.reportTransfer(other,code);
        sql.update("UPDATE dang_ky_hoc SET preferred_shift=NULL WHERE student_id=?",other);
        var overview=placements.placementOverview();
        var totals=(java.util.Map<?,?>)overview.get("totals");
        assertThat(((Number)totals.get("waiting")).longValue()).isEqualTo(1);
        assertThat(((Number)totals.get("classes")).longValue()).isEqualTo(2);
        assertThat(((Number)totals.get("assigned")).longValue()).isEqualTo(2);
        assertThat(((Number)totals.get("seats")).longValue()).isEqualTo(7);
        @SuppressWarnings("unchecked")
        var waiting=(java.util.List<java.util.Map<String,Object>>)overview.get("waiting");
        assertThat(waiting).anySatisfy(row->{
            assertThat(row.get("shift")).isNull();
            assertThat(((Number)row.get("total")).longValue()).isEqualTo(1);
        });
        sql.update("UPDATE lop_hoc SET status='CLOSED' WHERE id=?",morning);
        var closedTotals=(java.util.Map<?,?>)placements.placementOverview().get("totals");
        assertThat(((Number)closedTotals.get("seats")).longValue()).isEqualTo(4);
        assertThat(((Number)closedTotals.get("assigned")).longValue()).isEqualTo(2);
    }
    private String placementClass(String courseId,String teacher,String room,String from,String to) {
        String id=UUID.randomUUID().toString();
        sql.update("INSERT INTO lop_hoc(id,course_id,teacher_id,class_code,start_date,end_date,max_students) VALUES(?,?,?,?,TIMESTAMPADD(DAY,5,CURRENT_DATE),TIMESTAMPADD(DAY,35,CURRENT_DATE),5)",
                id,courseId,teacher,"QA"+id.substring(0,8));
        sql.update("INSERT INTO lich_hoc(id,class_id,room_id,lesson_date,start_time,end_time) VALUES(?,?,?,TIMESTAMPADD(DAY,5,CURRENT_DATE),?,?)",
                UUID.randomUUID().toString(),id,room,from,to);
        return id;
    }

    @Test void classClockUsesCurrentVietnamTimeAndHasNoOverrideColumns() {
        String teacher=person("TEACHER"),classId=UUID.randomUUID().toString();
        sql.update("INSERT INTO nhan_vien(id,user_id,employee_code) VALUES(?,?,?)",teacher,teacher,"NV"+teacher.substring(0,8));
        sql.update("INSERT INTO lop_hoc(id,course_id,teacher_id,class_code,start_date,end_date,max_students) VALUES(?,?,?, ?,CURRENT_DATE,TIMESTAMPADD(DAY,30,CURRENT_DATE),20)",classId,course,teacher,"QA"+classId.substring(0,8));
        var row=sql.queryForMap("SELECT * FROM class_business_time WHERE class_id=?",classId);
        assertThat(row.keySet()).containsExactlyInAnyOrder("class_id","business_now");
        assertThat(sql.queryForObject("SELECT ABS(TIMESTAMPDIFF(SECOND,business_now,UTC_TIMESTAMP()+INTERVAL 7 HOUR)) FROM class_business_time WHERE class_id=?",Long.class,classId)).isLessThanOrEqualTo(1);
    }

    @Test void counterTransferCreditsOnlyOutstandingTuitionAndNotifiesPlacementImmediately() {
        sql.update("DELETE FROM don_thanh_toan WHERE order_code=?",code);
        var order=enrollments.createRetentionOrder(student,course,null,new BigDecimal("25000"));code=order.orderCode();
        sql.update("UPDATE don_thanh_toan SET checkout_url=?,receiving_account='0123456789',link_id=? WHERE order_code=?","https://vietqr.app/img?des=EC"+code,"sepay-"+code,code);
        BigDecimal before=revenue();
        assertThat(payments.reportCounterTransfer(code).status()).isEqualTo("PAID_PENDING_ASSIGNMENT");
        assertThat(payments.reportCounterTransfer(code).status()).isEqualTo("PAID_PENDING_ASSIGNMENT");
        assertThat(count("giao_dich")).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT total_paid FROM hoa_don WHERE id=?",BigDecimal.class,order.invoiceId())).isEqualByComparingTo("75000");
        assertThat(revenue()).isEqualByComparingTo(before.add(new BigDecimal("75000")));
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM thong_bao WHERE recipient_user_id=? AND type='PLACEMENT'",Long.class,trainingUser)).isEqualTo(1);
        var event=new SePayWebhookService.Event(code,"0123456789","in",new BigDecimal("75000"),"EC"+code,"EC"+code,"COUNTER-BANK-QA");
        webhooks.accept(event);webhooks.accept(event);
        assertThat(count("giao_dich")).isEqualTo(1);
        assertThat(revenue()).isEqualByComparingTo(before.add(new BigDecimal("75000")));
        assertThat(sql.queryForObject("SELECT status FROM sepay_su_kien WHERE transaction_id=?",String.class,code)).isEqualTo("PROCESSED");
        webhooks.accept(new SePayWebhookService.Event(code+1,"0123456789","in",new BigDecimal("75000"),"EC"+code,"EC"+code,"COUNTER-BANK-EXTRA"));
        assertThat(count("giao_dich")).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT status FROM sepay_su_kien WHERE transaction_id=?",String.class,code+1)).isEqualTo("UNMATCHED");
    }

}
