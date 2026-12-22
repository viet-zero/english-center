package vn.edu.center.service;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class ReportingScopeServiceTest {
 @Test void financialQueryScopeRetainsOwnerAliasesAndExcludesArchivedOwners(){
  var scope=new ReportingScopeService(new org.springframework.jdbc.core.JdbcTemplate());
  assertThat(scope.excludeArchived("SELECT h.id FROM hoa_don h JOIN hoc_vien s ON s.id=h.student_id WHERE h.status='PAID'"))
    .contains("reporting_excluded=TRUE", ") h JOIN (SELECT * FROM hoc_vien WHERE reporting_excluded=FALSE) s ON");
 }
 @Test void financialQueryWithoutAliasRemainsValid(){
  assertThat(new ReportingScopeService(new org.springframework.jdbc.core.JdbcTemplate()).excludeArchived("SELECT COUNT(*) FROM dang_ky_hoc WHERE status='CONFIRMED'"))
    .contains(") dang_ky_hoc WHERE status='CONFIRMED'");
 }
}
