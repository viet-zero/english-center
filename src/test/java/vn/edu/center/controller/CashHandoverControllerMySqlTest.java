package vn.edu.center.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import vn.edu.center.service.CurrentUserService;
import vn.edu.center.service.PaymentService;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@EnabledIfSystemProperty(named="cash.test.port",matches="[0-9]+")
class CashHandoverControllerMySqlTest {
    @Test
    void trainingReceiptCreatesAccountingHandoverAndAccountantConfirmsCustodyOnlyOnce() {
        String schema="cash_test_"+UUID.randomUUID().toString().replace("-","");
        String server="jdbc:mysql://127.0.0.1:"+System.getProperty("cash.test.port")+"/";
        var control=new JdbcTemplate(new DriverManagerDataSource(server,"root",System.getenv().getOrDefault("LOCAL_QA_MYSQL_PASSWORD","")));
        control.execute("CREATE DATABASE "+schema+" CHARACTER SET utf8mb4");
        try {
            var sql=new JdbcTemplate(new DriverManagerDataSource(server+schema,"root",System.getenv().getOrDefault("LOCAL_QA_MYSQL_PASSWORD","")));
            schema(sql);
            fixture(sql);
            var actor=new AtomicReference<>("training");
            var users=new CurrentUserService(null) {
                @Override public String employeeId(Principal principal) { return actor.get(); }
            };
            var payments=mock(PaymentService.class, org.mockito.Mockito.withSettings().mockMaker("mock-maker-subclass"));
            var controller=new CashHandoverController(sql,payments,users);
            Principal principal=()->"test-user";

            controller.receive(principal,101L);
            verify(payments).recordTrainingCash("invoice1","training",new BigDecimal("100.00"),"TRAINING-CASH-101");
            long id=sql.queryForObject("SELECT batch_id FROM cash_handover_batch",Long.class);
            assertThat(sql.queryForObject("SELECT created_by FROM cash_handover_batch WHERE batch_id=?",String.class,id)).isEqualTo("training");
            assertThat(sql.queryForObject("SELECT declared_total FROM cash_handover_batch WHERE batch_id=?",BigDecimal.class,id)).isEqualByComparingTo("100.00");
            assertThat(sql.queryForObject("SELECT COUNT(*) FROM cash_handover_batch_item WHERE batch_id=?",Integer.class,id)).isOne();
            assertThatThrownBy(()->controller.receive(principal,101L)).isInstanceOf(IllegalStateException.class);
            assertThat(sql.queryForObject("SELECT COUNT(*) FROM cash_handover_batch",Integer.class)).isOne();

            actor.set("accountant");
            assertThat(sql.queryForObject("SELECT COUNT(*) FROM cash_handover_cashbook",Integer.class)).isZero();

            assertThatThrownBy(()->controller.confirm(principal,id,new CashHandoverController.ConfirmRequest(
                    new BigDecimal("290.00")," "))).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("lý do");
            controller.confirm(principal,id,new CashHandoverController.ConfirmRequest(
                    new BigDecimal("290.00"),"Thiếu 10.000 đồng khi kiểm đếm"));
            assertThat(sql.queryForObject("SELECT COUNT(*) FROM cash_handover WHERE handed_to='accountant' AND handed_at IS NOT NULL",Integer.class)).isOne();
            assertThat(sql.queryForObject("SELECT amount FROM cash_handover_cashbook WHERE batch_id=?",BigDecimal.class,id)).isEqualByComparingTo("290.00");
            assertThat(sql.queryForObject("SELECT discrepancy_reason FROM cash_handover_batch WHERE batch_id=?",String.class,id))
                    .isEqualTo("Thiếu 10.000 đồng khi kiểm đếm");
            assertThat(sql.queryForObject("SELECT COUNT(*) FROM giao_dich",Integer.class)).isZero();
            assertThat(sql.queryForObject("SELECT COUNT(*) FROM cash_handover_cashbook",Integer.class)).isOne();
            assertThatThrownBy(()->controller.confirm(principal,id,new CashHandoverController.ConfirmRequest(
                    new BigDecimal("290.00"),"Lần nữa"))).isInstanceOf(IllegalStateException.class).hasMessageContaining("trước đó");
        } finally {
            control.execute("DROP DATABASE "+schema);
        }
    }

    private static void schema(JdbcTemplate sql) {
        sql.execute("CREATE TABLE nguoi_dung(id VARCHAR(36) PRIMARY KEY,full_name VARCHAR(150)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE nhan_vien(id VARCHAR(36) PRIMARY KEY,user_id VARCHAR(36),employee_code VARCHAR(30)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE hoc_vien(id VARCHAR(36) PRIMARY KEY,user_id VARCHAR(36)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE khoa_hoc(id VARCHAR(36) PRIMARY KEY,name VARCHAR(150)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE hoc_phan(id VARCHAR(36) PRIMARY KEY,course_id VARCHAR(36)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE lop_hoc(id VARCHAR(36) PRIMARY KEY,module_id VARCHAR(36)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE hoa_don(id VARCHAR(36) PRIMARY KEY,invoice_number BIGINT,total_due DECIMAL(15,2),total_paid DECIMAL(15,2),status VARCHAR(20)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE don_thanh_toan(order_code BIGINT PRIMARY KEY,invoice_id VARCHAR(36),student_id VARCHAR(36),course_id VARCHAR(36),class_id VARCHAR(36),status VARCHAR(30),provider VARCHAR(10),checkout_url VARCHAR(512),transfer_reported_at DATETIME,created_at DATETIME) ENGINE=InnoDB");
        sql.execute("CREATE TABLE giao_dich(id VARCHAR(36) PRIMARY KEY,invoice_id VARCHAR(36),amount DECIMAL(15,2),method VARCHAR(20),status VARCHAR(20),collected_by VARCHAR(36)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE cash_handover(order_code BIGINT PRIMARY KEY,received_by VARCHAR(36),received_at DATETIME,handed_to VARCHAR(36),handed_at DATETIME) ENGINE=InnoDB");
        sql.execute("CREATE TABLE cash_handover_batch(batch_id BIGINT AUTO_INCREMENT PRIMARY KEY,created_by VARCHAR(36),created_at DATETIME DEFAULT CURRENT_TIMESTAMP,status VARCHAR(20) DEFAULT 'PENDING',declared_total DECIMAL(15,2),actual_received_total DECIMAL(15,2),discrepancy_reason VARCHAR(1000),confirmed_by VARCHAR(36),confirmed_at DATETIME,legacy_order_code BIGINT) ENGINE=InnoDB");
        sql.execute("CREATE TABLE cash_handover_batch_item(batch_id BIGINT,order_code BIGINT,invoice_id VARCHAR(36),amount DECIMAL(15,2),PRIMARY KEY(batch_id,order_code),UNIQUE(order_code)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE cash_handover_cashbook(entry_id BIGINT AUTO_INCREMENT PRIMARY KEY,batch_id BIGINT UNIQUE,amount DECIMAL(15,2),recorded_by VARCHAR(36),recorded_at DATETIME DEFAULT CURRENT_TIMESTAMP) ENGINE=InnoDB");
    }

    private static void fixture(JdbcTemplate sql) {
        sql.update("INSERT INTO nguoi_dung VALUES ('train-user','Training'),('account-user','Accountant'),('student1-user','Learner One'),('student2-user','Learner Two'),('student3-user','Learner Three')");
        sql.update("INSERT INTO nhan_vien VALUES ('training','train-user','TR-01'),('accountant','account-user','AC-01')");
        sql.update("INSERT INTO hoc_vien VALUES ('student1','student1-user'),('student2','student2-user'),('student3','student3-user')");
        sql.update("INSERT INTO khoa_hoc VALUES ('course','English Course')");
        sql.update("INSERT INTO hoa_don VALUES ('invoice1',11,100,0,'UNPAID'),('invoice2',12,200,0,'UNPAID'),('invoice3',13,300,0,'UNPAID')");
        sql.update("INSERT INTO don_thanh_toan(order_code,invoice_id,student_id,course_id,status,provider,created_at) VALUES "
                + "(101,'invoice1','student1','course','PENDING','COUNTER',CURRENT_TIMESTAMP),"
                + "(102,'invoice2','student2','course','PENDING','COUNTER',CURRENT_TIMESTAMP),"
                + "(103,'invoice3','student3','course','PAID_PENDING_ASSIGNMENT','SEPAY',CURRENT_TIMESTAMP)");
        sql.update("INSERT INTO cash_handover VALUES (101,NULL,NULL,NULL,NULL),(102,NULL,NULL,NULL,NULL),(103,NULL,NULL,NULL,NULL)");
    }
}
