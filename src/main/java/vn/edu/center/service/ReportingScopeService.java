package vn.edu.center.service;
import java.util.regex.*;
import org.springframework.jdbc.core.JdbcTemplate;
/** Keeps archived non-business history out of accounting totals, without a simulation subsystem. */
public final class ReportingScopeService {
    public ReportingScopeService(JdbcTemplate ignored) {}
    public String excludeArchived(String query) {
        var matcher=Pattern.compile("(?i)\\b(FROM|JOIN)\\s+(hoc_vien|dang_ky_hoc|don_thanh_toan|hoa_don|gia_tri_bao_luu)\\b").matcher(query);
        var result=new StringBuffer();
        while(matcher.find()) {
            String table=matcher.group(2);
            String source=table.equalsIgnoreCase("hoc_vien")
                ? "SELECT * FROM hoc_vien WHERE reporting_excluded=FALSE"
                : "SELECT reporting_base.* FROM "+table+" reporting_base WHERE NOT EXISTS(SELECT 1 FROM hoc_vien reporting_student WHERE reporting_student.id=reporting_base.student_id AND reporting_student.reporting_excluded=TRUE)";
            String next=query.substring(matcher.end()).stripLeading();
            boolean alias=next.matches("(?is)^(?!(WHERE|JOIN|LEFT|RIGHT|INNER|OUTER|CROSS|ORDER|GROUP|LIMIT|UNION|FOR|ON|HAVING)\\b)[A-Za-z_][A-Za-z0-9_]*.*");
            matcher.appendReplacement(result,Matcher.quoteReplacement(matcher.group(1)+" ("+source+")"+(alias?"":" "+table)));
        }
        matcher.appendTail(result);return result.toString();
    }
}
