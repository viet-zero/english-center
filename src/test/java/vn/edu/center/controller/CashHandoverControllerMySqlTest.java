package vn.edu.center.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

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

@EnabledIfSystemProperty(named="cash.test.port",matches="[0-9]+")
class CashHandoverControllerMySqlTest {
    @Test
    void trainingReceiptAndAccountantConfirmationAreRecordedPerOrderWithoutNewRevenue() {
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
            var payments=mock(PaymentService.class,org.mockito.Mockito.withSettings().mockMaker("mock-maker-subclass"));
            var controller=new CashHandoverController(sql,payments,users);
            Principal principal=()->"test-user";

            controller.receive(principal,101L);
            verify(payments).recordTrainingCash("invoice1","training",new BigDecimal("100.00"),"TRAINING-CASH-101");
            assertThat(sql.queryForObject("SELECT received_by FROM cash_handover WHERE order_code=101",String.class)).isEqualTo("training");
            assertThat(sql.queryForObject("SELECT declared_amount FROM cash_handover WHERE order_code=101",BigDecimal.class)).isEqualByComparingTo("100.00");
            assertThatThrownBy(()->controller.receive(principal,101L)).isInstanceOf(IllegalStateException.class);

            actor.set("accountant");
            assertThat(controller.accounting()).singleElement().satisfies(row -> {
                assertThat(row.get("orderCode")).isEqualTo(101L);
                assertThat(row.get("status")).isEqualTo("PENDING");
                var items=(java.util.List<?>)row.get("items");
                assertThat(items).hasSize(1);
                assertThat(((java.util.Map<?,?>)items.getFirst()).get("invoiceId")).isEqualTo("invoice1");
            });
            assertThatThrownBy(()->controller.confirm(principal,101L,new CashHandoverController.ConfirmRequest(
                    new BigDecimal("90.00")," "))).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("lý do");
            controller.confirm(principal,101L,new CashHandoverController.ConfirmRequest(
                    new BigDecimal("90.00"),"Thiếu 10.000 đồng khi kiểm đếm"));
            assertThat(sql.queryForObject("SELECT handed_to FROM cash_handover WHERE order_code=101",String.class)).isEqualTo("accountant");
            assertThat(sql.queryForObject("SELECT actual_handed_amount FROM cash_handover WHERE order_code=101",BigDecimal.class)).isEqualByComparingTo("90.00");
            assertThat(sql.queryForObject("SELECT discrepancy_reason FROM cash_handover WHERE order_code=101",String.class))
                    .isEqualTo("Thiếu 10.000 đồng khi kiểm đếm");
            assertThat(sql.queryForObject("SELECT COUNT(*) FROM giao_dich",Integer.class)).isZero();
            assertThatThrownBy(()->controller.confirm(principal,101L,new CashHandoverController.ConfirmRequest(
                    new BigDecimal("90.00"),"Lần nữa"))).isInstanceOf(IllegalStateException.class).hasMessageContaining("trước đó");
            sql.execute("CREATE TABLE demo_member(entity_type VARCHAR(20),entity_id VARCHAR(36),dataset_id VARCHAR(36))");
            sql.execute("CREATE TABLE tai_khoan(id VARCHAR(36),user_id VARCHAR(36),username VARCHAR(100))");
            sql.update("INSERT INTO tai_khoan VALUES ('demo-account','account-user','demo-accountant')");
            sql.update("INSERT INTO demo_member VALUES ('ACCOUNT','demo-account','00000000-0000-0000-0000-000000000001')");
            org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("demo-accountant","unused",
                            java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ACCOUNTANT"))));
            try {
                assertThat(controller.accounting()).isEmpty();
                assertThat((java.util.List<?>)controller.training(principal).get("pending")).isEmpty();
            } finally {
                org.springframework.security.core.context.SecurityContextHolder.clearContext();
            }
        } finally {
            control.execute("DROP DATABASE "+schema);
        }
    }

    private static void schema(JdbcTemplate sql) {
        sql.execute("CREATE TABLE nguoi_dung(id VARCHAR(36) PRIMARY KEY,full_name VARCHAR(150)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE nhan_vien(id VARCHAR(36) PRIMARY KEY,user_id VARCHAR(36),employee_code VARCHAR(30)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE hoc_vien(id VARCHAR(36) PRIMARY KEY,user_id VARCHAR(36)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE khoa_hoc(id VARCHAR(36) PRIMARY KEY,name VARCHAR(150),status VARCHAR(20)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE lop_hoc(id VARCHAR(36) PRIMARY KEY,course_id VARCHAR(36)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE hoa_don(id VARCHAR(36) PRIMARY KEY,student_id VARCHAR(36),invoice_number BIGINT,total_due DECIMAL(15,2),total_paid DECIMAL(15,2)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE don_thanh_toan(order_code BIGINT PRIMARY KEY,invoice_id VARCHAR(36),student_id VARCHAR(36),course_id VARCHAR(36),class_id VARCHAR(36),status VARCHAR(30),provider VARCHAR(10),checkout_url VARCHAR(512),transfer_reported_at DATETIME,created_at DATETIME) ENGINE=InnoDB");
        sql.execute("CREATE TABLE giao_dich(id VARCHAR(36) PRIMARY KEY,invoice_id VARCHAR(36),amount DECIMAL(15,2),method VARCHAR(20),status VARCHAR(20),collected_by VARCHAR(36)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE cash_handover(order_code BIGINT PRIMARY KEY,received_by VARCHAR(36),received_at DATETIME,handed_to VARCHAR(36),handed_at DATETIME,declared_amount DECIMAL(15,2),actual_handed_amount DECIMAL(15,2),discrepancy_reason VARCHAR(1000)) ENGINE=InnoDB");
    }

    private static void fixture(JdbcTemplate sql) {
        sql.update("INSERT INTO nguoi_dung VALUES ('train-user','Training'),('account-user','Accountant'),('student1-user','Learner One')");
        sql.update("INSERT INTO nhan_vien VALUES ('training','train-user','TR-01'),('accountant','account-user','AC-01')");
        sql.update("INSERT INTO hoc_vien VALUES ('student1','student1-user')");
        sql.update("INSERT INTO khoa_hoc VALUES ('course','English Course','ACTIVE')");
        sql.update("INSERT INTO hoa_don(id,student_id,invoice_number,total_due,total_paid) VALUES ('invoice1','student1',11,100,0)");
        sql.update("INSERT INTO don_thanh_toan(order_code,invoice_id,student_id,course_id,status,provider,created_at) VALUES (101,'invoice1','student1','course','PENDING','COUNTER',CURRENT_TIMESTAMP)");
        sql.update("INSERT INTO cash_handover(order_code) VALUES (101)");
    }
}
