package vn.edu.center.service;

import java.time.LocalDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CouponService {
    private final JdbcTemplate sql;
    public CouponService(JdbcTemplate sql) { this.sql=sql; }

    public List<Map<String,Object>> list() {
        var courseNames = new HashMap<String,List<String>>();
        sql.queryForList("""
                SELECT l.coupon_id,k.name FROM ma_giam_gia_khoa_hoc l JOIN khoa_hoc k ON k.id=l.course_id
                ORDER BY k.name,k.id
                """).forEach(row -> courseNames.computeIfAbsent((String)row.get("coupon_id"), id -> new ArrayList<>())
                        .add((String)row.get("name")));
        var coupons = sql.queryForList("""
                SELECT v.id,v.code,v.course_id AS courseId,k.name AS courseName,v.amount,v.discount_type AS discountType,v.max_discount AS maxDiscount,v.starts_at AS startsAt,
                    v.expires_at AS expiresAt,v.max_uses AS maxUses,v.status,v.all_courses AS allCourses,
                    (SELECT COUNT(*) FROM luot_dung_ma u WHERE u.coupon_id=v.id) AS usedCount
                FROM ma_giam_gia v LEFT JOIN khoa_hoc k ON k.id=v.course_id ORDER BY v.starts_at DESC,v.code
                """);
        coupons.forEach(row -> {
            var names = courseNames.get(row.get("id"));
            if (isTrue(row.get("allCourses"))) row.put("courseName","Tất cả khóa học");
            else if (names!=null) row.put("courseName",String.join(", ",names));
        });
        return coupons;
    }

    @Transactional
    public String create(String code,String course,Set<String> courses,boolean allCourses,int amount,String type,
            Integer cap,LocalDateTime starts,LocalDateTime expires,Integer maximum,String status) {
        boolean hasLegacyCourse = course!=null && !course.isBlank();
        boolean hasSelectedCourses = courses!=null && !courses.isEmpty();
        if ((allCourses?1:0)+(hasLegacyCourse?1:0)+(hasSelectedCourses?1:0)!=1) {
            throw new IllegalArgumentException("Chọn tất cả khóa học hoặc ít nhất một khóa cụ thể.");
        }
        if (!expires.isAfter(starts)) throw new IllegalArgumentException("Hạn dùng phải sau ngày bắt đầu.");
        if (type == null) type = "FIXED_AMOUNT";
        if ("PERCENTAGE".equals(type)) {
            if (amount < 1 || amount > 100 || (cap != null && cap < 1)) throw new IllegalArgumentException("Phần trăm phải từ 1 đến 100 và mức trần phải dương.");
        } else if (!"FIXED_AMOUNT".equals(type) || amount < 1 || cap != null) throw new IllegalArgumentException("Mức giảm cố định không hợp lệ.");
        String id=UUID.randomUUID().toString();
        sql.update("""
                INSERT INTO ma_giam_gia(id,code,course_id,all_courses,amount,discount_type,max_discount,starts_at,expires_at,max_uses,status)
                VALUES (?,?,?,?,?,?,?,?,?,?,?)
                """,id,code.strip().toUpperCase(Locale.ROOT),hasLegacyCourse ? course : null,allCourses,
                amount,type,cap,starts,expires,maximum,status);
        if (hasSelectedCourses) {
            sql.batchUpdate("INSERT INTO ma_giam_gia_khoa_hoc(coupon_id,course_id) VALUES (?,?)",
                    courses.stream().sorted().map(courseId -> new Object[]{id,courseId}).toList());
        }
        return id;
    }

    @Transactional
    public void update(String id,LocalDateTime starts,LocalDateTime expires,Integer maximum,String status) {
        if (!expires.isAfter(starts)) throw new IllegalArgumentException("Hạn dùng phải sau ngày bắt đầu.");
        if (sql.queryForList("SELECT id FROM ma_giam_gia WHERE id=? FOR UPDATE",String.class,id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        long used=sql.queryForObject("SELECT COUNT(*) FROM luot_dung_ma WHERE coupon_id=?",Long.class,id);
        if (maximum!=null && maximum<used) throw new IllegalStateException("Giới hạn lượt dùng phải từ số lượt đã dùng trở lên.");
        sql.update("UPDATE ma_giam_gia SET starts_at=?,expires_at=?,max_uses=?,status=? WHERE id=?",starts,expires,maximum,status,id);
    }

    // Called inside the enrollment transaction. Lock is held until registration and usage commit together.
    public Pricing price(String student,String course,int tuition,String code) {
        if (code==null || code.isBlank()) return new Pricing(tuition,0,null,null);
        var rows=sql.queryForList("""
                SELECT *,starts_at<=CURRENT_TIMESTAMP(6) AND expires_at>CURRENT_TIMESTAMP(6) AS valid
                FROM ma_giam_gia WHERE code=? FOR UPDATE
                """,code.strip().toUpperCase(Locale.ROOT));
        if (rows.isEmpty()) throw new IllegalStateException("Mã giảm giá không tồn tại.");
        var coupon=rows.getFirst();
        if (!"ACTIVE".equals(coupon.get("status")) || !isTrue(coupon.get("valid"))) throw new IllegalStateException("Mã giảm giá chưa có hiệu lực hoặc đã hết hạn.");
        String id=(String)coupon.get("id");
        if (!isTrue(coupon.get("all_courses")) && !course.equals(coupon.get("course_id"))
                && (coupon.get("course_id")!=null || sql.queryForObject(
                    "SELECT COUNT(*) FROM ma_giam_gia_khoa_hoc WHERE coupon_id=? AND course_id=?",Long.class,id,course)==0)) {
            throw new IllegalStateException("Mã giảm giá không áp dụng cho khóa học này.");
        }
        if (sql.queryForObject("SELECT COUNT(*) FROM luot_dung_ma WHERE coupon_id=? AND student_id=?",Long.class,id,student)>0) {
            throw new IllegalStateException("Bạn đã sử dụng mã giảm giá này.");
        }
        if (coupon.get("max_uses") instanceof Number limit
                && sql.queryForObject("SELECT COUNT(*) FROM luot_dung_ma WHERE coupon_id=?",Long.class,id)>=limit.longValue()) throw new IllegalStateException("Mã giảm giá đã hết lượt sử dụng.");
        int discount=((Number)coupon.get("amount")).intValue();
        if ("PERCENTAGE".equals(coupon.get("discount_type"))) {
            discount = (int) ((long) tuition * discount / 100);
            if (coupon.get("max_discount") instanceof Number cap) discount = Math.min(discount, cap.intValue());
        }
        if (discount>tuition) throw new IllegalStateException("Mức giảm vượt học phí lớp đã chọn.");
        return new Pricing(tuition,discount,id,(String)coupon.get("code"));
    }

    private static boolean isTrue(Object value) {
        return Boolean.TRUE.equals(value) || (value instanceof Number number && number.intValue()==1);
    }

    public void validateSaved(String student,String course,Pricing saved) {
        Pricing current=price(student,course,saved.tuition(),saved.code());
        if (!Objects.equals(current.couponId(),saved.couponId()) || current.discount()!=saved.discount()) {
            throw new IllegalStateException("Thông tin mã giảm giá đã thay đổi. Giao dịch cần đối soát.");
        }
    }

    public void consume(Pricing pricing,String student,long order,String invoice) {
        if (pricing.couponId()==null) return;
        sql.update("INSERT INTO luot_dung_ma(coupon_id,student_id,order_code,invoice_id) VALUES (?,?,?,?)",
                pricing.couponId(),student,order,invoice);
    }

    public record Pricing(int tuition,int discount,String couponId,String code) {
        public int due() { return tuition-discount; }
    }
}
