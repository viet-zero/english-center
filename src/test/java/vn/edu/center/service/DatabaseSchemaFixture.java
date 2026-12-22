package vn.edu.center.service;

import java.nio.file.Path;
import javax.sql.DataSource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

final class DatabaseSchemaFixture {
    private DatabaseSchemaFixture() {}
    static void install(DataSource source) throws Exception {
        try (var connection = source.getConnection()) {
            ScriptUtils.executeSqlScript(connection,
                    new FileSystemResource(Path.of("database/english-center.sql")));
        }
    }
}
