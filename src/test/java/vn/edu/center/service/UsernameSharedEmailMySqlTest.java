package vn.edu.center.service;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnabledIfSystemProperty(named="identity.test.port",matches="[0-9]+")
class UsernameSharedEmailMySqlTest {
    private JdbcTemplate control,sql;
    private DriverManagerDataSource data;
    private TransactionTemplate transactions;
    private String schema;
    private final BCryptPasswordEncoder passwords=new BCryptPasswordEncoder();
    private final String originalPassword="IdentityFixture2026!";

    @BeforeEach void prepare() throws Exception {
        String server="jdbc:mysql://127.0.0.1:"+System.getProperty("identity.test.port")+"/";
        String options="?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
        String password=System.getenv().getOrDefault("LOCAL_QA_MYSQL_PASSWORD","");
        control=new JdbcTemplate(new DriverManagerDataSource(server+options,"root",password));
        schema="identity_test_"+UUID.randomUUID().toString().replace("-","");
        control.execute("CREATE DATABASE "+schema+" CHARACTER SET utf8mb4");
        data=new DriverManagerDataSource(server+schema+options,"root",password);
        sql=new JdbcTemplate(data);
        transactions=new TransactionTemplate(new DataSourceTransactionManager(data));
        sql.execute("CREATE TABLE nguoi_dung(id VARCHAR(36) PRIMARY KEY,full_name VARCHAR(150),phone VARCHAR(10) UNIQUE,email VARCHAR(254),identity_number VARCHAR(20),UNIQUE KEY legacy_contact_mail(email)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE tai_khoan(id VARCHAR(36) PRIMARY KEY,user_id VARCHAR(36) UNIQUE,username VARCHAR(100) NOT NULL UNIQUE,password_hash VARCHAR(255),status VARCHAR(20) DEFAULT 'ACTIVE',auth_version BIGINT DEFAULT 0,failed_login_count INT DEFAULT 0,lock_reason VARCHAR(30),is_first_login BOOLEAN DEFAULT FALSE,last_login DATETIME) ENGINE=InnoDB");
        sql.execute("CREATE TABLE password_reset(account_id VARCHAR(36) PRIMARY KEY,token_hash VARCHAR(64) UNIQUE,created_at DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),expires_at DATETIME(6),used_at DATETIME(6)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE demo_email_outbox(id VARCHAR(36) PRIMARY KEY,account_id VARCHAR(36),recipient VARCHAR(254),subject VARCHAR(255),reset_url VARCHAR(1024),token_hash VARCHAR(64),expires_at DATETIME(6)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE vai_tro(id VARCHAR(30) PRIMARY KEY) ENGINE=InnoDB");
        sql.execute("CREATE TABLE tai_khoan_vai_tro(account_id VARCHAR(36),role_id VARCHAR(30),PRIMARY KEY(account_id,role_id)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE hoc_vien(id VARCHAR(36) PRIMARY KEY,user_id VARCHAR(36)) ENGINE=InnoDB");
        sql.execute("CREATE TABLE nhan_vien(id VARCHAR(36) PRIMARY KEY,user_id VARCHAR(36),status VARCHAR(20),deleted BOOLEAN DEFAULT FALSE) ENGINE=InnoDB");
        sql.update("INSERT INTO nguoi_dung(id,full_name,phone,email) VALUES('person-a','An','0900000001','family@example.invalid'),('person-b','Binh','0900000002','previous@example.invalid')");
        for(String suffix:Set.of("a","b")) {
            sql.update("INSERT INTO tai_khoan(id,user_id,username,password_hash) VALUES(?,?,?,?)",suffix,"person-"+suffix,suffix.equals("a")?"hocvien.an":"hocvien.binh",passwords.encode(originalPassword));
            sql.update("INSERT INTO hoc_vien VALUES(?,?)",suffix,"person-"+suffix);
            sql.update("INSERT INTO tai_khoan_vai_tro VALUES(?,'STUDENT')",suffix);
        }
        sql.execute("INSERT INTO vai_tro VALUES('ADMIN'),('STUDENT')");
        migrate();
        sql.update("UPDATE nguoi_dung SET email='family@example.invalid' WHERE id='person-b'");
        try(var connection=data.getConnection()) {
            var phoneMigration=new FileSystemResource(Path.of("database/migrations/60-shared-contact-phone.sql"));
            ScriptUtils.executeSqlScript(connection,phoneMigration);
            ScriptUtils.executeSqlScript(connection,phoneMigration);
        }
        sql.update("UPDATE nguoi_dung SET phone='0900000001' WHERE id='person-b'");
    }

    private void migrate() throws Exception {
        try(var connection=data.getConnection()) {
            ScriptUtils.executeSqlScript(connection,new FileSystemResource(Path.of("database/migrations/58-username-login-shared-email.sql")));
        }
    }

    private PasswordResetService resets() {
        var mail=mock(BrevoMail.class,withSettings().mockMaker("mock-maker-subclass"));
        return new PasswordResetService(sql,new AccountManagementService(sql,passwords),mail,
                new DataSourceTransactionManager(data),true,true,true,"http://127.0.0.1:5199/");
    }

    private String token(String account) {
        String url=sql.queryForObject("SELECT reset_url FROM demo_email_outbox WHERE account_id=?",String.class,account);
        return UriComponentsBuilder.fromUriString(url).build().getQueryParams().getFirst("reset_token");
    }

    @Test void migrationIsRepeatableWithSharedEmailAndPreservesUniqueLogins() throws Exception {
        migrate();
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM nguoi_dung WHERE email='family@example.invalid'",Integer.class)).isEqualTo(2);
        assertThat(sql.queryForList("SELECT username FROM tai_khoan ORDER BY username",String.class)).containsExactly("hocvien.an","hocvien.binh");
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='nguoi_dung' AND column_name='email' AND non_unique=0",Integer.class)).isZero();
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='nguoi_dung' AND column_name='email' AND non_unique=1",Integer.class)).isEqualTo(1);
        assertThatThrownBy(()->sql.update("UPDATE tai_khoan SET username='hocvien.an' WHERE id='b'")).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM tai_khoan",Integer.class)).isEqualTo(2);
    }

    @Test void recoveryTargetsOnlyTheNamedAccountWhenEmailIsShared() {
        var resets=resets();
        resets.forgot("hocvien.binh");
        String binhToken=token("b");
        String binhHash=sql.queryForObject("SELECT password_hash FROM tai_khoan WHERE id='b'",String.class);
        resets.forgot(" hocvien.an ");
        String next="ChangedIdentity2026!";
        assertThatThrownBy(()->transactions.execute(status->resets.reset(binhToken,next,next,"hocvien.an")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("không thuộc tên đăng nhập");
        assertThat(sql.queryForObject("SELECT used_at IS NULL FROM password_reset WHERE account_id='b'",Boolean.class)).isTrue();
        var identity=transactions.execute(status->resets.reset(token("a"),next,next));
        assertThat(identity.username()).isEqualTo("hocvien.an");
        assertThat(passwords.matches(next,sql.queryForObject("SELECT password_hash FROM tai_khoan WHERE id='a'",String.class))).isTrue();
        assertThat(sql.queryForObject("SELECT password_hash FROM tai_khoan WHERE id='b'",String.class)).isEqualTo(binhHash);
        assertThat(sql.queryForObject("SELECT auth_version FROM tai_khoan WHERE id='b'",Long.class)).isZero();
        assertThat(sql.queryForObject("SELECT used_at IS NULL FROM password_reset WHERE account_id='b'",Boolean.class)).isTrue();
        assertThat(token("b")).isEqualTo(binhToken);
        assertThatThrownBy(()->transactions.execute(status->resets.reset(token("a"),next,next))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(()->resets.forgot("family@example.invalid")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->resets.forgot("0900000001")).isInstanceOf(IllegalArgumentException.class);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM demo_email_outbox",Integer.class)).isEqualTo(2);
    }

    @Test void failedLoginsAreCountedByUsernameAndNotContact() {
        var attempts=new LoginAttemptService(sql);
        transactions.executeWithoutResult(status->attempts.failed("hocvien.an",new BadCredentialsException("invalid")));
        transactions.executeWithoutResult(status->attempts.failed("0900000001",new BadCredentialsException("invalid")));
        assertThat(sql.queryForObject("SELECT failed_login_count FROM tai_khoan WHERE id='a'",Integer.class)).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT failed_login_count FROM tai_khoan WHERE id='b'",Integer.class)).isZero();
    }

    @Test void accountRenameKeepsSharedContactAndRejectsDuplicateUsernameAtomically() {
        var accounts=new AccountManagementService(sql,passwords);
        var rename=new AccountManagementService.Update("Binh","0900000001","family@example.invalid",null,"ACTIVE",Set.of("STUDENT"),0L,"hocvien.binh.moi");
        transactions.executeWithoutResult(status->accounts.update("b",rename));
        assertThat(sql.queryForObject("SELECT username FROM tai_khoan WHERE id='b'",String.class)).isEqualTo("hocvien.binh.moi");
        assertThat(sql.queryForObject("SELECT auth_version FROM tai_khoan WHERE id='b'",Long.class)).isEqualTo(1);
        var duplicate=new AccountManagementService.Update("Should rollback","0900000002","changed@example.invalid",null,"ACTIVE",Set.of("STUDENT"),1L,"hocvien.an");
        assertThatThrownBy(()->transactions.executeWithoutResult(status->accounts.update("b",duplicate))).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(sql.queryForObject("SELECT username FROM tai_khoan WHERE id='b'",String.class)).isEqualTo("hocvien.binh.moi");
        assertThat(sql.queryForObject("SELECT full_name FROM nguoi_dung WHERE id='person-b'",String.class)).isEqualTo("Binh");
        assertThat(sql.queryForObject("SELECT email FROM nguoi_dung WHERE id='person-b'",String.class)).isEqualTo("family@example.invalid");
    }

    @Test void sharedPhoneNeverMergesIdentityAndRetainsLookupIndex() {
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM nguoi_dung WHERE phone='0900000001' AND email='family@example.invalid'",Integer.class)).isEqualTo(2);
        assertThat(sql.queryForObject("SELECT COUNT(DISTINCT id) FROM tai_khoan WHERE user_id IN ('person-a','person-b')",Integer.class)).isEqualTo(2);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='nguoi_dung' AND column_name='phone' AND non_unique=0",Integer.class)).isZero();
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='nguoi_dung' AND column_name='phone' AND non_unique=1",Integer.class)).isPositive();
        assertThatThrownBy(()->sql.update("UPDATE tai_khoan SET username='hocvien.an' WHERE id='b'"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @AfterEach void cleanup() {
        if(control!=null && schema!=null && schema.matches("identity_test_[a-f0-9]{32}")) control.execute("DROP DATABASE "+schema);
    }
}
