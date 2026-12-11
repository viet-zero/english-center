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
                SELECT v.id,v.name,v.code,v.course_id AS courseId,k.name AS courseName,v.amount,v.discount_type AS discountType,v.starts_at AS startsAt,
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

    public List<Map<String,Object>> eligibleForStudent(String studentId,String courseId) {
        if(new DemoScopeService(sql).dataset("STUDENT",studentId)!=null)return List.of();
        Integer activeStudent=sql.queryForObject(
                "SELECT COUNT(*) FROM hoc_vien WHERE id=? AND status='ACTIVE'",Integer.class,studentId);
        if (activeStudent==null || activeStudent==0) return List.of();
        var courseRows=sql.queryForList(
                "SELECT tuition FROM khoa_hoc WHERE id=? AND status='ACTIVE' AND catalog_listed=TRUE",courseId);
        if (courseRows.isEmpty() || !(courseRows.getFirst().get("tuition") instanceof Number tuitionValue)) return List.of();
        int tuition=tuitionValue.intValue();
        if (tuition<=0) return List.of();
        var rows=sql.queryForList("""
                SELECT v.name,v.code,v.amount,v.discount_type AS discountType,
                       v.starts_at AS startsAt,v.expires_at AS expiresAt
                FROM ma_giam_gia v
                WHERE v.status='ACTIVE' AND v.starts_at<=CURRENT_TIMESTAMP(6) AND v.expires_at>CURRENT_TIMESTAMP(6)
                  AND (v.all_courses=TRUE OR v.course_id=? OR EXISTS (
                       SELECT 1 FROM ma_giam_gia_khoa_hoc l WHERE l.coupon_id=v.id AND l.course_id=?))
                  AND (v.max_uses IS NULL OR
                       (SELECT COUNT(*) FROM luot_dung_ma u WHERE u.coupon_id=v.id)<v.max_uses)
                  AND NOT EXISTS (SELECT 1 FROM luot_dung_ma u WHERE u.coupon_id=v.id AND u.student_id=?)
                ORDER BY v.expires_at,v.code
                """,courseId,courseId,studentId);
        var eligible=new ArrayList<Map<String,Object>>();
        for (var row:rows) {
            int amount=((Number)row.get("amount")).intValue();
            int discount=amount;
            if ("PERCENTAGE".equals(row.get("discountType"))) {
                discount=(int)((long)tuition*amount/100);
            }
            if (discount>tuition) continue;
            var option=new LinkedHashMap<String,Object>();
            option.put("name",row.get("name"));
            option.put("code",row.get("code"));
            option.put("amount",amount);
            option.put("discountType",row.get("discountType"));
            option.put("discountAmount",discount);
            option.put("startsAt",row.get("startsAt"));
            option.put("expiresAt",row.get("expiresAt"));
            eligible.add(option);
        }
        return eligible;
    }

    @Transactional
    public CreatedCoupon create(String name,Set<String> courses,boolean allCourses,int amount,String type,
            LocalDateTime starts,LocalDateTime expires,Integer maximum,String status) {
        if(name==null || name.isBlank() || name.strip().length()>100)
            throw new IllegalArgumentException("Tên mã giảm giá không được để trống và tối đa 100 ký tự.");
        boolean hasSelectedCourses = courses!=null && !courses.isEmpty();
        if ((allCourses?1:0)+(hasSelectedCourses?1:0)!=1) {
            throw new IllegalArgumentException("Chọn tất cả khóa học hoặc ít nhất một khóa cụ thể.");
        }
        if (!expires.isAfter(starts)) throw new IllegalArgumentException("Hạn dùng phải sau ngày bắt đầu.");
        if (type == null) type = "FIXED_AMOUNT";
        if ("PERCENTAGE".equals(type)) {
            if (amount < 1 || amount > 100) throw new IllegalArgumentException("Phần trăm phải từ 1 đến 100.");
        } else if (!"FIXED_AMOUNT".equals(type) || amount < 1) throw new IllegalArgumentException("Mức giảm cố định không hợp lệ.");
        String id=UUID.randomUUID().toString();
        String code=nextCode();
        sql.update("""
                INSERT INTO ma_giam_gia(id,name,code,course_id,all_courses,amount,discount_type,max_discount,starts_at,expires_at,max_uses,status)
                VALUES (?,?,?,NULL,?,?,?,NULL,?,?,?,?)
                """,id,name.strip(),code,allCourses,amount,type,starts,expires,maximum,status);
        if (hasSelectedCourses) {
            sql.batchUpdate("INSERT INTO ma_giam_gia_khoa_hoc(coupon_id,course_id) VALUES (?,?)",
                    courses.stream().sorted().map(courseId -> new Object[]{id,courseId}).toList());
        }
        return new CreatedCoupon(id,code);
    }

    private String nextCode() {
        int updated=sql.update("UPDATE ma_giam_gia_code_sequence SET last_code_number=LAST_INSERT_ID(last_code_number+1) WHERE sequence_id=1");
        if (updated!=1) throw new IllegalStateException("Chưa khởi tạo bộ đếm mã giảm giá.");
        Long number=sql.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        if (number==null || number<1) throw new IllegalStateException("Không cấp được mã giảm giá.");
        return "GD_"+String.format(Locale.ROOT,"%02d",number);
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
        if(code!=null&&!code.isBlank()&&new DemoScopeService(sql).dataset("STUDENT",student)!=null)throw new IllegalStateException("Dữ liệu demo không sử dụng mã giảm giá thật.");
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
        if ("PERCENTAGE".equals(coupon.get("discount_type"))) discount = (int) ((long) tuition * discount / 100);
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

    public record CreatedCoupon(String id,String code) {}
    public record Pricing(int tuition,int discount,String couponId,String code) {
        public int due() { return tuition-discount; }
    }
}
