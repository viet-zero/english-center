package vn.edu.center.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.center.entity.*;
import vn.edu.center.entity.Module;
import vn.edu.center.repository.*;

@Service
public class EnrollmentService {
    private final JdbcTemplate sql;
    private final StudentRepository students;
    private final ClassroomRepository classes;
    private final ModuleRepository modules;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final InvoiceRepository invoices;
    private final InvoiceItemRepository items;
    private final NotificationService notifications;
    private final CashShiftService shifts;
    private final SePayClient sepay;
    private final CouponService coupons;

    public EnrollmentService(StudentRepository students, ClassroomRepository classes,
            ModuleRepository modules, CourseRepository courses, EnrollmentRepository enrollments,
            InvoiceRepository invoices, InvoiceItemRepository items, JdbcTemplate sql,
            NotificationService notifications, CashShiftService shifts, SePayClient sepay, CouponService coupons) {
        this.sql = sql;
        this.students = students;
        this.classes = classes;
        this.modules = modules;
        this.courses = courses;
        this.enrollments = enrollments;
        this.invoices = invoices;
        this.items = items;
        this.notifications = notifications;
        this.shifts = shifts;
        this.sepay = sepay;
        this.coupons = coupons;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Checkout openCoursePayment(String studentId, String courseId, String couponCode, String shift, boolean counter) {
        students.findLockedById(studentId).orElseThrow();
        var anchors = sql.queryForList("""
                SELECT c.id FROM lop_hoc c
                JOIN hoc_phan m ON m.id=c.module_id
                JOIN khoa_hoc k ON k.id=m.course_id
                WHERE m.course_id=? AND m.status='ACTIVE' AND k.status='ACTIVE'
                ORDER BY EXISTS (
                    SELECT 1 FROM don_thanh_toan o WHERE o.class_id=c.id
                    AND o.student_id=? AND o.status='PENDING' AND o.provider=?
                ) DESC, (c.status='OPEN') DESC, c.start_date DESC, c.id
                LIMIT 1
                """, String.class, courseId, studentId, counter ? "COUNTER" : "SEPAY");
        if (anchors.isEmpty()) {
            throw new IllegalStateException("Khóa học chưa được Đào tạo chuẩn bị để nhận đăng ký.");
        }
        // The linked class keeps existing orders and invoices compatible until training assigns the actual class.
        String anchor = anchors.getFirst();
        return counter ? openCounter(studentId, anchor, shift) : openCheckout(studentId, anchor, couponCode, shift);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Checkout openCheckout(String studentId, String classId, String couponCode, String shift) {
        Student student = students.findLockedById(studentId).orElseThrow();
        Classroom classroom = classes.findLockedById(classId).orElseThrow();
        verifyRegistration(student, classroom);
        int amount;
        try {
            amount = courseTuition(classroom);
        } catch (ArithmeticException error) {
            throw new IllegalStateException("Học phí phải là số nguyên VND.");
        }
        if (amount <= 0) throw new IllegalStateException("Học phí phải lớn hơn 0.");
        long code = UUID.randomUUID().getLeastSignificantBits() & ((1L << 52) - 1);
        var pricing=coupons.price(studentId,courseId(classroom),amount,couponCode);
        var pending = sql.query("""
                SELECT o.order_code FROM don_thanh_toan o
                WHERE o.student_id=? AND o.class_id=? AND o.status='PENDING' AND o.provider='SEPAY'
                  AND o.tuition_amount=? AND o.discount_amount=? AND o.coupon_id <=> ? AND o.preferred_shift <=> ?
                  AND (o.amount=0 OR o.created_at > CURRENT_TIMESTAMP - INTERVAL 15 MINUTE)
                ORDER BY o.created_at DESC, o.order_code DESC LIMIT 1
                """, (row, index) -> row.getLong(1), studentId, classId,
                pricing.tuition(), pricing.discount(), pricing.couponId(),shift);
        if (!pending.isEmpty()) return checkout(studentId, pending.getFirst());
        sql.update("""
                UPDATE don_thanh_toan o JOIN lop_hoc c ON c.id=o.class_id
                JOIN hoc_phan m ON m.id=c.module_id
                SET o.status='CANCELLED'
                WHERE o.student_id=? AND m.course_id=? AND o.status='PENDING'
                """, studentId, courseId(classroom));
        var link=pricing.due()==0 ? new SePayClient.Link("free-"+code,null,null) : sepay.create(code,pricing.due());
        sql.update("""
                INSERT INTO don_thanh_toan(order_code,student_id,class_id,amount,provider,link_id,checkout_url,receiving_account,
                    tuition_amount,discount_amount,coupon_id,coupon_code,preferred_shift)
                VALUES (?,?,?,?,'SEPAY',?,?,?,?,?,?,?,?)
                """,code,studentId,classId,pricing.due(),link.paymentLinkId(),link.checkoutUrl(),link.accountNumber(),
                pricing.tuition(),pricing.discount(),pricing.couponId(),pricing.code(),shift);
        return checkout(studentId,code);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Checkout openCounter(String studentId, String classId, String shift) {
        return openCounter(studentId, classId, shift, null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Checkout openCounter(String studentId, String classId, String shift, String creator) {
        Student student = students.findLockedById(studentId).orElseThrow();
        Classroom classroom = classes.findLockedById(classId).orElseThrow();
        var alreadyOpened = sql.query("""
                SELECT o.order_code FROM don_thanh_toan o JOIN lop_hoc c ON c.id=o.class_id
                JOIN hoc_phan m ON m.id=c.module_id
                WHERE o.student_id=? AND m.course_id=? AND o.provider='COUNTER' AND o.status='PENDING'
                ORDER BY o.created_at DESC,o.order_code DESC LIMIT 1
                """,(row,index) -> row.getLong(1),studentId,courseId(classroom));
        if (!alreadyOpened.isEmpty()) return checkout(studentId,alreadyOpened.getFirst());
        verifyRegistration(student,classroom);
        int tuition = courseTuition(classroom);
        if (tuition <= 0) throw new IllegalStateException("Học phí tại quầy phải lớn hơn 0.");
        var pricing = new CouponService.Pricing(tuition,0,null,null);
        long code = UUID.randomUUID().getLeastSignificantBits() & ((1L << 52) - 1);
        sql.update("""
                UPDATE don_thanh_toan o JOIN lop_hoc c ON c.id=o.class_id
                JOIN hoc_phan m ON m.id=c.module_id SET o.status='CANCELLED'
                WHERE o.student_id=? AND m.course_id=? AND o.status='PENDING' AND o.provider<>'COUNTER'
                """,studentId,courseId(classroom));
        String invoice = createRegistration(studentId,classId,pricing,"PENDING_PAYMENT");
        saveShift(invoice,shift);
        sql.update("""
                INSERT INTO don_thanh_toan
                    (order_code,student_id,class_id,amount,provider,invoice_id,tuition_amount,discount_amount,preferred_shift,created_by_staff_id)
                VALUES (?,?,?,?,'COUNTER',?,?,0,?,?)
                """,code,studentId,classId,tuition,invoice,tuition,shift,creator);
        return checkout(studentId,code);
    }
    public Checkout checkout(String studentId, long code) {
        return sql.query("""
                SELECT order_code, amount, status, checkout_url, invoice_id, provider, receiving_account,
                       tuition_amount, discount_amount, coupon_code,
                       (provider='SEPAY' AND amount > 0 AND created_at <= CURRENT_TIMESTAMP - INTERVAL 15 MINUTE) AS expired
                FROM don_thanh_toan WHERE order_code = ? AND student_id = ?
                """, (row, index) -> new Checkout(row.getLong("order_code"), row.getInt("amount"),
                row.getString("status"), row.getString("checkout_url"), row.getString("invoice_id"), row.getString("provider"),
                "SEPAY".equals(row.getString("provider")) ? "EC"+code : null,
                "SEPAY".equals(row.getString("provider")) ? row.getString("checkout_url") : null,
                row.getString("receiving_account"),row.getInt("tuition_amount"),row.getInt("discount_amount"),
                row.getString("coupon_code"),row.getBoolean("expired")),
                code, studentId).stream().findFirst().orElseThrow(() ->
                        new org.springframework.web.server.ResponseStatusException(
                                org.springframework.http.HttpStatus.NOT_FOUND));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Checkout cancelCheckout(String studentId, long code) {
        students.findLockedById(studentId).orElseThrow();
        var current = checkout(studentId, code);
        if ("CANCELLED".equals(current.status())) return current;
        if ("COUNTER".equals(current.provider())) {
            throw new IllegalStateException("Liên hệ kế toán để hủy hóa đơn thu tại quầy.");
        }
        int changed = sql.update("""
                UPDATE don_thanh_toan SET status='CANCELLED'
                WHERE order_code=? AND student_id=? AND status='PENDING'
                """, code, studentId);
        if (changed != 1) throw new IllegalStateException("Đơn không còn chờ thanh toán. Hãy tải lại trạng thái.");
        return checkout(studentId, code);
    }

    public java.util.List<java.util.Map<String, Object>> studentOrders(String studentId, int page) {
        return sql.queryForList("""
                SELECT o.order_code AS orderCode, co.name AS courseName,
                       CASE WHEN o.status='ENROLLED' THEN c.class_code END AS classCode,
                       o.amount, o.status, o.created_at AS createdAt, o.invoice_id AS invoiceId
                FROM don_thanh_toan o JOIN lop_hoc c ON c.id=o.class_id
                JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc co ON co.id=m.course_id
                WHERE o.student_id=?
                ORDER BY o.created_at DESC, o.order_code DESC LIMIT 20 OFFSET ?
                """, studentId, (Math.max(1L, page) - 1) * 20);
    }

    public java.util.Map<String,Object> tuitionSummary(String student) {
        return sql.queryForMap("""
                SELECT (SELECT COALESCE(SUM(total_paid),0) FROM hoa_don WHERE student_id=?) AS paid,
                       (SELECT COALESCE(SUM(COALESCE(h.total_due-h.total_paid,o.amount)),0)
                        FROM don_thanh_toan o LEFT JOIN hoa_don h ON h.id=o.invoice_id
                        WHERE o.student_id=? AND o.status='PENDING'
                          AND (h.id IS NULL OR h.status<>'PAID')) AS pending,
                       (SELECT COUNT(DISTINCT m.course_id) FROM don_thanh_toan o
                        JOIN lop_hoc c ON c.id=o.class_id JOIN hoc_phan m ON m.id=c.module_id
                        WHERE o.student_id=? AND o.status IN ('ENROLLED','PAID_PENDING_ASSIGNMENT')) AS courses
                """,student,student,student);
    }

    public OrderPage browseOrders(String studentId, int page, String term, String status,
            java.time.LocalDate from, java.time.LocalDate to, String sort) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
        }
        StringBuilder scope = new StringBuilder("""
                FROM don_thanh_toan o JOIN lop_hoc c ON c.id=o.class_id
                JOIN hoc_phan m ON m.id=c.module_id JOIN khoa_hoc co ON co.id=m.course_id
                LEFT JOIN hoa_don h ON h.id=o.invoice_id
                WHERE o.student_id=?
                """);
        var args = new java.util.ArrayList<Object>();
        args.add(studentId);
        if (!term.isBlank()) {
            scope.append("""
                    AND LOCATE(CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci,
                        CONVERT(CONCAT_WS(' ',co.name,co.id,c.class_code,o.order_code,
                          IF(h.invoice_number IS NULL,NULL,CONCAT('HD',h.invoice_number))) USING utf8mb4)
                        COLLATE utf8mb4_0900_ai_ci) > 0
                    """);
            args.add(term.strip());
        }
        if ("PAID".equals(status)) {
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
                SELECT o.order_code AS orderCode, co.id AS courseId, co.name AS courseName, co.description AS courseDescription,
                       CASE WHEN o.status='ENROLLED' THEN c.class_code END AS classCode,
                       CASE WHEN o.status='ENROLLED' THEN c.id END AS classId,
                       o.amount, o.status, o.created_at AS createdAt, o.invoice_id AS invoiceId,
                       IF(h.invoice_number IS NULL,NULL,CONCAT('HD',h.invoice_number)) AS invoiceCode
                """ + scope + " ORDER BY " + orderBy + " LIMIT 20 OFFSET ?", args.toArray());
        return new OrderPage(items, total, currentPage);
    }

    public record OrderPage(java.util.List<java.util.Map<String, Object>> items, long total, int page) {}

    public java.util.List<String> registeredCourseIds(String studentId) {
        return sql.queryForList("""
                SELECT m.course_id FROM dang_ky_hoc_phan e
                JOIN lop_hoc c ON c.id=e.class_id JOIN hoc_phan m ON m.id=c.module_id
                WHERE e.student_id=?
                UNION
                SELECT m.course_id FROM don_thanh_toan o
                JOIN lop_hoc c ON c.id=o.class_id JOIN hoc_phan m ON m.id=c.module_id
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
                       o.amount AS expectedAmount, r.reason, r.resolution, r.resolved_by AS resolvedBy, r.resolution_note AS resolutionNote, r.resolved_at AS resolvedAt,
                       r.target_class_id AS targetClassId, r.resolved_invoice_id AS resolvedInvoiceId,
                       o.student_id AS studentId,
                       c.class_code AS classCode, r.received_at AS receivedAt, o.status AS orderStatus,
                       (o.link_id=CONCAT('sepay-demo-',o.order_code) OR
                        o.link_id=CONCAT('demo-',o.order_code)) AS demo
                FROM bien_nhan_thanh_toan r JOIN don_thanh_toan o ON o.order_code = r.order_code
                JOIN lop_hoc c ON c.id = o.class_id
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

        Classroom classroom = classes.findLockedById(order.classId()).orElseThrow();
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
        String invoiceId = createRegistration(order.studentId(), order.classId(), order.pricing(),"PAID_PENDING_ASSIGNMENT");
        saveShift(invoiceId,sql.queryForObject("SELECT preferred_shift FROM don_thanh_toan WHERE order_code=?",String.class,code));
        coupons.consume(order.pricing(),order.studentId(),code,invoiceId);
        sql.update("""
                INSERT INTO giao_dich (id, invoice_id, amount, paid_at, method, reference_code, status)
                VALUES (?, ?, ?, CURRENT_TIMESTAMP, 'BANK_TRANSFER', ?, 'SUCCESS')
                """, UUID.randomUUID().toString(), invoiceId, amount, reference);
        sql.update("UPDATE don_thanh_toan SET status='PAID_PENDING_ASSIGNMENT', invoice_id=? WHERE order_code=?", invoiceId, code);
        notifications.notifyStudent(order.studentId(),
                "Đã thanh toán đủ. Đào tạo sẽ chọn lớp cho đăng ký.");
    }

    private String reviewReason(Order order, Student student, Classroom classroom, long amount) {
        if ("CANCELLED".equals(order.status())) return "Đã nhận tiền cho đơn bị hủy. Cần hoàn toàn bộ khoản đã nhận.";
        if (!"PENDING".equals(order.status())) return "Đơn đã được xử lý hoặc đang chờ đối soát.";
        if (order.expired()) return "Tiền đến sau khi mã thanh toán hết hạn. Cần đối soát và hoàn tiền.";
        if (amount != order.amount()) return "Số tiền nhận được khác học phí.";
        try {
            verifyRegistration(student, classroom);
            coupons.validateSaved(order.studentId(),courseId(classroom),order.pricing());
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
                JOIN lop_hoc original ON original.id = o.class_id
                JOIN hoc_phan original_module ON original_module.id=original.module_id
                JOIN hoc_phan target_module ON target_module.course_id=original_module.course_id
                JOIN lop_hoc c ON c.module_id=target_module.id
                WHERE r.reference = ? AND r.reason IS NOT NULL AND r.resolution IS NULL
                  AND o.status='REVIEW'
                  AND c.status = 'OPEN' AND c.id <> original.id
                HAVING remainingSeats > 0 ORDER BY c.class_code
                """, reference);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void resolveReview(String reference, String employeeId, String action, String targetId, String note) {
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
                    && (!"TRANSFER".equals(action) || java.util.Objects.equals(targetId, receipt.get("target_class_id")))) return;
            throw new IllegalStateException("Giao dịch đã được xử lý.");
        }
        String studentId = (String) order.get("student_id");
        String invoiceId = null;
        if ("TRANSFER".equals(action)) {
            if (!"REVIEW".equals(order.get("status")) || order.get("invoice_id") != null) {
                throw new IllegalStateException("Đơn đã có kết quả xử lý, hãy đối soát hoàn tiền.");
            }
            Classroom target = classes.findLockedById(targetId).orElseThrow(() ->
                    new IllegalArgumentException("Không tìm thấy lớp nhận."));
            Classroom original = classes.findById((String) order.get("class_id")).orElseThrow();
            if (target.getId().equals(original.getId()) || !courseId(target).equals(courseId(original))) {
                throw new IllegalStateException("Chọn lớp khác thuộc cùng khóa học.");
            }
            BigDecimal received = new BigDecimal(receipt.get("amount").toString());
            var pricing=pricing(order);
            if (received.compareTo(BigDecimal.valueOf(pricing.due()))!=0) {
                throw new IllegalStateException("Khoản đã nhận phải bằng học phí sau giảm giá của đơn.");
            }
            verifyRegistration(student, target);
            if (!"OPEN".equals(target.getStatus())) throw new IllegalStateException("Lớp nhận đã đóng.");
            coupons.validateSaved(studentId,courseId(target),pricing);
            invoiceId = createRegistration(studentId, targetId, pricing,"PAID_PENDING_ASSIGNMENT");
            saveShift(invoiceId, (String) order.get("preferred_shift"));
            coupons.consume(pricing,studentId,code,invoiceId);
            sql.update("""
                    INSERT INTO giao_dich(id, invoice_id, collected_by, amount, paid_at, method, reference_code, status)
                    VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, 'BANK_TRANSFER', ?, 'SUCCESS')
                    """, UUID.randomUUID().toString(), invoiceId, employeeId, received, reference);
            sql.update("""
                    UPDATE don_thanh_toan SET status='PAID_PENDING_ASSIGNMENT',invoice_id=?,class_id=? WHERE order_code=?
                    """, invoiceId,targetId,code);
            notifications.notifyStudent(studentId, "Kế toán đã xác nhận khoản thu. Đăng ký đang chờ Đào tạo xếp lớp.");
        } else if ("REFUND_DEMO".equals(action)) {
            if (!java.util.Set.of("demo-" + code,"sepay-demo-" + code).contains(order.get("link_id"))) {
                throw new IllegalStateException("Chỉ ghi nhận hoàn tiền demo cho giao dịch demo.");
            }
            String shiftId=shifts.openShiftId(employeeId);
            sql.update("UPDATE bien_nhan_thanh_toan SET refund_shift_id=? WHERE reference=?",shiftId,reference);
            sql.update("UPDATE don_thanh_toan SET status = 'REFUNDED' WHERE order_code = ? AND status = 'REVIEW'", code);
            notifications.notifyStudent(studentId, "Đã ghi nhận hoàn tiền demo cho đơn " + code + ".");
        } else if ("REFUND_CONFIRMED".equals(action)) {
            if (sepay.isDemo() || java.util.Objects.equals(order.get("link_id"), "sepay-demo-" + code)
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
    public record Checkout(long orderCode, int amount, String status, String checkoutUrl, String invoiceId, String provider, String paymentCode, String qrUrl, String receivingAccount, int tuitionAmount, int discountAmount, String couponCode, boolean expired) {}
    private record Order(String studentId, String classId, int amount, String linkId, String status, CouponService.Pricing pricing, boolean expired) {}

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Checkout confirmFree(String studentId,long code) {
        Student student=students.findLockedById(studentId).orElseThrow();
        Order order=lockOrder(code);
        if (!studentId.equals(order.studentId())) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
        if (order.amount()!=0) throw new IllegalStateException("Đơn cần thanh toán qua SePay.");
        if ("ENROLLED".equals(order.status()) || "PAID_PENDING_ASSIGNMENT".equals(order.status())) return checkout(studentId,code);
        if (!"PENDING".equals(order.status())) throw new IllegalStateException("Đơn đang chờ đối soát.");
        Classroom classroom=classes.findLockedById(order.classId()).orElseThrow();
        verifyRegistration(student,classroom);
        coupons.validateSaved(studentId,courseId(classroom),order.pricing());
        String invoice=createRegistration(studentId,order.classId(),order.pricing(),"PAID_PENDING_ASSIGNMENT");
        saveShift(invoice,sql.queryForObject("SELECT preferred_shift FROM don_thanh_toan WHERE order_code=?",String.class,code));
        coupons.consume(order.pricing(),studentId,code,invoice);
        sql.update("UPDATE don_thanh_toan SET status='PAID_PENDING_ASSIGNMENT',invoice_id=? WHERE order_code=?",invoice,code);
        notifications.notifyStudent(studentId,"Đã xác nhận học phí 0 ₫. Đăng ký đang chờ xếp lớp.");
        return checkout(studentId,code);
    }

    private Order lockOrder(long code) {
        var row=sql.queryForList("""
                SELECT o.*, (o.amount>0 AND o.created_at <= CURRENT_TIMESTAMP - INTERVAL 15 MINUTE) AS expired
                FROM don_thanh_toan o WHERE order_code=? FOR UPDATE
                """,code).stream().findFirst()
                .orElseThrow(()->new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        return new Order((String)row.get("student_id"),(String)row.get("class_id"),((Number)row.get("amount")).intValue(),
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

    private int courseTuition(Classroom classroom) {
        BigDecimal tuition = courses.findById(courseId(classroom)).orElseThrow().getTuition();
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

    private void saveShift(String invoiceId,String shift) {
        sql.update("""
                UPDATE dang_ky_hoc_phan e JOIN chi_tiet_hoa_don d ON d.enrollment_id=e.id
                SET e.preferred_shift=? WHERE d.invoice_id=?
                """,shift,invoiceId);
    }

    private void verifyRegistration(Student student, Classroom preference) {
        if (!"ACTIVE".equals(student.getStatus())) throw new IllegalStateException("Học viên không hoạt động.");
        var module = modules.findById(preference.getModuleId()).orElseThrow();
        var course = courses.findById(module.getCourseId()).orElseThrow();
        if (!"ACTIVE".equals(module.getStatus()) || !"ACTIVE".equals(course.getStatus())) {
            throw new IllegalStateException("Khóa học hoặc học phần đã ngừng đăng ký.");
        }
        if (registeredCourseIds(student.getId()).contains(course.getId())) {
            throw new IllegalStateException("Học viên đã có đăng ký cho khóa này.");
        }
    }

    private String createRegistration(String studentId, String classId, CouponService.Pricing pricing, String enrollmentStatus) {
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
}
