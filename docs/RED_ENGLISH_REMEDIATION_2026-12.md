# Báo cáo rà soát và sửa lỗi Red English

Ngày cập nhật: 09/12/2026  
Branch: `feature/registration-room-accounting`  
Phạm vi: mã nguồn local và kiểm thử cô lập. Không push, deploy, migration production hoặc tạo giao dịch thật.

## 1. Nguyên nhân lỗi đăng ký trong ảnh

Màn hình khóa học gọi luồng đăng ký cấp khóa học. Backend cũ chỉ tìm một lớp học đã được Đào tạo tạo sẵn làm lớp “neo”; nếu khóa chưa có lớp thỏa điều kiện thì trả thông báo “Khóa học chưa được Đào tạo chuẩn bị để nhận đăng ký.” Vì thế khóa còn nhận đăng ký ở catalog nhưng học viên vẫn không thể gửi yêu cầu.

Luồng mới tạo đơn thanh toán cấp khóa học, chưa gắn lớp (`class_id = NULL`, có `course_id`). Ca và một trong ba nhóm ngày được lưu ở đơn; sau khi thanh toán, đăng ký chờ Đào tạo phân vào lớp. Migration 39 nới CHECK đúng trường hợp này. Các nhánh xác nhận miễn phí, tra cứu đối soát, chuyển lớp và biên lai cũng đã được cập nhật cho đăng ký chưa có lớp.

## 2. Thay đổi nghiệp vụ

- Học viên và Đào tạo phải chọn ca và một nhóm lịch cố định: T2–4–6, T3–5–7 hoặc cả tuần. Không có lựa chọn mặc định. Backend kiểm tra lại nhóm ngày; controller không còn gọi overload tự điền T2–4–6.
- Tạo lớp kiểm tra nhóm ngày, ca, thời gian trong ca, ngày bắt đầu/kết thúc, phòng trống và sức chứa lấy từ phòng đang hoạt động.
- Mã lớp mới có dạng `<mã khóa>-<S|C|T>-<246|357|ALL>-<số thứ tự>`. Sequence bắt đầu từ số lớn nhất của mã cũ cùng tiền tố; ID nội bộ và mã lịch sử không bị đổi.
- Tiền mặt chỉ được ghi nhận bởi tài khoản có role kế toán, với số tiền còn thiếu chính xác và mã tham chiếu idempotent. Chọn tiền mặt ở bước lập đơn không tự đặt hóa đơn sang PAID. Đơn QR đang còn hiệu lực chặn lập đơn thu tiền mặt; kiểm tra QR chạy sau khi khóa hồ sơ học viên để tránh hai yêu cầu đồng thời cùng vượt qua. API đào tạo cũng bắt buộc gửi phương thức thanh toán.
- Học viên thấy trạng thái thanh toán “Đã thanh toán”; trạng thái `PAID_PENDING_ASSIGNMENT` vẫn được giữ cho Đào tạo.
- Mã hóa đơn hiển thị `HD01`…`HD99`, rồi `HD100`; khóa chính, số AUTO_INCREMENT và mã cũ không bị đánh lại.
- Biên lai có logo, mã học viên/tên/liên hệ/mã đăng ký/khóa/lịch/ca/phương thức/mã giao dịch, coupon, học phí gốc, giảm giá, tổng phải thu, thực thu, dư nợ và người nộp/thu. Preview dùng chính PDF được tải; giao dịch online không gán tên nhân viên giả.
- Header nhóm avatar/tên/vai trò thành menu tài khoản; menu có hồ sơ/đổi mật khẩu, theme và đăng xuất. Tìm kiếm đặt giữa header ở tablet/desktop.
- Học viên có trang lịch sử lớp riêng, lọc theo tìm kiếm/trạng thái/khóa/ngày và xem lớp, khóa/học phần, giảng viên, phòng, ca/lịch, thời gian, kết quả, chứng chỉ và chuyển lớp. Đào tạo lọc lịch sử xếp/chuyển lớp theo học viên, thao tác/trạng thái và ngày; giảng viên lọc timeline buổi học, kỳ thi và chuyển lớp.
- Giảng viên có route chi tiết lớp riêng với tổng quan, học viên, hoạt động, điểm danh, lịch thi tạo/sửa, điểm, kết quả và lịch sử. Trang lịch sử gộp buổi học, kỳ thi và thao tác xếp/chuyển lớp; hỗ trợ tìm kiếm, lọc loại/trạng thái/khoảng ngày, sắp xếp và phân trang. Sửa lịch thi bị chặn khi kỳ thi đã qua, lớp bị chốt/hủy hoặc trùng lịch.
- Chốt kết quả dùng ngưỡng `completion_pass_score` của lớp (mặc định schema 5.00), thay vì luôn so sánh hằng số 5.00. Công thức hiện có vẫn là trung bình điểm thi thử và thi cuối khóa. Không thêm điều kiện chuyên cần; dữ liệu điểm danh chỉ được hiển thị.
- Chi tiết kết quả phân biệt thiếu điểm, không đạt, thiếu học phí, lớp chưa chốt, học phần khác chưa hoàn tất, chứng chỉ đã cấp, và học viên đã hủy/bảo lưu. Chứng chỉ có logo, mã học viên, mã duy nhất, khóa học, ngày hoàn thành/ngày cấp và QR xác thực.

## 3. File thay đổi

### Thêm mới

- `src/main/java/vn/edu/center/service/StudySchedule.java`, `InvoiceCode.java`
- `database/migrations/39-course-level-enrollment-schedule.sql`, `40-class-code-sequence.sql`
- `frontend/src/services/studySchedule.js`, `invoiceCode.js`
- `frontend/src/pages/TeacherClassPage.jsx`, `frontend/src/services/teacherClassRoutes.js`
- `frontend/src/services/teacherClassHistory.js`, `studentClassHistory.js`, `placementHistory.js`
- `src/main/resources/brand/red-english-logo.png` (bản thu nhỏ của logo đã có trong frontend)
- `frontend/test/teacherClassRoutes.test.js`
- `frontend/test/teacherClassHistory.test.js`, `studentClassHistory.test.js`, `placementHistory.test.js`
- `src/test/java/vn/edu/center/service/StudyScheduleTests.java`, `ReceiptPdfTest.java`, `EnrollmentServiceTest.java`

### Chỉnh sửa chính

- Đăng ký/thanh toán/xếp lớp: `EnrollmentController`, `StaffEnrollmentController`, `EnrollmentRequest`, `EnrollmentService`, `StaffEnrollmentService`, `StudentRequestService`, `CoursesPage.jsx`, `TrainingRegistrationsPage.jsx`, `ClassPlacementPage.jsx`, `api.js`.
- Tạo lớp/mã lớp/phòng: `CourseService`, `AddClassModal.jsx`.
- Giảng viên/hoàn thành/chứng chỉ: `AcademicController`, `AcademicService`, `CompletionService`, `CompletionPage.jsx`, `AcademicsPage.jsx`, `App.jsx`, `TeacherClassPage.jsx`, `StatusBadge.jsx`. Trang lớp có URL riêng theo phân hệ, cảnh báo thay đổi điểm danh/điểm chưa lưu, và trang lịch sử có tìm kiếm, lọc, sắp xếp, phân trang cho buổi học, kỳ thi, sự kiện xếp/chuyển lớp.
- Lịch sử học viên: thêm `GET /api/academics/student/class-history`, chỉ trả các đăng ký của học viên đăng nhập cùng lớp, kết quả, chứng chỉ và lịch sử chuyển lớp; trang có bộ lọc trạng thái/khóa/ngày và phân trang.
- Hóa đơn/biên lai: `AccountingService`, `InvoiceService`, `PaymentService`, `ReceiptPdf`, `ReceiptDialog.jsx`, `AccountingInvoicesPage.jsx`, `CollectionsPage.jsx`.
- Header và responsive: `App.jsx`, `styles/index.css`.

### API/DTO và dữ liệu

- Checkout/đăng ký nhận `preferredShift` và `preferredDays`; nhóm ngày được validate ở backend.
- Thêm `PUT /api/academics/teacher/classes/{classId}/exams/{examId}` để giảng viên sửa lịch của lớp mình; response chi tiết lớp có thêm lịch sử xếp/chuyển lớp theo class ID.
- Thêm `GET /api/academics/student/class-history` theo phạm vi học viên hiện tại.
- Đơn `don_thanh_toan` có `preferred_days`; CHECK cho phép đơn SEPAY course-level chưa gắn lớp.
- Thêm bảng `lop_hoc_code_sequence` để sinh mã lớp tuần tự an toàn.
- Không migration, thay dữ liệu, hoặc chỉnh schema trên production.

## 4. Kết quả kiểm thử hiện có

| Kiểm tra | Kết quả | Bằng chứng |
|---|---|---|
| Frontend unit tests | PASS, 17/17 | `npm test`; có kiểm tra lọc lịch sử lớp học viên/đào tạo/giảng viên, nhóm lịch và parser route |
| Frontend production build | PASS | `npm run build`; có cảnh báo chunk JS lớn hơn 500 kB và cảnh báo `use client` từ React Router |
| Backend compile | PASS | `./mvnw.cmd -q -DskipTests compile`, Java 25 local |
| Backend unit tests without DB | PASS, 29/29 | `SecurityConfigTest`, `SePayWebhookControllerTest`, `CertificatePdfTest`, `CouponServiceTest`, `CreateUserServiceTest`, `PaymentServiceTest`, `ReceiptPdfTest`, `SePayClientTest`, `StudyScheduleTests`, `EnrollmentServiceTest` |
| Room scheduling MySQL integration | BLOCKED | MySQL cổng local có phản hồi nhưng tài khoản mặc định `root` không có quyền đăng nhập; `DB_USER`/`DB_PASSWORD` không được cấu hình. Test tự tạo schema UUID và xóa trong `finally`, nhưng không thể khởi tạo kết nối. |
| Full Spring Boot integration suite | BLOCKED | MySQL local đang chạy nhưng mật khẩu chưa được cấu hình vào tiến trình; người dùng cung cấp host/user/schema riêng và đang thiết lập credential cục bộ mã hóa. Không kết nối `english_center_demo` hoặc Railway. |
| Build Spring Boot JAR | PASS | `./mvnw.cmd -q -Pproduction-web -DskipTests package`; JAR local có `web/index.html`, logo và font NotoSans. |
| Docker image build | NOT RUN | Docker CLI không có; đã rà soát tĩnh Dockerfile: base Java 21 khớp `pom.xml`, production profile được đóng gói; chưa xác minh image build. |
| Teacher route fallback smoke | PASS | GET cục bộ `/giang-vien/lop-hoc/class-123/hoat-dong` trả HTTP 200 và SPA index; chưa xác minh phiên đăng nhập/API lớp. |
| UI acceptance trên đủ 5 role, responsive và route tải lại | NOT RUN | Không có phiên đăng nhập test và chưa chạy browser UI. |
| Screenshot UI thực tế | NOT RUN | PNG biên lai/chứng chỉ bên dưới là ảnh render PDF từ test, không phải screenshot của website. |

Không đánh dấu PASS cho các kịch bản phụ thuộc DB hoặc cần đăng nhập thực tế. Danh sách test A01–F14 và trạng thái chi tiết nằm trong [hướng dẫn nghiệm thu thủ công](RED_ENGLISH_MANUAL_ACCEPTANCE_2026-12.md).

Ảnh render PDF đã kiểm tra bằng mắt (không phải screenshot giao diện website):

- [Biên lai PDF](acceptance-artifacts/receipt-pdf-render.png)
- [Chứng chỉ PDF](acceptance-artifacts/certificate-pdf-render.png)

## 5. Migration và triển khai

Hai file migration mới phải được xem xét và thử trên bản sao staging trước khi deploy code:

1. Sao lưu database theo quy trình của trung tâm và xác nhận có thể khôi phục.
2. Chạy `39-course-level-enrollment-schedule.sql` để thêm lịch vào đơn và cho phép đơn cấp khóa học chưa có lớp.
3. Chạy `40-class-code-sequence.sql` để tạo sequence mã lớp.
4. Xác nhận migration không sửa lại mã/ID hóa đơn hoặc lớp lịch sử.
5. Chỉ triển khai code sau khi đã áp dụng migration trên staging; kiểm tra log, enrollments, payments, placement và receipt.
6. Giữ nguyên backup; rollback ứng dụng trước. Chỉ rollback schema sau khi đã đối chiếu đơn mới phát sinh vì migration 39 phục vụ code mới.

Branch hiện tại giữ nguyên các commit đã có và các thay đổi chưa commit trước đó. Không tạo commit mới, không push, không deploy và không chạy migration.
