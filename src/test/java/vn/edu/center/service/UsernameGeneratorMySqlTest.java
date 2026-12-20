package vn.edu.center.service;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.*;

@EnabledIfSystemProperty(named="identity.test.port",matches="[0-9]+")
class UsernameGeneratorMySqlTest {
    private JdbcTemplate control,sql;
    private DriverManagerDataSource data;
    private TransactionTemplate transaction;
    private UsernameGenerator generator;
    private String schema;
    private final Clock clock=Clock.fixed(Instant.parse("2026-12-20T08:00:00Z"),ZoneId.of("Asia/Ho_Chi_Minh"));

    @BeforeEach void prepare() throws Exception {
        String server="jdbc:mysql://127.0.0.1:"+System.getProperty("identity.test.port")+"/";
        String options="?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
        String password=System.getenv().getOrDefault("LOCAL_QA_MYSQL_PASSWORD","");
        control=new JdbcTemplate(new DriverManagerDataSource(server+options,"root",password));
        schema="username_test_"+UUID.randomUUID().toString().replace("-","");
        control.execute("CREATE DATABASE "+schema+" CHARACTER SET utf8mb4");
        data=new DriverManagerDataSource(server+schema+options,"root",password);
        sql=new JdbcTemplate(data);
        transaction=new TransactionTemplate(new DataSourceTransactionManager(data));
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        sql.execute("CREATE TABLE tai_khoan(id VARCHAR(36) PRIMARY KEY,username VARCHAR(100) NOT NULL UNIQUE) ENGINE=InnoDB");
        try(var connection=data.getConnection()) {
            var migration=new FileSystemResource(Path.of("database/migrations/59-generated-usernames.sql"));
            ScriptUtils.executeSqlScript(connection,migration);
            ScriptUtils.executeSqlScript(connection,migration);
        }
        generator=new UsernameGenerator(sql,clock);
    }

    @AfterEach void clean() {
        if(schema!=null && schema.matches("username_test_[a-f0-9]{32}")) control.execute("DROP DATABASE "+schema);
    }

    private String allocate(String fullName) {
        return transaction.execute(status->{
            String name=generator.next(fullName);
            sql.update("INSERT INTO tai_khoan VALUES(?,?)",UUID.randomUUID().toString(),name);
            return name;
        });
    }

    @Test void accentedGivenNamesShareASequenceAndExistingAccountsAreSkipped() {
        sql.update("INSERT INTO tai_khoan VALUES('legacy','an2026001')");
        assertThat(allocate("  Nguyễn Văn An  ")).isEqualTo("an2026002");
        assertThat(allocate("Trần Thị Ân")).isEqualTo("an2026003");
        assertThat(allocate("Lê Đạt")).isEqualTo("dat2026001");
        assertThat(sql.queryForObject("SELECT username FROM tai_khoan WHERE id='legacy'",String.class)).isEqualTo("an2026001");
    }

    @Test void simultaneousSameNameCreationsReceiveDistinctConsecutiveNumbers() throws Exception {
        int count=12;
        var start=new CountDownLatch(1);
        var names=new ArrayList<java.util.concurrent.Future<String>>();
        try(var workers=Executors.newFixedThreadPool(count)) {
            for(int i=0;i<count;i++) names.add(workers.submit(()->{start.await();return allocate("Nguyễn Văn An");}));
            start.countDown();
            var results=new ArrayList<String>();
            for(var name:names) results.add(name.get(30,TimeUnit.SECONDS));
            assertThat(results).doesNotHaveDuplicates().hasSize(count).contains("an2026001","an2026012");
        }
        assertThat(sql.queryForObject("SELECT last_number FROM account_username_sequence WHERE prefix='an2026'",Long.class)).isEqualTo(12);
    }

    @Test void failedCreationRollsBackTheSequence() {
        transaction.executeWithoutResult(status->{assertThat(generator.next("Nguyễn An")).isEqualTo("an2026001");status.setRollbackOnly();});
        assertThat(allocate("Trần An")).isEqualTo("an2026001");
    }

    @Test void vietnamNewYearStartsANewSequenceAndNumbersCanExceed999() {
        assertThat(allocate("Nguyễn An")).isEqualTo("an2026001");
        var newYear=new UsernameGenerator(sql,Clock.fixed(Instant.parse("2026-12-31T17:00:00Z"),ZoneId.of("Asia/Ho_Chi_Minh")));
        String firstNewYear=transaction.execute(status->newYear.next("Trần An"));
        assertThat(firstNewYear).isEqualTo("an2027001");
        sql.update("UPDATE account_username_sequence SET last_number=999 WHERE prefix='an2026'");
        assertThat(allocate("Lê An")).isEqualTo("an20261000");
        assertThat(UsernameGenerator.nameStem("Đặng Đỗ")).isEqualTo("do");
        assertThat(UsernameGenerator.nameStem("王明")).isEqualTo("user");
        assertThat(UsernameGenerator.nameStem("A".repeat(150))).hasSize(60);
    }
}
