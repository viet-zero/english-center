package vn.edu.center.service;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
/** Current Vietnam time from MySQL. No per-class clock or time override. */
@Service
public class BusinessTimeService {
    private final JdbcTemplate sql;
    public BusinessTimeService(JdbcTemplate sql){this.sql=sql;}
    public LocalDateTime now(String classId){
        return sql.queryForObject("SELECT business_now FROM class_business_time WHERE class_id=?",LocalDateTime.class,classId);
    }
    public Map<String,Object> info(String classId){return sql.queryForMap("SELECT * FROM class_business_time WHERE class_id=?",classId);}
}
