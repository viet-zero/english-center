package vn.edu.center.controller;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.qrcode.QRCodeWriter;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.center.dto.EnrollmentRequest;
import vn.edu.center.service.CurrentUserService;
import vn.edu.center.service.EnrollmentService;
import vn.edu.center.service.SePayClient;
import vn.edu.center.service.SePayWebhookService;

@RestController
public class EnrollmentController {
    private final EnrollmentService enrollments;
    private final CurrentUserService currentUser;
    private final SePayClient sepay;
    private final SePayWebhookService webhooks;

    public EnrollmentController(EnrollmentService enrollments, CurrentUserService currentUser, SePayClient sepay,
            SePayWebhookService webhooks) {
        this.enrollments = enrollments;
        this.currentUser = currentUser;
        this.sepay = sepay;
        this.webhooks = webhooks;
    }

    @PostMapping("/api/enrollments/checkout")
    public EnrollmentService.Checkout checkout(Principal principal, @Valid @RequestBody EnrollmentRequest request) {
        String studentId = currentUser.studentId(principal);
        var order = enrollments.openCheckout(studentId, request.classId(),request.couponCode(),request.preferredShift());

        return enrollments.checkout(studentId, order.orderCode());
    }

    @PostMapping("/api/enrollments/course-checkout")
    public EnrollmentService.Checkout courseCheckout(Principal principal, @Valid @RequestBody CourseEnrollment request) {
        return enrollments.openCoursePayment(currentUser.studentId(principal), request.courseId(),
                request.couponCode(), request.preferredShift(), false);
    }

    @PostMapping("/api/enrollments/course-counter")
    public EnrollmentService.Checkout courseCounter(Principal principal, @Valid @RequestBody CourseEnrollment request) {
        return enrollments.openCoursePayment(currentUser.studentId(principal), request.courseId(),
                null, request.preferredShift(), true);
    }

    public record CourseEnrollment(
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 36) String courseId,
            @jakarta.validation.constraints.Size(max = 30)
            @jakarta.validation.constraints.Pattern(regexp = "^$|[A-Za-z0-9_-]{3,30}") String couponCode,
            @jakarta.validation.constraints.NotBlank
            @jakarta.validation.constraints.Pattern(regexp = "MORNING|AFTERNOON|EVENING") String preferredShift) {}

    @GetMapping("/api/enrollments/checkout/{code}")
    public EnrollmentService.Checkout checkout(Principal principal, @PathVariable long code) {
        return enrollments.checkout(currentUser.studentId(principal), code);
    }

    @GetMapping("/api/enrollments")
    public List<Map<String, Object>> studentOrders(Principal principal,
            @RequestParam(defaultValue = "1") int page) {
        return enrollments.studentOrders(currentUser.studentId(principal), page);
    }

    @PostMapping("/api/enrollments/checkout/{code}/cancel")
    public EnrollmentService.Checkout cancel(Principal principal, @PathVariable long code) {
        return enrollments.cancelCheckout(currentUser.studentId(principal), code);
    }

    @PostMapping("/api/enrollments/checkout/{code}/report-transfer")
    public EnrollmentService.Checkout reportTransfer(Principal principal, @PathVariable long code) {
        return enrollments.reportTransfer(currentUser.studentId(principal), code);
    }

    @GetMapping("/api/enrollments/orders")
    public EnrollmentService.OrderPage browseOrders(Principal principal,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String status, @RequestParam(required = false) java.time.LocalDate from,
            @RequestParam(required = false) java.time.LocalDate to, @RequestParam(defaultValue = "newest") String sort) {
        if (q.length() > 100) throw new IllegalArgumentException("Từ khóa không được quá 100 ký tự.");
        return enrollments.browseOrders(currentUser.studentId(principal), page, q, status, from, to, sort);
    }

    @GetMapping("/api/enrollments/tuition-summary")
    public Map<String,Object> tuitionSummary(Principal principal) {
        return enrollments.tuitionSummary(currentUser.studentId(principal));
    }

    @GetMapping("/api/enrollments/registered-courses")
    public List<String> registeredCourses(Principal principal) {
        return enrollments.registeredCourseIds(currentUser.studentId(principal));
    }

    @PostMapping("/api/enrollments/checkout/{code}/confirm-free")
    public EnrollmentService.Checkout confirmFree(Principal principal,@PathVariable long code) {
        return enrollments.confirmFree(currentUser.studentId(principal),code);
    }

    @GetMapping("/api/enrollments/payment-mode")
    public Map<String, Boolean> paymentMode() {
        return Map.of("demo", sepay.isDemo(), "selfConfirm", enrollments.allowsSelfConfirmation());
    }

    @PostMapping("/api/enrollments/counter")
    public EnrollmentService.Checkout counter(Principal principal,@Valid @RequestBody EnrollmentRequest request) {
        return enrollments.openCounter(currentUser.studentId(principal),request.classId(),request.preferredShift());
    }

    @GetMapping(value = "/api/enrollments/checkout/{code}/demo-qr", produces = MediaType.IMAGE_PNG_VALUE)
    public byte[] demoQr(Principal principal, @PathVariable long code) throws IOException, WriterException {
        if (!sepay.isDemo()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var order = enrollments.checkout(currentUser.studentId(principal), code);
        if (!"SEPAY".equals(order.provider()) || order.qrUrl() != null || order.amount() <= 0
                || !"PENDING".equals(order.status()) || order.expired()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        String message = "English Center\nTHANH TOAN THU - KHONG CHUYEN TIEN\nDon "
                + order.orderCode() + "\nSo tien: " + order.amount() + " VND";
        var matrix = new QRCodeWriter().encode(message, BarcodeFormat.QR_CODE, 240, 240);
        var image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_BYTE_BINARY);
        for (int y = 0; y < matrix.getHeight(); y++) {
            for (int x = 0; x < matrix.getWidth(); x++) image.setRGB(x, y, matrix.get(x, y) ? 0 : 0xffffff);
        }
        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "PNG", output);
        return output.toByteArray();
    }

    @PostMapping("/api/enrollments/checkout/{code}/demo-payment")
    public EnrollmentService.Checkout demoPayment(Principal principal, @PathVariable long code) {
        if (!sepay.isDemo()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        String studentId = currentUser.studentId(principal);
        var order = enrollments.checkout(studentId, code);
        // The stable reference makes retries idempotent.
        if (!"SEPAY".equals(order.provider())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Hãy tạo đơn SePay mới.");
        if (order.qrUrl()!=null) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Đơn chuyển khoản qua ngân hàng không thể thanh toán giả lập.");
        if (!"PENDING".equals(order.status())) return order;
        if (order.expired()) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Mã thanh toán đã hết hạn. Hãy tạo mã mới.");
        if (order.amount()==0) return enrollments.confirmFree(studentId,code);
        webhooks.accept(new SePayWebhookService.Event(code,order.receivingAccount(),
                "in",java.math.BigDecimal.valueOf(order.amount()),order.paymentCode(),order.paymentCode(),"DEMO-"+code));
        return enrollments.checkout(studentId, code);
    }

    @GetMapping({"/api/payments/reviews","/api/payments/payos/reviews"})
    public List<Map<String, Object>> reviews() {
        return enrollments.paymentReviews();
    }

    @GetMapping({"/api/payments/reviews/{reference}/classes","/api/payments/payos/reviews/{reference}/classes"})
    public List<Map<String, Object>> reviewClasses(@PathVariable String reference) {
        return enrollments.reviewClasses(reference);
    }

    @PostMapping({"/api/payments/reviews/{reference}/resolve","/api/payments/payos/reviews/{reference}/resolve"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resolve(Principal principal, @PathVariable String reference, @Valid @RequestBody Resolution request) {
        if ("REFUND_DEMO".equals(request.action()) && !sepay.isDemo()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        enrollments.resolveReview(reference, currentUser.employeeId(principal),
                request.action(), request.targetClassId(), request.note(), request.confirmedReceived(), request.refundReference());
    }

    public record Resolution(
            @jakarta.validation.constraints.NotBlank String action,
            String targetClassId,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 255) String note,
            @jakarta.validation.constraints.Positive java.math.BigDecimal confirmedReceived,
            @jakarta.validation.constraints.Size(max = 100) String refundReference) {}

    @GetMapping("/api/payments/sepay/unmatched")
    public List<Map<String,Object>> unmatched() { return webhooks.unmatched(); }

    @PostMapping("/api/payments/sepay/webhook")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Boolean> webhook(@RequestHeader(value="Authorization",required=false) String authorization,
            @Valid @RequestBody SePayWebhookService.Event event) {
        if (!sepay.authorize(authorization)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        // SePay uses id 0 for an authenticated dashboard test, not a bank transaction.
        if (event.id() != 0) webhooks.accept(event);
        return Map.of("success",true);
    }
}
