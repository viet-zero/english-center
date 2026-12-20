package vn.edu.center.service;

import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsernameGenerator {
    private final JdbcTemplate sql;
    private final Clock clock;

    @Autowired
    public UsernameGenerator(JdbcTemplate sql) {
        this(sql, Clock.system(ZoneId.of("Asia/Ho_Chi_Minh")));
    }

    UsernameGenerator(JdbcTemplate sql, Clock clock) {
        this.sql = sql;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public String next(String fullName) {
        String prefix = nameStem(fullName) + LocalDate.now(clock).getYear();
        // The counter row serializes allocations for this name and year.
        sql.update("""
                INSERT INTO account_username_sequence(prefix,last_number) VALUES(?,0)
                ON DUPLICATE KEY UPDATE prefix=VALUES(prefix)
                """, prefix);
        long number = sql.queryForObject(
                "SELECT last_number FROM account_username_sequence WHERE prefix=? FOR UPDATE", Long.class, prefix);
        String candidate;
        do {
            number = Math.addExact(number, 1);
            candidate = prefix + String.format(Locale.ROOT, "%03d", number);
        } while (sql.queryForObject("SELECT COUNT(*) FROM tai_khoan WHERE username=?", Long.class, candidate) > 0);
        sql.update("UPDATE account_username_sequence SET last_number=? WHERE prefix=?", number, prefix);
        return candidate;
    }

    static String nameStem(String fullName) {
        String[] words = fullName.strip().split("\\s+");
        String last = words[words.length - 1];
        String stem = Normalizer.normalize(last, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
        if (stem.isEmpty()) stem = "user";
        return stem.substring(0, Math.min(stem.length(), 60));
    }
}
