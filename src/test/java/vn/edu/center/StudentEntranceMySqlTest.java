package vn.edu.center;

import static org.assertj.core.api.Assertions.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.center.service.EnrollmentService;

/** Uses only the existing, isolated local restore on the explicit test port; each normal case rolls back. */
@EnabledIfSystemProperty(named="room.test.port",matches="33342")
@SpringBootTest(properties={"sepay.account-number=0000000000","sepay.bank=TEST"})
@Transactional(isolation=Isolation.READ_COMMITTED)
class StudentEntranceMySqlTest {
    @DynamicPropertySource static void localOnly(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url",()->"jdbc:mysql://127.0.0.1:33342/red_english_restore_trial_20261223?serverTimezone=Asia/Ho_Chi_Minh");
        properties.add("spring.datasource.username",()->"root");
        properties.add("spring.datasource.password",()->"");
    }
    @Autowired JdbcTemplate sql;
    @Autowired EnrollmentService enrollments;

    private String fixture(String model,String threshold) {
        String id="entry-"+UUID.randomUUID().toString().substring(0,20);
        sql.update("INSERT INTO nguoi_dung(id,full_name) VALUES(?,'Entrance test')",id);
        sql.update("INSERT INTO hoc_vien(id,user_id,student_code) VALUES(?,?,?)",id,id,id);
        sql.update("INSERT INTO khoa_hoc(id,name,tuition,grading_model,entry_score) VALUES(?,?,2000,?,?)",id,"Entrance test "+id,model,new BigDecimal(threshold));
        return id;
    }
    private EnrollmentService.Checkout register(String id,String score,boolean cash) {
        return enrollments.openStudentPayment(id,id,null,null,"MORNING",Set.of(2,4,6),cash,score==null?null:new BigDecimal(score));
    }
    @Test void savesOwnScoreWithServerDerivedScaleForBothPaymentPaths() {
        for(boolean cash:List.of(false,true))for(String model:List.of("GENERAL_10","IELTS","TOEIC_LR")) {
            String score=model.equals("TOEIC_LR")?"500":model.equals("IELTS")?"6.5":"3.25";
            String id=fixture(model,model.equals("TOEIC_LR")?"450":"2");
            var order=register(id,score,cash);
            assertThat(sql.queryForObject("SELECT entrance_score FROM hoc_vien WHERE id=?",BigDecimal.class,id)).isEqualByComparingTo(score);
            assertThat(sql.queryForObject("SELECT entrance_grading_model FROM hoc_vien WHERE id=?",String.class,id)).isEqualTo(model);
            assertThat(order.amount()).isEqualTo(2000);
            assertThat(order.status()).isEqualTo("PENDING");
            assertThat(sql.queryForObject("SELECT COUNT(*) FROM don_thanh_toan WHERE order_code=? AND student_id=?",Integer.class,order.orderCode(),id)).isOne();
        }
    }
    @Test void rejectsMissingBelowThresholdOutOfRangeAndWrongStepsBeforeCreatingAnyOrder() {
        for(String model:List.of("GENERAL_10","IELTS","TOEIC_LR")) {
            String id=fixture(model,model.equals("TOEIC_LR")?"450":"2");
            var invalid=model.equals("TOEIC_LR")?Arrays.asList(null,"-5","0","440","503","995"):model.equals("IELTS")?Arrays.asList(null,"-1","1.5","6.3","9.5"):Arrays.asList(null,"-1","1","11","2.001");
            for(String score:invalid)for(boolean cash:List.of(false,true)) {
                assertThatThrownBy(()->register(id,score,cash)).isInstanceOf(IllegalArgumentException.class);
                assertThat(sql.queryForObject("SELECT entrance_score FROM hoc_vien WHERE id=?",BigDecimal.class,id)).isNull();
                assertThat(sql.queryForObject("SELECT COUNT(*) FROM don_thanh_toan WHERE student_id=?",Integer.class,id)).isZero();
                assertThat(sql.queryForObject("SELECT COUNT(*) FROM hoa_don WHERE student_id=?",Integer.class,id)).isZero();
            }
        }
    }
    @Test void optionalScoreCanBeOmittedWhenNoEntranceThresholdExists() {
        String id=fixture("GENERAL_10","0");
        assertThat(register(id,null,false).amount()).isEqualTo(2000);
        assertThat(sql.queryForObject("SELECT entrance_score FROM hoc_vien WHERE id=?",BigDecimal.class,id)).isNull();
    }
    @Test void savedScoreFromAnotherScaleCannotSatisfyThisCoursesThreshold() {
        String id=fixture("IELTS","5");
        sql.update("UPDATE hoc_vien SET entrance_score=8,entrance_grading_model='GENERAL_10' WHERE id=?",id);
        assertThatThrownBy(()->register(id,null,false)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test
    @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void laterCheckoutFailureRollsBackProfileScoreToo() {
        String id=fixture("GENERAL_10","2");
        try {
            sql.update("UPDATE hoc_vien SET entrance_score=2 WHERE id=?",id);
            sql.update("UPDATE khoa_hoc SET tuition=0 WHERE id=?",id);
            assertThatThrownBy(()->register(id,"8",false)).isInstanceOf(IllegalStateException.class);
            assertThat(sql.queryForObject("SELECT entrance_score FROM hoc_vien WHERE id=?",BigDecimal.class,id)).isEqualByComparingTo("2");
            assertThat(sql.queryForObject("SELECT COUNT(*) FROM don_thanh_toan WHERE student_id=?",Integer.class,id)).isZero();
        } finally {
            sql.update("DELETE FROM hoc_vien WHERE id=?",id);
            sql.update("DELETE FROM nguoi_dung WHERE id=?",id);
            sql.update("DELETE FROM khoa_hoc WHERE id=?",id);
        }
    }
}
