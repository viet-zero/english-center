package vn.edu.center.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.center.entity.*;
import vn.edu.center.entity.Module;
import vn.edu.center.repository.*;

@Service
public class EnrollmentService {
    private static final String CHECKOUT_EXPIRED = """
            (o.provider='SEPAY' AND o.transfer_reported_at IS NULL AND COALESCE(o.checkout_expires_at <= CURRENT_TIMESTAMP(6),
              o.amount>0 AND o.created_at <= CURRENT_TIMESTAMP - INTERVAL 15 MINUTE))
            """;
    private static final String VISIBLE_ORDER = """
            AND (o.provider='COUNTER' OR o.status <> 'PENDING' OR o.checkout_expires_at IS NULL OR o.transfer_reported_at IS NOT NULL)
            """;
    @org.springframework.beans.factory.annotation.Value("${checkout.self-confirm:false}")
    private boolean selfConfirmationEnabled;
    @org.springframework.beans.factory.annotation.Value("${server.address:}")
    private String serverAddress;

    public boolean allowsSelfConfirmation() {
        return selfConfirmationEnabled && "127.0.0.1".equals(serverAddress);
    }

    private final JdbcTemplate sql;
    private final StudentRepository students;
    private final ClassroomRepository classes;
    private final ModuleRepository modules;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final InvoiceRepository invoices;
    private final InvoiceItemRepository items;
    private final NotificationService notifications;
    private final SePayClient sepay;
    private final CouponService coupons;

    public EnrollmentService(StudentRepository students, ClassroomRepository classes,
            ModuleRepository modules, CourseRepository courses, EnrollmentRepository enrollments,
            InvoiceRepository invoices, InvoiceItemRepository items, JdbcTemplate sql,
            NotificationService notifications, SePayClient sepay, CouponService coupons) {
        this.sql = sql;
        this.students = students;
        this.classes = classes;
        this.modules = modules;
        this.courses = courses;
        this.enrollments = enrollments;
        this.invoices = invoices;
        this.items = items;
        this.notifications = notifications;
        this.sepay = sepay;
        this.coupons = coupons;
    }

    // A pending checkout reserves a place only while it can still be paid.
    static final String LIVE_PENDING = "(o.status='PENDING' AND NOT " + CHECKOUT_EXPIRED + ")";
    static final String UNPLACED_ORDER = "(o.status IN ('PAID_PENDING_ASSIGNMENT','REVIEW') OR " + LIVE_PENDING + ")";
    static final String ORDER_COURSE_JOINS = """
            LEFT JOIN lop_hoc requested_class ON requested_class.id=o.class_id
            LEFT JOIN hoc_phan requested_module ON requested_module.id=requested_class.module_id
            JOIN khoa_hoc k ON k.id=COALESCE(o.course_id,requested_module.course_id)
            """;
    static final String ACTIVE_STUDY = """
            (e.status='CONFIRMED' AND c.status<>'CANCELLED' AND c.finalized_at IS NULL AND c.end_date>=DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=c.id)))
            """;
    public record Conflict(String id, String name) {}
    public record ScheduleCheck(java.util.List<Conflict> conflicts, String queuedCourse) {}

    public ScheduleCheck checkSchedule(String student, String course, String shift, java.util.Set<Integer> requestedDays) {
        var days = StudySchedule.requirePreferredDays(requestedDays);
        var period = RoomSchedulingService.Shift.valueOf(StudySchedule.requireShift(shift));
        // Use actual future lessons for placed students, and saved preferences before placement.
        var candidates = sql.queryForList("""
            SELECT DISTINCT k.id,k.name FROM dang_ky_hoc_phan e JOIN lop_hoc c ON c.id=e.class_id
            JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc k ON k.id=m.course_id
            JOIN lich_hoc l ON l.class_id=c.id AND l.status<>'CANCELLED' AND l.lesson_date>=DATE((SELECT business_now FROM class_business_time bt WHERE bt.class_id=l.class_id))
            WHERE e.student_id=? AND k.id<>? AND %s
              AND l.start_time<? AND l.end_time>? AND FIND_IN_SET(WEEKDAY(l.lesson_date)+2,?)
            UNION
            SELECT DISTINCT k.id,k.name FROM don_thanh_toan o %s
            LEFT JOIN chi_tiet_hoa_don item ON item.invoice_id=o.invoice_id
            LEFT JOIN dang_ky_hoc_phan reg ON reg.id=item.enrollment_id AND reg.student_id=o.student_id
            WHERE o.student_id=? AND k.id<>? AND COALESCE(reg.preferred_shift,o.preferred_shift)=?
              AND %s
              AND NOT EXISTS (SELECT 1 FROM deferred_course_order later
                              WHERE later.order_code=o.order_code AND later.prerequisite_course_id=?)
              AND EXISTS(SELECT 1 FROM JSON_TABLE(?, '$[*]' COLUMNS(d INT PATH '$')) day_choice
                         WHERE FIND_IN_SET(day_choice.d,COALESCE(reg.preferred_days,o.preferred_days)))
            ORDER BY name,id
            """.formatted(ACTIVE_STUDY,ORDER_COURSE_JOINS,UNPLACED_ORDER),student,course,period.end(),period.start(),StudySchedule.csv(days),
            student,course,shift,course,"["+StudySchedule.csv(days)+"]");
        var conflicts = candidates.stream().map(row -> new Conflict((String)row.get("id"),(String)row.get("name"))).toList();
        var reserved = sql.queryForList("""
            SELECT k.name FROM deferred_course_order w JOIN don_thanh_toan o ON o.order_code=w.order_code
            %s WHERE o.student_id=? AND k.id<>? AND %s LIMIT 1
            """.formatted(ORDER_COURSE_JOINS,UNPLACED_ORDER),String.class,student,course);
        return new ScheduleCheck(conflicts,reserved.isEmpty() ? null : reserved.getFirst());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Checkout openStudentPayment(String studentId,String courseId,String classId,String couponCode,String shift,
            java.util.Set<Integer> preferredDays,boolean counter,java.util.Set<String> accepted) {
        students.findLockedById(studentId).orElseThrow();
        if (classId != null) courseId = courseId(classes.findById(classId).orElseThrow());
        var selectedDays=StudySchedule.requirePreferredDays(preferredDays);
        var check = checkSchedule(studentId,courseId,shift,selectedDays);
        var required = check.conflicts().stream().map(Conflict::id).collect(java.util.stream.Collectors.toSet());
        if (!required.isEmpty() && check.queuedCourse()!=null)
            throw new IllegalStateException("Bạn đã có một khóa chờ học sau: "+check.queuedCourse()+".");
        if (!required.equals(accepted==null ? java.util.Set.of() : accepted)) {
            if (required.isEmpty()) throw new IllegalStateException("Lịch học đã thay đổi. Hãy chọn lại để tiếp tục đăng ký.");
            throw new IllegalStateException("Lịch học trùng với "
                + check.conflicts().stream().map(Conflict::name).collect(java.util.stream.Collectors.joining(", "))
                + ". Hãy chọn lại lịch hoặc đồng ý chờ học sau.");
        }
        Checkout result;
        if (classId == null) result = createCourseOrder(studentId,courseId,couponCode,shift,selectedDays,counter);
        else if (counter) result = openCounter(studentId,courseId,classId,shift,selectedDays.size(),null,false,selectedDays,true,null);
        else result = openCheckout(studentId,classId,couponCode,shift,selectedDays);
        if (counter && "COUNTER".equals(result.provider()))
            sql.update("INSERT IGNORE INTO cash_handover(order_code) VALUES (?)",result.orderCode());
        for (String prerequisite : required) sql.update(
            "INSERT IGNORE INTO deferred_course_order(order_code,prerequisite_course_id) VALUES (?,?)",
            result.orderCode(),prerequisite);
        return result;
    }

    private Checkout createCourseOrder(String studentId,String courseId,String couponCode,String shift,
            java.util.Set<Integer> preferredDays,boolean counter) {
        StudySchedule.requireShift(shift);
        var days=StudySchedule.requirePreferredDays(preferredDays);
        if(counter) {
            var order = openCounter(studentId,courseId,null,shift,days.size(),null,false,days,true,couponCode);
            if (!"PENDING".equals(order.status())) throw new IllegalStateException("Đơn không còn chờ xác nhận.");
            notifications.notifyRole("TRAINING_STAFF","course-order-created:"+order.orderCode(),"ENROLLMENT",
                    "Học viên tạo đơn đăng ký khóa học và chọn thanh toán tại quầy.","registrations");
            return checkout(studentId, order.orderCode());
        }
        Student student=students.findLockedById(studentId).orElseThrow();
        Course course=courses.findLockedById(courseId).orElseThrow();
        if (!"ACTIVE".equals(course.getStatus()) || !course.isCatalogListed())
            throw new IllegalStateException("Khóa học đã ngừng nhận đăng ký mới.");
        verifyStudentRegistration(student,courseId);
        Long reported=reportedOrder(studentId,courseId);
        if(reported!=null)return checkout(studentId,reported);
        int amount=courseTuition(course);
        if(amount<=0)throw new IllegalStateException("Học phí phải lớn hơn 0.");
        var pricing=coupons.price(studentId,courseId,amount,couponCode);
        String dayCsv=StudySchedule.csv(days);
        var pending=sql.query("""
          SELECT o.order_code FROM don_thanh_toan o WHERE o.student_id=? AND o.course_id=? AND o.class_id IS NULL
          AND o.status='PENDING' AND o.provider='SEPAY' AND o.tuition_amount=? AND o.discount_amount=?
          AND o.coupon_id <=> ? AND o.preferred_shift=? AND o.preferred_days=? AND o.checkout_expires_at IS NOT NULL
          AND NOT %s ORDER BY o.created_at DESC,o.order_code DESC LIMIT 1
          """.formatted(CHECKOUT_EXPIRED),(row,index)->row.getLong(1),studentId,courseId,pricing.tuition(),
          pricing.discount(),pricing.couponId(),shift,dayCsv);
        if(!pending.isEmpty())return checkout(studentId,pending.getFirst());
        sql.update("""
          UPDATE don_thanh_toan SET status='CANCELLED' WHERE student_id=? AND course_id=? AND class_id IS NULL
          AND provider='SEPAY' AND status='PENDING' AND transfer_reported_at IS NULL
          """,studentId,courseId);
        long code=UUID.randomUUID().getLeastSignificantBits() & ((1L<<52)-1);
        var link=pricing.due()==0?new SePayClient.Link("free-"+code,null,null):sepay.createForOrder(code,pricing.due(),new DemoScopeService(sql).dataset("STUDENT",studentId)!=null);
        sql.update("""
          INSERT INTO don_thanh_toan(order_code,student_id,class_id,course_id,amount,provider,link_id,checkout_url,receiving_account,
          tuition_amount,discount_amount,coupon_id,coupon_code,preferred_shift,preferred_days,checkout_expires_at)
          VALUES (?,?,NULL,?,?,'SEPAY',?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP(6)+INTERVAL 5 MINUTE)
          """,code,studentId,courseId,pricing.due(),link.paymentLinkId(),link.checkoutUrl(),link.accountNumber(),
          pricing.tuition(),pricing.discount(),pricing.couponId(),pricing.code(),shift,dayCsv);
        sql.update("INSERT INTO ma_don_hien_thi(order_code) VALUES (?)", code);
        notifications.notifyRole("TRAINING_STAFF","course-order-created:"+code,"ENROLLMENT",
                "Học viên tạo đơn đăng ký khóa "+course.getName()+".","registrations");
        return checkout(studentId,code);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Checkout openCheckout(String studentId, String classId, String couponCode, String shift, java.util.Set<Integer> preferredDays) {
        StudySchedule.requireShift(shift);
        var selectedDays=StudySchedule.requirePreferredDays(preferredDays);
        Student student = students.findLockedById(studentId).orElseThrow();
        Classroom classroom = classes.findById(classId).orElseThrow();
        verifyRegistration(student, classroom);
        Long reported = reportedOrder(studentId, courseId(classroom));
        if (reported != null) return checkout(studentId, reported);
        int amount = courseTuition(courses.findById(courseId(classroom)).orElseThrow());
        if (amount <= 0) throw new IllegalStateException("Học phí phải lớn hơn 0.");
        long code = UUID.randomUUID().getLeastSignificantBits() & ((1L << 52) - 1);
        var pricing=coupons.price(studentId,courseId(classroom),amount,couponCode);
        var pending = sql.query("""
                SELECT o.order_code FROM don_thanh_toan o
                WHERE o.student_id=? AND o.class_id=? AND o.status='PENDING' AND o.provider='SEPAY'
                  AND o.tuition_amount=? AND o.discount_amount=? AND o.coupon_id <=> ? AND o.preferred_shift <=> ? AND o.preferred_days=?
                  AND o.checkout_expires_at IS NOT NULL AND NOT %s
                ORDER BY o.created_at DESC, o.order_code DESC LIMIT 1
                """.formatted(CHECKOUT_EXPIRED), (row, index) -> row.getLong(1), studentId, classId,
                pricing.tuition(), pricing.discount(), pricing.couponId(),shift,StudySchedule.csv(selectedDays));
        if (!pending.isEmpty()) return checkout(studentId, pending.getFirst());
        sql.update("""
                UPDATE don_thanh_toan o JOIN lop_hoc c ON c.id=o.class_id
                JOIN hoc_phan m ON m.id=c.module_id
                SET o.status='CANCELLED'
                WHERE o.student_id=? AND m.course_id=? AND o.provider='SEPAY' AND o.status='PENDING'
                  AND o.checkout_expires_at IS NOT NULL AND o.transfer_reported_at IS NULL
                """, studentId, courseId(classroom));
        var link=pricing.due()==0 ? new SePayClient.Link("free-"+code,null,null) : sepay.createForOrder(code,pricing.due(),new DemoScopeService(sql).dataset("STUDENT",studentId)!=null);
        sql.update("""
                INSERT INTO don_thanh_toan(order_code,student_id,class_id,amount,provider,link_id,checkout_url,receiving_account,
                    tuition_amount,discount_amount,coupon_id,coupon_code,preferred_shift,preferred_days,checkout_expires_at)
                VALUES (?,?,?,?,'SEPAY',?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP(6) + INTERVAL 5 MINUTE)
                """,code,studentId,classId,pricing.due(),link.paymentLinkId(),link.checkoutUrl(),link.accountNumber(),
                pricing.tuition(),pricing.discount(),pricing.couponId(),pricing.code(),shift,StudySchedule.csv(selectedDays));
        sql.update("INSERT INTO ma_don_hien_thi(order_code) VALUES (?)", code);
        notifications.notifyRole("TRAINING_STAFF","course-order-created:"+code,"ENROLLMENT",
                "Học viên tạo đơn đăng ký khóa "+courses.findById(courseId(classroom)).map(Course::getName).orElse("mới")+".","registrations");
        return checkout(studentId,code);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Checkout openCounter(String studentId,String classId,String shift,java.util.Set<Integer> preferredDays) {
        var days=StudySchedule.requirePreferredDays(preferredDays);
        return openCounter(studentId,null,classId,shift,days.size(),null,false,days,false,null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Checkout openCounter(String studentId,String courseId,String classId,String shift,Integer sessions,String creator,boolean autoPlace,java.util.Set<Integer> preferredDays,boolean cashCollection) {
        return openCounter(studentId,courseId,classId,shift,sessions,creator,autoPlace,preferredDays,cashCollection,null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Checkout openCounter(String studentId,String courseId,String classId,String shift,Integer sessions,String creator,boolean autoPlace,java.util.Set<Integer> preferredDays,boolean cashCollection,String couponCode) {
        var days=StudySchedule.requirePreferredDays(preferredDays);
        Checkout order=openCounter(studentId,courseId,classId,shift,sessions,creator,autoPlace,cashCollection,couponCode);
        if (order.invoiceId()!=null) {
            String dayCsv = StudySchedule.csv(days);
            savePreferences(order.invoiceId(),shift,dayCsv);
            sql.update("UPDATE don_thanh_toan SET preferred_shift=?,preferred_days=? WHERE order_code=? AND status='PENDING'",
                    shift,dayCsv,order.orderCode());
        }
        return order;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    private Checkout openCounter(String studentId, String courseId, String classId, String shift, Integer sessions, String creator, boolean autoPlace, boolean cashCollection,String couponCode) {
        StudySchedule.requireShift(shift);
        Student student = students.findLockedById(studentId).orElseThrow();
        Classroom preference = classId == null ? null : classes.findById(classId).orElseThrow();
        Module module = preference == null ? null : modules.findById(preference.getModuleId()).orElseThrow();
        String chosenCourse = courseId == null && module != null ? module.getCourseId() : courseId;
        if (chosenCourse == null || chosenCourse.isBlank()) throw new IllegalArgumentException("Hãy chọn khóa học.");
        Course course = courses.findLockedById(chosenCourse).orElseThrow();
        if (!"ACTIVE".equals(course.getStatus())) throw new IllegalStateException("Khóa học đã ngừng đăng ký.");
        if (cashCollection) {
            Long activeQr=sql.queryForObject("""
                    SELECT COUNT(*) FROM don_thanh_toan o
                    LEFT JOIN lop_hoc c ON c.id=o.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
                    WHERE o.student_id=? AND COALESCE(o.course_id,m.course_id)=? AND o.provider='SEPAY'
                      AND o.status='PENDING' AND o.transfer_reported_at IS NULL
                      AND o.checkout_expires_at IS NOT NULL AND NOT %s
                    """.formatted(CHECKOUT_EXPIRED),Long.class,studentId,chosenCourse);
            if (activeQr!=null && activeQr>0) throw new IllegalStateException("Học viên còn mã QR chuyển khoản hiệu lực. Hãy chờ mã hết hạn trước khi lập đơn tiền mặt.");
        }
        if (module != null && (!chosenCourse.equals(module.getCourseId()) || !"ACTIVE".equals(module.getStatus())
                || (creator != null && !"OPEN".equals(preference.getStatus())))) {
            throw new IllegalArgumentException("Lớp mong muốn phải đang mở và thuộc khóa đã chọn.");
        }
        var alreadyOpened = sql.queryForList("""
                SELECT o.order_code,o.class_id,o.auto_place,o.checkout_url,o.transfer_reported_at FROM don_thanh_toan o LEFT JOIN lop_hoc c ON c.id=o.class_id
                LEFT JOIN hoc_phan m ON m.id=c.module_id
                WHERE o.student_id=? AND COALESCE(o.course_id,m.course_id)=? AND o.provider='COUNTER' AND o.status='PENDING'
                ORDER BY o.created_at DESC,o.order_code DESC LIMIT 1
                """,studentId,chosenCourse);
        if (!alreadyOpened.isEmpty()) {
            var existing = alreadyOpened.getFirst();
            if(cashCollection && (existing.get("checkout_url")!=null || existing.get("transfer_reported_at")!=null))
                throw new IllegalStateException("Đơn đã có thông tin chuyển khoản. Hãy xử lý VietQR hiện tại, không lập đơn thu tiền mặt trùng.");
            if (autoPlace && (!Boolean.TRUE.equals(existing.get("auto_place"))
                    || !java.util.Objects.equals(classId,existing.get("class_id")))) {
                throw new IllegalStateException("Học viên đã có đơn chờ thu cho khóa này. Hãy xử lý đơn hiện tại.");
            }
            long orderCode=((Number)existing.get("order_code")).longValue();
            if(cashCollection) sql.update("INSERT IGNORE INTO cash_handover(order_code) VALUES (?)",orderCode);
            return checkout(studentId,orderCode);
        }
        if (autoPlace && (preference == null || preference.getFinalizedAt()!=null
                || !preference.getStartDate().isAfter(sql.queryForObject("SELECT business_now FROM class_business_time WHERE class_id=?",java.time.LocalDateTime.class,preference.getId()).toLocalDate())
                || enrollments.countOccupiedSeats(classId)>=preference.getMaxStudents())) {
            throw new IllegalStateException("Lớp đã đầy hoặc không còn mở. Hãy chọn lớp khác.");
        }
        verifyStudentRegistration(student, chosenCourse);
        if (reportedOrder(studentId, chosenCourse) != null) {
            throw new IllegalStateException("Học viên đã báo chuyển khoản cho khóa này. Hãy chờ đối soát trước khi tạo đơn thu tại quầy.");
        }
        if (!course.isCatalogListed()) throw new IllegalStateException("Khóa học đã ngừng nhận đăng ký mới.");
        int tuition = courseTuition(course);
        if (tuition <= 0) throw new IllegalStateException("Học phí tại quầy phải lớn hơn 0.");
        var pricing = coupons.price(studentId,chosenCourse,tuition,couponCode);
        long code = UUID.randomUUID().getLeastSignificantBits() & ((1L << 52) - 1);
        sql.update("""
                UPDATE don_thanh_toan o LEFT JOIN lop_hoc c ON c.id=o.class_id
                LEFT JOIN hoc_phan m ON m.id=c.module_id SET o.status='CANCELLED'
                WHERE o.student_id=? AND COALESCE(o.course_id,m.course_id)=? AND o.provider='SEPAY' AND o.status='PENDING'
                  AND o.checkout_expires_at IS NOT NULL AND o.transfer_reported_at IS NULL
                """,studentId,chosenCourse);
        String invoice = createRegistration(studentId,classId,chosenCourse,pricing,"PENDING_PAYMENT");
        sql.update("""
                UPDATE dang_ky_hoc_phan e JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id
                SET e.preferred_shift=?,e.preferred_sessions=? WHERE d.invoice_id=?
                """,shift,sessions,invoice);
        sql.update("""
                INSERT INTO don_thanh_toan
                    (order_code,student_id,class_id,course_id,amount,provider,invoice_id,tuition_amount,discount_amount,coupon_id,coupon_code,preferred_shift,created_by_staff_id,auto_place)
                VALUES (?,?,?,?,?,'COUNTER',?,?,?,?,?,?,?,?)
                """,code,studentId,classId,chosenCourse,pricing.due(),invoice,pricing.tuition(),pricing.discount(),
                pricing.couponId(),pricing.code(),shift,creator,autoPlace);
        sql.update("INSERT INTO ma_don_hien_thi(order_code) VALUES (?)", code);
        if(cashCollection) sql.update("INSERT IGNORE INTO cash_handover(order_code) VALUES (?)",code);
        return checkout(studentId,code);
    }
    private Long reportedOrder(String studentId, String courseId) {
        return sql.query("""
                SELECT o.order_code FROM don_thanh_toan o
                LEFT JOIN lop_hoc c ON c.id=o.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
                WHERE o.student_id=? AND COALESCE(o.course_id,m.course_id)=? AND o.provider='SEPAY' AND o.status='PENDING'
                  AND o.transfer_reported_at IS NOT NULL
                ORDER BY o.created_at DESC LIMIT 1
                """, (row, index) -> row.getLong(1), studentId, courseId).stream().findFirst().orElse(null);
    }

    public Checkout checkout(String studentId, long code) {
        return sql.query("""
                SELECT o.order_code, o.amount, o.status, o.checkout_url, o.invoice_id, o.provider, o.receiving_account,
                       (SELECT CONCAT('HD_', LPAD(display_number, GREATEST(3, CHAR_LENGTH(display_number)), '0')) FROM ma_don_hien_thi WHERE order_code=o.order_code) AS display_order_code,
                       o.tuition_amount, o.discount_amount, o.retention_credit_applied, o.coupon_code,
                       CONCAT('HD-',LPAD(h.invoice_number,GREATEST(2,CHAR_LENGTH(h.invoice_number)),'0')) AS invoice_code, v.student_code,
                       EXISTS (SELECT 1 FROM cash_handover cash WHERE cash.order_code=o.order_code) AS cash_reported, %s AS expired, o.transfer_reported_at IS NOT NULL AS transfer_reported,
                       CASE WHEN o.provider='SEPAY' AND o.status='PENDING' AND o.transfer_reported_at IS NULL THEN
                           TIMESTAMPDIFF(MICROSECOND,CURRENT_TIMESTAMP(6),o.checkout_expires_at) DIV 1000 END AS remaining_ms
                FROM don_thanh_toan o JOIN hoc_vien v ON v.id=o.student_id
                LEFT JOIN hoa_don h ON h.id=o.invoice_id
                WHERE o.order_code=? AND o.student_id=?
                """.formatted(CHECKOUT_EXPIRED), (row, index) -> {
                    boolean online = "SEPAY".equals(row.getString("provider"));
                    Long remainingMillis = row.getObject("remaining_ms", Long.class);
                    boolean expired = row.getBoolean("expired");
                    String status = expired && remainingMillis != null ? "CANCELLED" : row.getString("status");
                    return new Checkout(row.getLong("order_code"), row.getInt("amount"), status,
                            row.getString("checkout_url"), row.getString("invoice_id"), row.getString("provider"),
                            online ? "EC" + code : null, online ? row.getString("checkout_url") : null,
                            row.getString("receiving_account"), row.getInt("tuition_amount"), row.getInt("discount_amount"),
                            row.getInt("retention_credit_applied"),row.getString("coupon_code"), expired, remainingMillis, row.getBoolean("transfer_reported"),
                            row.getString("invoice_code"), row.getString("student_code"), row.getBoolean("cash_reported"), row.getString("display_order_code"));
                }, code, studentId).stream().findFirst().orElseThrow(() ->
                        new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Checkout cancelCheckout(String studentId, long code) {
        students.findLockedById(studentId).orElseThrow();
        if ("COUNTER".equals(checkout(studentId, code).provider())) {
            throw new IllegalStateException("Liên hệ kế toán để hủy hóa đơn thu tại quầy.");
        }
        sql.update("""
                UPDATE don_thanh_toan SET status='CANCELLED'
                WHERE order_code=? AND student_id=? AND status='PENDING' AND transfer_reported_at IS NULL
                """, code, studentId);
        return checkout(studentId, code);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Checkout reportTransfer(String studentId, long code) {
        students.findLockedById(studentId).orElseThrow();
        var order = checkout(studentId, code);
        if (!"SEPAY".equals(order.provider()) || order.qrUrl() == null) {
            throw new IllegalStateException("Đơn không có mã chuyển khoản ngân hàng.");
        }
        if (allowsSelfConfirmation() && "PENDING".equals(order.status()) && !order.expired()) {
            Order pending = lockOrder(code);
            settle(code, pending.linkId(), "SELF-CONFIRMED-" + code, pending.amount());
            return checkout(studentId, code);
        }
        sql.update("""
                UPDATE don_thanh_toan o SET o.transfer_reported_at=CURRENT_TIMESTAMP(6)
                WHERE o.order_code=? AND o.student_id=? AND o.status='PENDING'
                  AND o.transfer_reported_at IS NULL AND NOT %s
                """.formatted(CHECKOUT_EXPIRED), code, studentId);
        return checkout(studentId, code);
    }

    @Scheduled(fixedDelay = 5000)
    public void cancelExpiredCheckouts() {
        sql.update("""
                UPDATE don_thanh_toan SET status='CANCELLED' WHERE provider='SEPAY' AND status='PENDING'
                  AND checkout_expires_at <= CURRENT_TIMESTAMP(6) AND transfer_reported_at IS NULL
                """);
    }

    public java.util.List<java.util.Map<String, Object>> studentOrders(String studentId, int page) {
        var orders = sql.queryForList("""
                SELECT o.order_code AS orderCode, co.name AS courseName,
                       CASE WHEN o.status='ENROLLED' THEN c.class_code END AS classCode,
                       o.amount, o.status, o.created_at AS createdAt, o.invoice_id AS invoiceId
                FROM don_thanh_toan o LEFT JOIN lop_hoc c ON c.id=o.class_id
                LEFT JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc co ON co.id=COALESCE(o.course_id,m.course_id)
                WHERE o.student_id=?
                """ + VISIBLE_ORDER + """
                ORDER BY o.created_at DESC, o.order_code DESC LIMIT 20 OFFSET ?
                """, studentId, (Math.max(1L, page) - 1) * 20);
        orders.forEach(order -> order.put("courseImageUrl", CourseImages.coverFor((String) order.get("courseName"))));
        return orders;
    }

    public java.util.Map<String,Object> tuitionSummary(String student) {
        return sql.queryForMap("""
                SELECT (SELECT COALESCE(SUM(total_paid),0) FROM hoa_don WHERE student_id=?) AS paid,
                       (SELECT COALESCE(SUM(COALESCE(h.total_due-h.total_paid,o.amount)),0)
                        FROM don_thanh_toan o LEFT JOIN hoa_don h ON h.id=o.invoice_id
                        WHERE o.student_id=? AND o.status='PENDING'
                """ + VISIBLE_ORDER + """
                          AND (h.id IS NULL OR h.status<>'PAID')) AS pending,
                       (SELECT COUNT(DISTINCT COALESCE(o.course_id,m.course_id)) FROM don_thanh_toan o
                        LEFT JOIN lop_hoc c ON c.id=o.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
                        WHERE o.student_id=? AND o.status IN ('ENROLLED','PAID_PENDING_ASSIGNMENT')) AS courses
                """,student,student,student);
    }

    public OrderPage browseOrders(String studentId, int page, String term, String status,
            java.time.LocalDate from, java.time.LocalDate to, String sort) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
        }
        if ("MY_COURSES".equals(status)) return browseRegisteredCourses(studentId,page,term,from,to,sort);
        StringBuilder scope = new StringBuilder("""
                FROM don_thanh_toan o LEFT JOIN lop_hoc c ON c.id=o.class_id
                LEFT JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc co ON co.id=COALESCE(o.course_id,m.course_id)
                LEFT JOIN hoa_don h ON h.id=o.invoice_id
                WHERE o.student_id=?
                """ + VISIBLE_ORDER);
        var args = new java.util.ArrayList<Object>();
        args.add(studentId);
        if (!term.isBlank()) {
            scope.append("""
                    AND LOCATE(CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci,
                        CONVERT(CONCAT_WS(' ',co.name,co.id,c.class_code,o.order_code,
                          IF(h.invoice_number IS NULL,NULL,CONCAT('HD-',LPAD(h.invoice_number,GREATEST(2,CHAR_LENGTH(h.invoice_number)),'0')))) USING utf8mb4)
                        COLLATE utf8mb4_0900_ai_ci) > 0
                    """);
            args.add(term.strip());
        }
        if ("PAID_OR_REPORTED".equals(status)) {
            scope.append(" AND (o.status IN ('PAID_PENDING_ASSIGNMENT','ENROLLED') OR (o.status='PENDING' AND o.transfer_reported_at IS NOT NULL))");
        } else if ("PAID".equals(status)) {
            scope.append(" AND o.status IN ('PAID_PENDING_ASSIGNMENT','ENROLLED')");
        } else if (!status.isBlank()) {
            scope.append(" AND o.status=?");
            args.add(status);
        }
        if (from != null) {
            scope.append(" AND o.created_at>=?");
            args.add(from.atStartOfDay());
        }
        if (to != null) {
            scope.append(" AND o.created_at < DATE_ADD(?, INTERVAL 1 DAY)");
            args.add(to);
        }
        long total = sql.queryForObject("SELECT COUNT(*) " + scope, Long.class, args.toArray());
        String orderBy = switch (sort) {
            case "oldest" -> "o.created_at ASC, o.order_code ASC";
            case "amount" -> "o.amount DESC, o.order_code DESC";
            default -> "o.created_at DESC, o.order_code DESC";
        };
        int currentPage = Math.max(1, Math.min(page, (int) Math.max(1, (total + 19) / 20)));
        args.add((currentPage - 1L) * 20);
        var items = sql.queryForList("""
                SELECT o.order_code AS orderCode, CONCAT('EC',o.order_code) AS displayOrderCode, co.id AS courseId, co.name AS courseName, co.description AS courseDescription,
                       CASE WHEN o.status='ENROLLED' THEN c.class_code END AS classCode,
                       CASE WHEN o.status='ENROLLED' THEN c.id END AS classId,
                       o.amount, h.total_paid AS paidAmount, o.status, o.provider,
                       (o.provider='COUNTER' AND o.checkout_url IS NOT NULL AND o.created_by_staff_id IS NOT NULL) AS hasStaffQr,
                       FALSE AS cashReported, o.transfer_reported_at IS NOT NULL AS transferReported,
                       o.preferred_shift AS preferredShift,o.preferred_days AS preferredDays,
                       o.created_at AS createdAt, o.invoice_id AS invoiceId,
                       IF(h.invoice_number IS NULL,NULL,CONCAT('HD-',LPAD(h.invoice_number,GREATEST(2,CHAR_LENGTH(h.invoice_number)),'0'))) AS invoiceCode
                """ + scope + " ORDER BY " + orderBy + " LIMIT 20 OFFSET ?", args.toArray());
        items.forEach(order -> order.put("courseImageUrl", CourseImages.coverFor((String) order.get("courseName"))));
        return new OrderPage(items, total, currentPage);
    }

    private OrderPage browseRegisteredCourses(String studentId, int page, String term,
            java.time.LocalDate from, java.time.LocalDate to, String sort) {
        StringBuilder scope = new StringBuilder("""
                FROM dang_ky_hoc_phan e
                JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id
                JOIN hoa_don h ON h.id=d.invoice_id AND h.student_id=e.student_id
                LEFT JOIN lop_hoc c ON c.id=e.class_id
                LEFT JOIN hoc_phan m ON m.id=c.module_id
                JOIN khoa_hoc co ON co.id=COALESCE(e.course_id,m.course_id)
                LEFT JOIN don_thanh_toan o ON o.order_code=(
                    SELECT MAX(p.order_code) FROM don_thanh_toan p
                    WHERE p.invoice_id=h.id AND p.student_id=e.student_id
                )
                WHERE e.student_id=? AND h.status='PAID'
                  AND e.status IN ('PAID_PENDING_ASSIGNMENT','CONFIRMED','COMPLETED')
                """);
        var args = new java.util.ArrayList<Object>();
        args.add(studentId);
        if (!term.isBlank()) {
            scope.append("""
                    AND LOCATE(CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci,
                        CONVERT(CONCAT_WS(' ',co.name,co.id,e.id,c.class_code,o.order_code,
                            CONCAT('HD-',LPAD(h.invoice_number,GREATEST(2,CHAR_LENGTH(h.invoice_number)),'0'))) USING utf8mb4) COLLATE utf8mb4_0900_ai_ci)>0
                    """);
            args.add(term.strip());
        }
        if (from != null) { scope.append(" AND e.registered_at>=?"); args.add(from.atStartOfDay()); }
        if (to != null) { scope.append(" AND e.registered_at<DATE_ADD(?, INTERVAL 1 DAY)"); args.add(to); }
        long total = sql.queryForObject("SELECT COUNT(*) " + scope, Long.class, args.toArray());
        int current = (int)Math.max(1,Math.min(page,(total+19)/20));
        args.add((current-1L)*20);
        String order = switch (sort) {
            case "oldest" -> "e.registered_at ASC,e.id ASC";
            case "amount" -> "h.total_due DESC,e.id DESC";
            default -> "e.registered_at DESC,e.id DESC";
        };
        var rows = sql.queryForList("""
                SELECT e.id AS enrollmentId,o.order_code AS orderCode,co.id AS courseId,
                       co.name AS courseName,co.description AS courseDescription,
                       CASE WHEN e.status<>'PAID_PENDING_ASSIGNMENT' THEN c.id END AS classId,
                       CASE WHEN e.status<>'PAID_PENDING_ASSIGNMENT' THEN c.class_code END AS classCode,
                       CASE WHEN e.status='CONFIRMED' THEN 'ENROLLED' ELSE e.status END AS status,
                       e.class_id AS placementClassId,e.preferred_shift AS preferredShift,
                       e.preferred_days AS preferredDays,c.start_date AS startDate,c.end_date AS endDate,
                       h.total_due AS amount,e.registered_at AS createdAt,h.id AS invoiceId,
                       CONCAT('HD-',LPAD(h.invoice_number,GREATEST(2,CHAR_LENGTH(h.invoice_number)),'0')) AS invoiceCode
                """ + scope + " ORDER BY " + order + " LIMIT 20 OFFSET ?",args.toArray());
        rows.forEach(row -> row.put("courseImageUrl", CourseImages.coverFor((String) row.get("courseName"))));
        return new OrderPage(rows,total,current);
    }
    public record OrderPage(java.util.List<java.util.Map<String, Object>> items, long total, int page) {}

    public java.util.List<String> registeredCourseIds(String studentId) {
        return sql.queryForList("""
                SELECT COALESCE(e.course_id,m.course_id) FROM dang_ky_hoc_phan e
                LEFT JOIN lop_hoc c ON c.id=e.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
                WHERE e.student_id=?
                UNION
                SELECT COALESCE(o.course_id,m.course_id) FROM don_thanh_toan o
                LEFT JOIN lop_hoc c ON c.id=o.class_id LEFT JOIN hoc_phan m ON m.id=c.module_id
                WHERE o.student_id=? AND o.status IN ('PAID_PENDING_ASSIGNMENT','ENROLLED')
                """, String.class, studentId, studentId);
    }

    private Student lockStudentForOrder(long code) {
        String studentId = sql.query("SELECT student_id FROM don_thanh_toan WHERE order_code=?",
                (row, index) -> row.getString(1), code).stream().findFirst().orElseThrow(() ->
                new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        return students.findLockedById(studentId).orElseThrow();
    }

    public java.util.List<java.util.Map<String, Object>> paymentReviews() {
        return sql.queryForList("""
                SELECT r.order_code AS orderCode, r.reference, r.amount AS receivedAmount,
                       o.amount AS expectedAmount, r.reason, r.resolution, r.resolved_by AS resolvedBy,
                       worker.full_name AS resolvedByName,r.resolution_note AS resolutionNote,r.resolved_at AS resolvedAt,
                       r.adjustment_refund AS refundAmount,r.adjustment_refund_reference AS refundReference,
                       SUM(CASE WHEN r.resolution IS NULL THEN r.amount ELSE 0 END) OVER (PARTITION BY r.order_code) AS openReceived,
                       COUNT(CASE WHEN r.resolution IS NULL THEN 1 END) OVER (PARTITION BY r.order_code) AS openReceiptCount,
                       r.target_class_id AS targetClassId, r.resolved_invoice_id AS resolvedInvoiceId,
                       o.student_id AS studentId, person.full_name AS studentName,
                       COALESCE(c.class_code, CONCAT('Khóa học: ', k.name)) AS classCode, r.received_at AS receivedAt, o.status AS orderStatus,
                       (o.link_id=CONCAT('sepay-demo-',o.order_code) OR
                        o.link_id=CONCAT('demo-',o.order_code)) AS demo
                FROM bien_nhan_thanh_toan r JOIN don_thanh_toan o ON o.order_code = r.order_code
                LEFT JOIN lop_hoc c ON c.id = o.class_id
                LEFT JOIN hoc_phan m ON m.id=c.module_id
                LEFT JOIN khoa_hoc k ON k.id=COALESCE(o.course_id,m.course_id)
                JOIN hoc_vien student ON student.id=o.student_id JOIN nguoi_dung person ON person.id=student.user_id
                LEFT JOIN nhan_vien reviewer ON reviewer.id=r.resolved_by LEFT JOIN nguoi_dung worker ON worker.id=reviewer.user_id
                WHERE r.reason IS NOT NULL ORDER BY r.received_at DESC
                """);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void settle(long code, String linkId, String reference, long amount) {
        Student student = lockStudentForOrder(code);
        Order order=lockOrder(code);
        if (!linkId.equals(order.linkId())) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "Payment link is not associated with this order");
        }
        if (sql.queryForObject("SELECT COUNT(*) FROM bien_nhan_thanh_toan WHERE reference = ?",
                Long.class, reference) > 0) return;

        Classroom classroom = order.classId()==null ? null : classes.findById(order.classId()).orElse(null);
        String reason = reviewReason(order, student, classroom, amount);
        sql.update("INSERT INTO bien_nhan_thanh_toan (reference, order_code, amount, reason) VALUES (?, ?, ?, ?)",
                reference, code, amount, reason);
        if (reason != null) {
            int updated = order.expired() ? 0 : sql.update(
                    "UPDATE don_thanh_toan SET status='REVIEW' WHERE order_code=? AND status='PENDING'", code);
            if (updated == 1 || order.expired() || "CANCELLED".equals(order.status())) {
                notifications.notifyStudent(order.studentId(), "Kế toán đang đối soát giao dịch thanh toán " + code + ".");
            }
            return;
        }
        String invoiceId = createRegistration(order.studentId(), order.classId(), order.classId()==null ? order.courseId() : null,
                order.pricing(),"PAID_PENDING_ASSIGNMENT");
        savePreferences(invoiceId,order.shift(),order.days());
        coupons.consume(order.pricing(),order.studentId(),code,invoiceId);
        sql.update("""
                INSERT INTO giao_dich (id, invoice_id, amount, paid_at, method, reference_code, status)
                VALUES (?, ?, ?, CURRENT_TIMESTAMP, 'BANK_TRANSFER', ?, 'SUCCESS')
                """, UUID.randomUUID().toString(), invoiceId, amount, reference);
        sql.update("UPDATE don_thanh_toan SET status='PAID_PENDING_ASSIGNMENT', invoice_id=? WHERE order_code=?", invoiceId, code);
        notifications.notifyStudent(order.studentId(),
                "Đã thanh toán đủ. Đào tạo sẽ chọn lớp cho đăng ký.");
        notifications.notifyRole("TRAINING_STAFF","course-order-paid:"+code,"PLACEMENT",
                "Đăng ký khóa học đã thanh toán và đang chờ xếp lớp.","placement");
    }

    private String reviewReason(Order order, Student student, Classroom classroom, long amount) {
        if ("CANCELLED".equals(order.status())) return "Đã nhận tiền cho đơn bị hủy. Cần hoàn toàn bộ khoản đã nhận.";
        if (!"PENDING".equals(order.status())) return "Đơn đã được xử lý hoặc đang chờ đối soát.";
        if (order.expired()) return "Tiền đến sau khi mã thanh toán hết hạn. Cần đối soát và hoàn tiền.";
        if (amount != order.amount()) return amount < order.amount()
                ? "Số tiền nhận được thiếu so với học phí." : "Số tiền nhận được thừa so với học phí.";
        try {
            if (classroom==null) {
                verifyStudentRegistration(student,order.courseId());
                Course course=courses.findById(order.courseId()).orElseThrow();
                if (!course.isCatalogListed()) return "Khóa học đã ngừng nhận đăng ký mới.";
            } else verifyRegistration(student, classroom);
            coupons.validateSaved(order.studentId(),classroom==null ? order.courseId() : courseId(classroom),order.pricing());
            return null;
        } catch (IllegalStateException error) {
            return error.getMessage();
        }
    }

    public java.util.List<java.util.Map<String, Object>> reviewClasses(String reference) {
        return sql.queryForList("""
                SELECT c.id, c.class_code AS classCode,
                       c.max_students - (SELECT COUNT(*) FROM dang_ky_hoc_phan e
                         WHERE e.class_id = c.id AND e.status IN ('CONFIRMED', 'COMPLETED')) AS remainingSeats
                FROM bien_nhan_thanh_toan r JOIN don_thanh_toan o ON o.order_code = r.order_code
                LEFT JOIN lop_hoc original ON original.id = o.class_id
                LEFT JOIN hoc_phan original_module ON original_module.id=original.module_id
                JOIN hoc_phan target_module ON target_module.course_id=COALESCE(original_module.course_id,o.course_id)
                JOIN lop_hoc c ON c.module_id=target_module.id
                WHERE r.reference = ? AND r.reason IS NOT NULL AND r.resolution IS NULL
                  AND o.status='REVIEW'
                  AND c.status = 'OPEN' AND target_module.status='ACTIVE' AND (original.id IS NULL OR c.id <> original.id)
                HAVING remainingSeats > 0 ORDER BY c.class_code
                """, reference);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void resolveReview(String reference, String employeeId, String action, String targetId, String note, BigDecimal confirmedReceived, String refundReference) {
        if ("TRANSFER".equals(action) && (targetId == null || targetId.isBlank())) {
            throw new IllegalArgumentException("Hãy chọn lớp nhận.");
        }
        Long code = sql.query("SELECT order_code FROM bien_nhan_thanh_toan WHERE reference = ?",
                (row, index) -> row.getLong(1), reference).stream().findFirst().orElseThrow(() ->
                new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        Student student = lockStudentForOrder(code);
        var order = sql.queryForMap("SELECT * FROM don_thanh_toan WHERE order_code = ? FOR UPDATE", code);
        var receipt = sql.queryForMap("SELECT * FROM bien_nhan_thanh_toan WHERE reference = ? FOR UPDATE", reference);
        if (receipt.get("reason") == null) throw new IllegalStateException("Giao dịch không cần đối soát.");
        if (receipt.get("resolution") != null) {
            if (action.equals(receipt.get("resolution"))
                    && (!java.util.Set.of("TRANSFER","ADJUST").contains(action)
                        || java.util.Objects.equals(targetId, receipt.get("target_class_id")))) return;
            throw new IllegalStateException("Giao dịch đã được xử lý.");
        }
        String studentId = (String) order.get("student_id");
        if ("ADJUST".equals(action)) {
            adjustReview(reference, employeeId, targetId, note, confirmedReceived, refundReference, code, student, order);
            return;
        }
        String invoiceId = null;
        if ("TRANSFER".equals(action)) {
            if (!"REVIEW".equals(order.get("status")) || order.get("invoice_id") != null) {
                throw new IllegalStateException("Đơn đã có kết quả xử lý, hãy đối soát hoàn tiền.");
            }
            Classroom target = classes.findLockedById(targetId).orElseThrow(() ->
                    new IllegalArgumentException("Không tìm thấy lớp nhận."));
            String sourceCourseId = (String) order.get("course_id");
            Classroom original = order.get("class_id")==null ? null : classes.findById((String) order.get("class_id")).orElseThrow();
            if (original!=null) sourceCourseId=courseId(original);
            if ((original!=null && target.getId().equals(original.getId())) || !courseId(target).equals(sourceCourseId)) {
                throw new IllegalStateException("Chọn lớp khác thuộc cùng khóa học.");
            }
            BigDecimal received = new BigDecimal(receipt.get("amount").toString());
            var pricing=pricing(order);
            if (received.compareTo(BigDecimal.valueOf(pricing.due()))!=0) {
                throw new IllegalStateException("Khoản đã nhận phải bằng học phí sau giảm giá của đơn.");
            }
            verifyRegistration(student, target);
            if (!"OPEN".equals(target.getStatus())) throw new IllegalStateException("Lớp nhận đã đóng.");
            if (enrollments.countOccupiedSeats(targetId)>=target.getMaxStudents()) {
                throw new IllegalStateException("Lớp nhận đã hết chỗ.");
            }
            coupons.validateSaved(studentId,courseId(target),pricing);
            invoiceId = registerReviewedPayment(reference,employeeId,code,order,targetId,pricing);
        } else if ("REFUND_DEMO".equals(action)) {
            if (!java.util.Set.of("demo-" + code,"sepay-demo-" + code).contains(order.get("link_id"))) {
                throw new IllegalStateException("Chỉ ghi nhận hoàn tiền demo cho giao dịch demo.");
            }
            sql.update("UPDATE don_thanh_toan SET status = 'REFUNDED' WHERE order_code = ? AND status = 'REVIEW'", code);
            notifications.notifyStudent(studentId, "Đã ghi nhận hoàn tiền demo cho đơn " + code + ".");
        } else if ("REFUND_CONFIRMED".equals(action)) {
            if (java.util.Objects.equals(order.get("link_id"), "sepay-demo-" + code)
                    || java.util.Objects.equals(order.get("link_id"), "demo-" + code)) {
                throw new IllegalStateException("Hãy dùng chức năng hoàn tiền demo.");
            }
            sql.update("UPDATE don_thanh_toan SET status='REFUNDED' WHERE order_code=? AND status='REVIEW'", code);
            notifications.notifyStudent(studentId, "Kế toán đã xác nhận hoàn tiền cho giao dịch của đơn " + code + ".");
        } else {
            throw new IllegalArgumentException("Thao tác không hợp lệ.");
        }
        sql.update("""
                UPDATE bien_nhan_thanh_toan SET resolution = ?, resolved_by = ?, resolved_at = CURRENT_TIMESTAMP,
                target_class_id = ?, resolved_invoice_id = ?, resolution_note = ? WHERE reference = ?
                """, action, employeeId, "TRANSFER".equals(action) ? targetId : null, invoiceId, note, reference);
    }
    private void adjustReview(String reference, String employeeId, String targetId, String note,
            BigDecimal confirmedReceived, String refundReference, long code, Student student, java.util.Map<String,Object> order) {
        if (!"REVIEW".equals(order.get("status")) || order.get("invoice_id") != null) {
            throw new IllegalStateException("Đơn đã có kết quả xử lý, hãy đối soát hoàn tiền.");
        }
        BigDecimal received = sql.queryForObject("""
                SELECT COALESCE(SUM(amount),0) FROM bien_nhan_thanh_toan
                WHERE order_code=? AND reason IS NOT NULL AND resolution IS NULL
                """,BigDecimal.class,code);
        if (confirmedReceived==null || confirmedReceived.compareTo(received)!=0) {
            throw new IllegalStateException("Số tiền đã nhận thay đổi. Hãy mở lại giao dịch để kiểm tra.");
        }
        var pricing = pricing(order);
        BigDecimal due = BigDecimal.valueOf(pricing.due());
        if (due.signum()==0) throw new IllegalStateException("Đơn miễn phí cần hoàn toàn bộ khoản đã nhận.");
        BigDecimal refund = received.subtract(due);
        if (refund.signum()<0) {
            throw new IllegalStateException("Chưa nhận đủ khoản bổ sung qua SePay.");
        }
        boolean demo = java.util.Set.of("demo-"+code,"sepay-demo-"+code).contains(order.get("link_id"));
        String refundProof = refundReference==null ? "" : refundReference.strip();
        if (refund.signum()>0 && !demo && refundProof.isEmpty()) {
            throw new IllegalStateException("Nhập mã chứng từ đã hoàn phần tiền thừa.");
        }
        if (refund.signum()<=0 && !refundProof.isEmpty()) {
            throw new IllegalArgumentException("Đơn không có phần tiền thừa để hoàn.");
        }

        String originalId = (String) order.get("class_id");
        String destinationId = targetId==null ? originalId : targetId;
        if (destinationId==null) throw new IllegalArgumentException("Hãy chọn lớp nhận cho đăng ký theo khóa học.");
        Classroom target = classes.findLockedById(destinationId).orElseThrow(() ->
                new IllegalArgumentException("Không tìm thấy lớp nhận."));
        Classroom original = originalId==null ? null : classes.findById(originalId).orElseThrow();
        String course = original==null ? (String)order.get("course_id") : courseId(original);
        if (!course.equals(courseId(target))) throw new IllegalStateException("Lớp nhận phải thuộc cùng khóa học.");
        if (targetId!=null && !"OPEN".equals(target.getStatus())) throw new IllegalStateException("Lớp nhận đã đóng.");
        if (targetId!=null && enrollments.countOccupiedSeats(destinationId)>=target.getMaxStudents()) {
            throw new IllegalStateException("Lớp nhận đã hết chỗ.");
        }
        verifyRegistration(student,target);
        String studentId = (String) order.get("student_id");
        coupons.validateSaved(studentId,course,pricing);
        String invoiceId = registerReviewedPayment(reference,employeeId,code,order,destinationId,pricing);
        sql.update("""
                UPDATE bien_nhan_thanh_toan SET resolution='ADJUST',resolved_by=?,resolved_at=CURRENT_TIMESTAMP,
                    target_class_id=?,resolved_invoice_id=?,resolution_note=?
                WHERE order_code=? AND reason IS NOT NULL AND resolution IS NULL
                """,employeeId,targetId,invoiceId,note,code);
        if (refund.signum()>0) {
            sql.update("""
                    UPDATE bien_nhan_thanh_toan SET adjustment_refund=?,adjustment_refund_reference=? WHERE reference=?
                    """,refund,refundProof.isEmpty() ? null : refundProof,reference);
        }
    }

    private String registerReviewedPayment(String reference,String employeeId,long code,java.util.Map<String,Object> order,
            String targetId,CouponService.Pricing pricing) {
        String studentId = (String)order.get("student_id");
        String invoiceId = createRegistration(studentId,targetId,pricing,"PAID_PENDING_ASSIGNMENT");
        savePreferences(invoiceId,(String)order.get("preferred_shift"),(String)order.get("preferred_days"));
        coupons.consume(pricing,studentId,code,invoiceId);
        sql.update("""
                INSERT INTO giao_dich(id,invoice_id,collected_by,amount,paid_at,method,reference_code,status)
                VALUES (?,?,?,?,CURRENT_TIMESTAMP,'BANK_TRANSFER',?,'SUCCESS')
                """,UUID.randomUUID().toString(),invoiceId,employeeId,BigDecimal.valueOf(pricing.due()),reference);
        sql.update("""
                UPDATE don_thanh_toan SET status='PAID_PENDING_ASSIGNMENT',invoice_id=?,class_id=? WHERE order_code=?
                """,invoiceId,targetId,code);
        notifications.notifyStudent(studentId,"Kế toán đã xác nhận khoản thu. Đăng ký đang chờ Đào tạo xếp lớp.");
        return invoiceId;
    }

    public record Checkout(long orderCode, int amount, String status, String checkoutUrl, String invoiceId, String provider, String paymentCode, String qrUrl, String receivingAccount, int tuitionAmount, int discountAmount, int retentionCreditApplied, String couponCode, boolean expired, Long remainingMillis, boolean transferReported, String invoiceCode, String studentCode, boolean cashReported, String displayOrderCode) {}
    private record Order(String studentId,String classId,String courseId,String shift,String days,int amount,String linkId,String status,CouponService.Pricing pricing,boolean expired) {}

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Checkout confirmFree(String studentId,long code) {
        Student student=students.findLockedById(studentId).orElseThrow();
        Order order=lockOrder(code);
        if (!studentId.equals(order.studentId())) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
        if (order.amount()!=0) throw new IllegalStateException("Đơn cần thanh toán qua SePay.");
        if ("ENROLLED".equals(order.status()) || "PAID_PENDING_ASSIGNMENT".equals(order.status())) return checkout(studentId,code);
        if (!"PENDING".equals(order.status()) || order.expired()) throw new IllegalStateException("Đơn không còn hiệu lực.");
        Classroom classroom=order.classId()==null ? null : classes.findLockedById(order.classId()).orElseThrow();
        String selectedCourse=classroom==null ? order.courseId() : courseId(classroom);
        if (classroom==null) {
            verifyStudentRegistration(student,selectedCourse);
            Course course=courses.findById(selectedCourse).orElseThrow();
            if (!course.isCatalogListed()) throw new IllegalStateException("Khóa học đã ngừng nhận đăng ký mới.");
        } else verifyRegistration(student,classroom);
        coupons.validateSaved(studentId,selectedCourse,order.pricing());
        String invoice=createRegistration(studentId,order.classId(),classroom==null ? selectedCourse : null,order.pricing(),"PAID_PENDING_ASSIGNMENT");
        savePreferences(invoice,order.shift(),order.days());
        coupons.consume(order.pricing(),studentId,code,invoice);
        sql.update("UPDATE don_thanh_toan SET status='PAID_PENDING_ASSIGNMENT',invoice_id=? WHERE order_code=?",invoice,code);
        notifications.notifyStudent(studentId,"Đã xác nhận học phí 0 ₫. Đăng ký đang chờ xếp lớp.");
        notifications.notifyRole("TRAINING_STAFF","course-order-paid:"+code,"PLACEMENT",
                "Đăng ký khóa học miễn phí đã thanh toán và đang chờ xếp lớp.","placement");
        return checkout(studentId,code);
    }

    private Order lockOrder(long code) {
        var row=sql.queryForList("""
                SELECT o.*, %s AS expired
                FROM don_thanh_toan o WHERE order_code=? FOR UPDATE
                """.formatted(CHECKOUT_EXPIRED),code).stream().findFirst()
                .orElseThrow(()->new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        return new Order((String)row.get("student_id"),(String)row.get("class_id"),(String)row.get("course_id"),(String)row.get("preferred_shift"),(String)row.get("preferred_days"),((Number)row.get("amount")).intValue(),
                (String)row.get("link_id"),(String)row.get("status"),pricing(row),
                Boolean.TRUE.equals(row.get("expired")) ||
                        (row.get("expired") instanceof Number value && value.intValue() == 1));
    }

    private CouponService.Pricing pricing(java.util.Map<String,Object> row) {
        return new CouponService.Pricing(((Number)row.get("tuition_amount")).intValue(),
                ((Number)row.get("discount_amount")).intValue(),(String)row.get("coupon_id"),(String)row.get("coupon_code"));
    }

    private String courseId(Classroom classroom) {
        return modules.findById(classroom.getModuleId()).orElseThrow().getCourseId();
    }

    private int courseTuition(Course course) {
        BigDecimal tuition = course.getTuition();
        if (tuition == null) throw new IllegalStateException("Khóa học chưa được thiết lập học phí.");
        try {
            return tuition.intValueExact();
        } catch (ArithmeticException invalid) {
            throw new IllegalStateException("Học phí của khóa phải là số nguyên VND hợp lệ.");
        }
    }
    private void verifyAvailable(Student student, Classroom classroom) {
        String studentId = student.getId();
        String classId = classroom.getId();
        if (!"ACTIVE".equals(student.getStatus()) || !"OPEN".equals(classroom.getStatus())) {
            throw new IllegalStateException("Student or class is not open for registration");
        }
        Module module = modules.findById(classroom.getModuleId()).orElseThrow();
        Course course = courses.findById(module.getCourseId()).orElseThrow();
        if (!"ACTIVE".equals(module.getStatus()) || !"ACTIVE".equals(course.getStatus())) {
            throw new IllegalStateException("Course or module is inactive");
        }
        if (module.getSequenceNumber() > 1 && enrollments.countCompletedPrerequisite(
                studentId, course.getId(), module.getSequenceNumber() - 1) == 0) {
            throw new IllegalStateException("Prerequisite is not completed");
        }
        if (enrollments.findByStudentIdAndClassId(studentId, classId).isPresent()) {
            throw new IllegalStateException("Bạn đã có đăng ký cho lớp này.");
        }
        if (enrollments.countActiveModule(studentId, module.getId()) > 0) {
            throw new IllegalStateException("Module is already registered");
        }
        if (enrollments.countOccupiedSeats(classId) >= classroom.getMaxStudents()) {
            throw new IllegalStateException("Lớp đã hết chỗ.");
        }
        if (enrollments.countScheduleConflicts(studentId, classId) > 0) {
            throw new IllegalStateException("Class schedule overlaps existing registration");
        }
    }

    private void savePreferences(String invoiceId,String shift,String days) {
        sql.update("""
                UPDATE dang_ky_hoc_phan e JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id
                SET e.preferred_shift=?,e.preferred_days=? WHERE d.invoice_id=?
                """,shift,days,invoiceId);
    }

    private void saveShift(String invoiceId,String shift) {
        sql.update("""
                UPDATE dang_ky_hoc_phan e JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id
                SET e.preferred_shift=? WHERE d.invoice_id=?
                """,shift,invoiceId);
    }

    private void verifyRegistration(Student student, Classroom preference) {
        var module = modules.findById(preference.getModuleId()).orElseThrow();
        var course = courses.findLockedById(module.getCourseId()).orElseThrow();
        if (!"ACTIVE".equals(module.getStatus()) || !"ACTIVE".equals(course.getStatus())) {
            throw new IllegalStateException("Khóa học đã ngừng đăng ký.");
        }
        verifyStudentRegistration(student, course.getId());
    }

    private void verifyStudentRegistration(Student student, String courseId) {
        new DemoScopeService(sql).requirePair(student.getId(),courseId);
        if (!"ACTIVE".equals(student.getStatus())) throw new IllegalStateException("Học viên không hoạt động.");
        if (registeredCourseIds(student.getId()).contains(courseId)) {
            throw new IllegalStateException("Học viên đã có đăng ký cho khóa này.");
        }
    }

    private String createRegistration(String studentId, String classId, CouponService.Pricing pricing, String enrollmentStatus) {
        return createRegistration(studentId, classId, null, pricing, enrollmentStatus);
    }

    private String createRegistration(String studentId, String classId, String courseId, CouponService.Pricing pricing, String enrollmentStatus) {
        BigDecimal tuition=BigDecimal.valueOf(pricing.tuition());
        BigDecimal discount=BigDecimal.valueOf(pricing.discount());
        BigDecimal due=BigDecimal.valueOf(pricing.due());
        if (tuition == null || tuition.signum() < 0) {
            throw new IllegalStateException("Invalid module tuition");
        }
        Enrollment enrollment = new Enrollment();
        enrollment.setId(UUID.randomUUID().toString());
        enrollment.setStudentId(studentId);
        enrollment.setClassId(classId);
        enrollment.setCourseId(courseId);
        enrollment.setRegisteredAt(LocalDateTime.now());
        enrollment.setAppliedTuition(tuition);
        enrollment.setStatus(enrollmentStatus);
        enrollment.setCoursePriced(true);
        enrollments.saveAndFlush(enrollment);

        Invoice invoice = new Invoice();
        invoice.setId(UUID.randomUUID().toString());
        invoice.setStudentId(studentId);
        invoice.setCreatedAt(LocalDateTime.now());
        invoice.setDiscount(discount);
        invoice.setVoucherId(pricing.couponId());
        invoice.setTotalDue(due);
        boolean paid = !"PENDING_PAYMENT".equals(enrollmentStatus);
        invoice.setTotalPaid(paid ? due : BigDecimal.ZERO);
        invoice.setStatus(paid ? "PAID" : "UNPAID");
        invoices.saveAndFlush(invoice);

        InvoiceItem item = new InvoiceItem();
        item.setId(UUID.randomUUID().toString());
        item.setInvoiceId(invoice.getId());
        item.setEnrollmentId(enrollment.getId());
        item.setAmount(tuition);
        item.setDiscount(discount);
        item.setTotal(due);
        items.saveAndFlush(item);
        return invoice.getId();
    }

    /** Opens an ordinary payable invoice/order with a separately audited retention offset. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RetentionOrder createRetentionOrder(String studentId, String courseId, String classId, BigDecimal credit) {
        var course = courses.findLockedById(courseId).orElseThrow();
        if (!"ACTIVE".equals(course.getStatus())) throw new IllegalStateException("Khóa học đã ngừng đăng ký.");
        int tuition = courseTuition(course);
        BigDecimal price = BigDecimal.valueOf(tuition);
        if (credit == null || credit.signum() <= 0 || credit.compareTo(price) > 0)
            throw new IllegalArgumentException("Giá trị đối trừ không hợp lệ.");
        String invoiceId = createRegistration(studentId, null, courseId,
                new CouponService.Pricing(tuition, 0, null, null), "PENDING_PAYMENT");
        BigDecimal due = price.subtract(credit);
        sql.update("UPDATE hoa_don SET total_due=?,total_paid=?,status=? WHERE id=?",
                due, due.signum()==0 ? due : BigDecimal.ZERO, due.signum()==0 ? "PAID" : "UNPAID", invoiceId);
        sql.update("UPDATE chi_tiet_hoa_don SET total=?,retention_credit_applied=? WHERE invoice_id=?",
                due, credit, invoiceId);
        sql.update("UPDATE hoa_don SET retention_credit_applied=? WHERE id=?", credit, invoiceId);
        String enrollmentId = sql.queryForObject("SELECT enrollment_id FROM chi_tiet_hoa_don WHERE invoice_id=?", String.class, invoiceId);
        if (due.signum()==0) sql.update("UPDATE dang_ky_hoc_phan SET status='PAID_PENDING_ASSIGNMENT' WHERE id=?", enrollmentId);
        long orderCode;
        do { orderCode = UUID.randomUUID().getLeastSignificantBits() & ((1L << 52) - 1); }
        while (sql.queryForObject("SELECT COUNT(*) FROM don_thanh_toan WHERE order_code=?", Long.class, orderCode)>0);
        sql.update("""
                INSERT INTO don_thanh_toan(order_code,student_id,class_id,course_id,amount,provider,invoice_id,
                  tuition_amount,discount_amount,retention_credit_applied,status,auto_place)
                VALUES (?,?,?,?,?,'COUNTER',?,?,0,?,'PENDING',TRUE)
                """, orderCode,studentId,classId,courseId,due.intValueExact(),invoiceId,tuition,credit.intValueExact());
        sql.update("INSERT INTO ma_don_hien_thi(order_code) VALUES (?)",orderCode);
        if (due.signum()==0) sql.update("UPDATE don_thanh_toan SET status='PAID_PENDING_ASSIGNMENT' WHERE order_code=?",orderCode);
        return new RetentionOrder(enrollmentId, invoiceId, orderCode, due, tuition);
    }

    public record RetentionOrder(String enrollmentId, String invoiceId, long orderCode, BigDecimal amountDue, int tuition) {}
}
