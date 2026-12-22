package vn.edu.center.service;

import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.assertj.core.api.Assertions.*;

@EnabledIfSystemProperty(named="identity.test.port",matches="[0-9]+")
class DatabaseInstallerMySqlTest {
    private JdbcTemplate control,sql;
    private DriverManagerDataSource data;
    private String schema;

    @BeforeEach void install() throws Exception {
        String server="jdbc:mysql://127.0.0.1:"+System.getProperty("identity.test.port")+"/";
        String password=System.getenv().getOrDefault("LOCAL_QA_MYSQL_PASSWORD","");
        control=new JdbcTemplate(new DriverManagerDataSource(server,"root",password));
        schema="installer_test_"+UUID.randomUUID().toString().replace("-","");
        control.execute("CREATE DATABASE "+schema+" CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
        data=new DriverManagerDataSource(server+schema,"root",password);
        sql=new JdbcTemplate(data);
        DatabaseSchemaFixture.install(data);
    }

    @Test void installsAllObjectsAndWorkingViewsWithoutAccountsOrRetiredTables() {
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_type='BASE TABLE'",Integer.class)).isEqualTo(41);
        assertThat(sql.queryForList("SELECT table_name FROM information_schema.views WHERE table_schema=DATABASE()",String.class))
                .containsExactlyInAnyOrder("class_business_time","report_bien_nhan","report_giao_dich","report_hoan_tien","report_sepay");
        for(String view:sql.queryForList("SELECT table_name FROM information_schema.views WHERE table_schema=DATABASE()",String.class))
            assertThat(sql.queryForObject("SELECT COUNT(*) FROM "+view,Long.class)).isZero();
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM vai_tro",Integer.class)).isEqualTo(5);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM tai_khoan",Integer.class)).isZero();
        assertThat(sql.queryForObject("SELECT validity_months FROM cau_hinh_bao_luu WHERE id=1",Integer.class)).isEqualTo(6);
        assertThat(sql.queryForList("SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE()",String.class))
                .doesNotContain("hoc_phan","dang_ky_hoc_phan","chi_tiet_hoa_don","noi_dung_lop","bai_nop","ca_thu_tien","demo_member","demo_dataset","demo_class_clock","demo_payment_audit","demo_stage_audit","demo_email_outbox","completion_test_mode");
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM information_schema.referential_constraints WHERE constraint_schema=DATABASE()",Integer.class)).isGreaterThan(65);
    }

    @Test void reinstallFailsAndDoesNotEraseExistingRows() {
        sql.update("INSERT INTO nguoi_dung(id,full_name) VALUES('preserved','Preserved local row')");
        sql.update("UPDATE cau_hinh_bao_luu SET validity_months=7 WHERE id=1");
        assertThatThrownBy(()->DatabaseSchemaFixture.install(data)).hasMessageContaining("CREATE TABLE");
        assertThat(sql.queryForObject("SELECT full_name FROM nguoi_dung WHERE id='preserved'",String.class)).isEqualTo("Preserved local row");
        assertThat(sql.queryForObject("SELECT validity_months FROM cau_hinh_bao_luu WHERE id=1",Integer.class)).isEqualTo(7);
    }

    @AfterEach void cleanup() {
        if(control!=null && schema!=null && schema.matches("installer_test_[a-f0-9]{32}")) control.execute("DROP DATABASE "+schema);
    }
}
