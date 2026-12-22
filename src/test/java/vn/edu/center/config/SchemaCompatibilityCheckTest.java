package vn.edu.center.config;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.DefaultApplicationArguments;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
class SchemaCompatibilityCheckTest {
    @Test void currentSchemaCanStart(){
        var sql=mock(JdbcTemplate.class,withSettings().mockMaker("mock-maker-subclass"));
        when(sql.queryForObject(anyString(),eq(Integer.class))).thenReturn(2,0,0);
        assertThatCode(()->new SchemaCompatibilityCheck(sql).run(new DefaultApplicationArguments())).doesNotThrowAnyException();
    }
    @Test void oldTablesCannotBeIgnoredEvenWhenNewMarkerColumnsExist(){
        var sql=mock(JdbcTemplate.class,withSettings().mockMaker("mock-maker-subclass"));
        when(sql.queryForObject(anyString(),eq(Integer.class))).thenReturn(2,7,0);
        assertThatThrownBy(()->new SchemaCompatibilityCheck(sql).run(new DefaultApplicationArguments())).isInstanceOf(IllegalStateException.class);
    }
    @Test void oldSchemaCannotStartWithoutFinancialHistoryMarkers(){
        var sql=mock(JdbcTemplate.class,withSettings().mockMaker("mock-maker-subclass"));
        when(sql.queryForObject(anyString(),eq(Integer.class))).thenReturn(0,0,0);
        assertThatThrownBy(()->new SchemaCompatibilityCheck(sql).run(new DefaultApplicationArguments())).isInstanceOf(IllegalStateException.class);
    }
    @Test void leftoverDatabaseTriggerCannotBeIgnoredAfterOldTablesAreDropped(){
        var sql=mock(JdbcTemplate.class,withSettings().mockMaker("mock-maker-subclass"));
        when(sql.queryForObject(anyString(),eq(Integer.class))).thenReturn(2,0,2);
        assertThatThrownBy(()->new SchemaCompatibilityCheck(sql).run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("trigger");
    }
}
