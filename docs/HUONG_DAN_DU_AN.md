# Hướng dẫn dự án English Center

Tài liệu này giúp bạn chạy bản demo, đăng nhập bằng tài khoản thử, lần theo luồng React → Spring Boot → MySQL và sửa đúng nơi trong mã nguồn. Ứng dụng tách giao diện, API/nghiệp vụ và database thành ba phần; một thao tác trên giao diện thường gọi API rồi API mới kiểm tra quyền, xử lý nghiệp vụ và lưu dữ liệu.

## 1. Sơ đồ tổng quát

**Quy chế áp dụng theo lớp.** Kể từ migration 42, khi mở lớp, Đào tạo lưu thang điểm, mục tiêu và ngưỡng đạt của lớp. GENERAL_10 tính 30% giữa khóa + 70% cuối khóa. TOEIC_LR dùng tổng Listening và Reading cuối khóa. IELTS dùng Overall cuối khóa. Thi thử theo khóa học là tự nguyện. Những lớp đã tồn tại trước migration giữ quy chế LEGACY và điểm đã chốt. Xem [quy trình, API và ERD](ASSESSMENT.md).

```text
Trình duyệt
  React 19 + Vite (frontend/src)
       │ gọi /api bằng fetch; gửi cookie session và CSRF khi ghi dữ liệu
       ▼
Spring Boot 3 (src/main/java)
  Controller → DTO/validation → Service/transaction → Repository/JdbcTemplate
       │ JPA và SQL
       ▼
MySQL (database/schema.sql + migration 06–20)
```

React hiển thị màn hình, lấy dữ liệu và gửi biểu mẫu. Controller nhận HTTP. Service giữ quy tắc nghiệp vụ, transaction và kiểm tra quyền theo người đang đăng nhập. Repository/entity hoặc `JdbcTemplate` đọc ghi MySQL. Database giữ dữ liệu lâu dài và các ràng buộc như duy nhất, khóa ngoại, giới hạn lượt.

## 2. Thư mục và file ở gốc dự án

| Đường dẫn | Chứa gì và dùng khi nào |
|---|---|
| `src/main/java/vn/edu/center` | Mã backend Java: cấu hình, controller, service, entity, repository, DTO và xử lý lỗi. |
| `src/main/resources` | Cấu hình Spring, trang HTML tĩnh và font Noto Sans dùng khi xuất PDF chứng chỉ. |
| `src/test/java` | Unit test và test khởi động Spring. Một số test cần database; xem phần kiểm thử. |
| `frontend/src` | Mã React, màn hình, gọi API và CSS. |
| `frontend/test` | Test JavaScript cho lớp gọi API và quy tắc mật khẩu. |
| `frontend/package.json`, `package-lock.json` | Thư viện frontend và lệnh `npm`. Dùng `npm ci` để cài đúng phiên bản đã khóa. |
| `frontend/vite.config.js` | Dev server Vite và proxy `/api` sang backend, mặc định cổng 8085. |
| `database` | Schema, migration theo phiên bản, dữ liệu demo, hướng dẫn và test tích hợp Node. |
| `docs` | Tài liệu phát triển. `SPRING_BOOT_GUIDE.md` là hướng dẫn controller cũ; phần nói Security chưa triển khai đã lỗi thời. Dùng tài liệu hiện tại này. |
| `config` | File mẫu cấu hình SePay/email demo. Không đưa khóa thật vào Git. |
| `scripts/start-demo.ps1`, `start-demo.cmd` | Khởi động demo Windows, hỏi mật khẩu MySQL, bật backend/frontend và mở trình duyệt. |
| `.mvn/wrapper`, `mvnw`, `mvnw.cmd` | Maven Wrapper, chạy Maven bằng cấu hình của dự án mà không cần cài Maven toàn máy. |
| `pom.xml` | Cấu hình backend Maven, Java, Spring Boot và dependencies. |
| `.gitignore` | Bỏ qua output build, `node_modules` và file cấu hình có bí mật. |
| `.github`, `.vscode` | Cấu hình GitHub và VS Code, không phải nghiệp vụ ứng dụng. |
| `.git` | Metadata Git; không sửa thủ công. |
| `target` | File Java biên dịch và báo cáo test do Maven tạo; không sửa source tại đây. |
| `frontend/node_modules`, `frontend/dist` | Thư viện cài đặt và bản build sinh tự động; không sửa trực tiếp. |

## 3. React hoạt động thế nào?

Ứng dụng không dùng thư viện router riêng. `frontend/src/main.jsx` tạo React root, nạp Roboto/CSS rồi gắn `<App />` vào `index.html`. `App.jsx` kiểm tra phiên đăng nhập bằng `/api/auth/me`, chọn menu theo role, giữ trang đang mở và hiển thị page component.

### File giao diện chính

| File | Vai trò |
|---|---|
| `frontend/src/main.jsx` | Điểm vào React; gọi `createRoot(...).render(<App />)`. |
| `frontend/src/App.jsx` | Điều phối session, role, menu, logout, lỗi chung và các trang. Sửa tại đây khi thêm mục điều hướng. |
| `frontend/src/services/api.js` | Tập trung lời gọi HTTP. `request()` gọi `/api`, giữ cookie, đổi HTTP lỗi thành `ApiError`; `post()` lấy CSRF; `json()` gửi JSON. Các hàm trong `api` nối đến endpoint backend. |
| `frontend/src/services/passwordRules.js` | `passwordError(next, confirm)` kiểm tra mật khẩu trước khi gửi; backend vẫn phải kiểm tra lại. |
| `frontend/src/components/Header.jsx`, `Sidebar.jsx` | Thành phần giao diện dùng chung. `App.jsx` hiện tự vẽ một phần khung chính; kiểm tra nơi dùng trước khi thay cấu trúc. |
| `frontend/src/components/NotificationBell.jsx` | Tải thông báo học viên và đánh dấu đã đọc. Hàm `markRead(id)` gửi yêu cầu cập nhật. |
| `frontend/src/components/StatusBadge.jsx` | Nhãn trạng thái; `examStatus(exam, now)` phân loại trạng thái kỳ thi. |
| `frontend/src/styles/index.css` | Style, bố cục, màu sáng/tối, bảng, nút và responsive. |

### Các trang trong `frontend/src/pages`

| File | Chức năng |
|---|---|
| `LoginPage.jsx`, `PasswordRecoveryPage.jsx`, `PasswordPage.jsx`, `DemoEmailPage.jsx` | Đăng nhập, quên/đặt lại mật khẩu, đổi mật khẩu, xem hộp thư demo. |
| `WeekPage.jsx` | Lịch tuần cho học viên, giảng viên hoặc đào tạo; có hàm tính ngày/tuần và màu sự kiện. |
| `CoursesPage.jsx` | Học viên duyệt khóa/học phần/lớp và tạo checkout; `payForClass()` bắt đầu thanh toán. |
| `TuitionPage.jsx` | Tra cứu hóa đơn; `PaymentForm` trong cùng file giúp kế toán ghi nhận khoản thu/đối soát. |
| `AcademicsPage.jsx`, `LearningContent.jsx`, `LessonAttendance.jsx` | Nội dung lớp, kỳ thi, điểm, bài tập, điểm danh theo buổi. |
| `ExamManagementPage.jsx` | Quản lý kỳ thi, hình thức thi và giám thị. |
| `CatalogAdmin.jsx`, `TrainingPage.jsx`, `AdminPage.jsx` | Quản lý khóa/học phần/lớp và tạo tài khoản; role quyết định quyền thao tác. |
| `RoomSchedulingPage.jsx` | Chọn lớp/ngày/ca/phòng; `connect()`, `changeSlot()` và `save()` lần lượt quản lý WebSocket, lựa chọn và lưu lịch. |
| `StudentRequestsPage.jsx` | Gửi, duyệt hoặc xử lý yêu cầu hủy/bảo lưu/hoàn theo role. |
| `CompletionPage.jsx` | Xem trước, chốt kết quả cuối khóa, xem/tải chứng chỉ. |
| `AccountsPage.jsx`, `CouponsPage.jsx` | Quản lý tài khoản và mã giảm giá. |
| `CashShiftPage.jsx`, `RevenuePage.jsx` | Mở/chốt ca thu tiền và xem doanh thu. |

### Cách lời gọi API chạy

Ví dụ thanh toán: `CoursesPage.jsx` gọi `api.openCheckout()` → `frontend/src/services/api.js` lấy CSRF rồi gửi `POST /api/enrollments/checkout` → Spring trả đơn/QR → React hiển thị trạng thái và gọi `api.checkoutStatus()` khi cần. Tiền chỉ được xác nhận khi backend nhận webhook hợp lệ; trình duyệt không tự xác nhận đã thu tiền.

Các request ghi dữ liệu cần cookie session và CSRF. Khi thêm hàm API, dùng `json()` hoặc `post()` thay vì `fetch()` riêng trong page để giữ cách gửi CSRF và xử lý lỗi thống nhất.

## 4. Backend Spring Boot

### Mỗi tầng làm gì?

| Thành phần | Trách nhiệm |
|---|---|
| `controller` | Định nghĩa URL/HTTP method, nhận DTO, lấy `Principal`, gọi service và trả response. Không nhồi nghiệp vụ dài vào đây. |
| `dto` | Kiểu request/response và validation như `@NotBlank`, `@Size`, `@Valid`. |
| `service` | Nghiệp vụ, transaction, khóa dữ liệu, chống trùng và kiểm tra quyền. Thường sửa ở đây khi quy định thay đổi. |
| `repository` | Interface Spring Data JPA để tìm/lưu entity, có thể chứa `@Query`. |
| `entity` | Ánh xạ Java ↔ bảng MySQL bằng JPA. Thêm cột thường cần migration SQL tương ứng. |
| `config` | Spring Security, session, WebSocket và cấu hình. |
| `exception` | `GlobalExceptionHandler` chuyển lỗi Java/nghiệp vụ thành HTTP response an toàn. |

Backend dùng cả JPA repositories và `JdbcTemplate`. JPA hợp với CRUD/entity; `JdbcTemplate` dùng cho một số luồng nhiều SQL, native query và khóa `FOR UPDATE`. Khi sửa query, kiểm tra đúng tên bảng/cột và để các thao tác cần nguyên tử nằm trong cùng transaction.

### Controller và endpoint

Các URL bắt đầu bằng `/api`. Ví dụ `@RequestMapping("/api/auth")` kết hợp `@GetMapping("/me")` tạo `GET /api/auth/me`.

| Controller | Nhóm chức năng |
|---|---|
| `AuthController` | `GET /api/auth/csrf`, `GET /api/auth/me`; login/logout được cấu hình trong Security. |
| `PasswordResetController` | Quên/đặt lại mật khẩu và hộp thư giả lập cho admin. |
| `AccountManagementController` | Admin xem/sửa tài khoản; người dùng đổi mật khẩu. |
| `UserController` | Đào tạo tạo tài khoản học viên qua `POST /api/users/students`. Quản trị viên tạo tài khoản nhân sự qua `POST /api/users/employees`. |
| `CourseController`, `ClassController` | Danh mục cho học viên và CRUD khóa/học phần/lớp cho đào tạo/admin. |
| `EnrollmentController` | Mở và đọc đơn, danh sách đơn của học viên, hủy đơn đang chờ, thanh toán 0 đồng/demo, webhook SePay và đối soát. |
| `InvoiceController` | Học viên xem hóa đơn của mình; kế toán ghi nhận khoản thu. |
| `CouponController` | Admin xem/tạo/sửa mã giảm giá. |
| `CashShiftController` | Kế toán mở/chốt ca và truy vấn doanh thu. |
| `StudentRequestController` | Học viên gửi yêu cầu, đào tạo duyệt, kế toán xử lý hoàn. |
| `CompletionController` | Cấu hình/chốt kết quả, xem điểm, cấp, tra cứu nội bộ và tải giấy chứng nhận. |
| `AcademicController` | Lớp theo role, kỳ thi, điểm danh, điểm, nội dung và bài tập. |
| `TimetableController` | Lịch tuần học viên/giảng viên/đào tạo. |
| `RoomSchedulingController` | Danh sách lớp/phòng và xếp phòng theo ngày/ca. |
| `ExamManagementController` | Lịch thi và phân công giám thị. |
| `NotificationController` | Hộp thông báo học viên và đánh dấu đã đọc. |

`SecurityConfig.java` quy định URL công khai và URL cần role `STUDENT`, `TEACHER`, `TRAINING_STAFF`, `ACCOUNTANT` hoặc `ADMIN`. `AccountSessionFilter.java` kiểm tra session còn hợp lệ sau khi tài khoản/role đổi. Không lấy role hoặc studentId từ trình duyệt làm căn cứ quyền; backend lấy người dùng từ `Principal`.

### Service và hàm nghiệp vụ chính

| Service | Các hàm đáng chú ý |
|---|---|
| `EnrollmentService` | `openCheckout()` mở đơn hoặc trả mã còn hạn cho cùng lớp và giá. `studentOrders()` đọc danh sách đơn theo trang. `cancelCheckout()` hủy đơn đang chờ. `settle()` xử lý tiền về, `confirmFree()` xác nhận đơn 0 đồng và `resolveReview()` xử lý đối soát. |
| `CouponService` | `price()` tính giá/kiểm tra mã; `validateSaved()` kiểm tra lại trước thu; `consume()` ghi lượt dùng khi thanh toán thành công. |
| `SePayWebhookService` | `accept()` xác thực, chống webhook gửi lặp và cập nhật đơn; `unmatched()` liệt kê giao dịch chưa ghép. |
| `SePayClient` | `create()` tạo QR/đơn thanh toán; `authorize()` kiểm tra webhook key; tạo mã đơn/tham chiếu. |
| `PaymentService` | `recordPayment()` khóa hóa đơn, kiểm tra kế toán/ca thu, chống thu trùng/vượt nợ và lưu khoản thu. |
| `InvoiceService` | `findForStudent()` chỉ cho chủ hóa đơn đọc; `resolveId()` tìm hóa đơn theo mã. |
| `CashShiftService` | `open()`, `requireOpen()`, `close()` quản lý ca; `revenue()` tính báo cáo doanh thu. |
| `StudentRequestService` | `submit()`, `review()`, `refund()` xử lý yêu cầu hủy/bảo lưu/hoàn. |
| `CourseService` | `listCourses()`, `listModules()`, `listOpenClasses()` đọc danh mục; `createCourse()`, `updateCourse()`, `createModule()`, `updateModule()`, `createClass()`, `updateClass()` quản lý. |
| `AcademicService` | `teacherClasses()`, `studentClasses()`, `createExam()`, `markAttendance()`, `grade()`, `publishContent()`, `submitAssignment()`, `saveAttendance()`. |
| `RoomSchedulingService` | `classes()`, `rooms()`, `schedule()`; kiểm tra xung đột phòng/lớp/giảng viên trong transaction rồi phát sự kiện. |
| `CompletionService` | `preview()`, `policy()`, `finalizeClass()`, `issue()`, `results()`, `certificates()`, `download()`, `verify()`. |
| `CertificatePdf` | `create()` dựng giấy chứng nhận PDF A4 ngang theo thang điểm lưu cho kết quả. |
| `AccountManagementService` | `list()`, `update()`, `changePassword()`, `encodeNewPassword()`. |
| `PasswordResetService` | `forgot()`, `reset()`, `outbox()` xử lý khôi phục mật khẩu và email demo. |
| `LoginAttemptService` | `failed()` đếm sai mật khẩu/khóa ở ngưỡng 5; `succeeded()` xác thực phiên và reset bộ đếm. |
| `CreateUserService` | `createStudent()` và `createEmployee()` tạo account/profile/role trong transaction. |
| `CurrentUserService` | `studentId()` và `employeeId()` lấy hồ sơ gắn với người đăng nhập. |
| `NotificationService` | `notifyStudent()`, `notifyClass()`, `inbox()`, `markRead()`. |

Entity/DTO còn nhiều getter, setter, constructor và record; đó là dữ liệu mang qua các tầng chứ không phải endpoint riêng.

## 5. Luồng React ↔ Spring ↔ database

### Đăng nhập và quyền

`LoginPage` → `api.login()` → Spring Security `/api/auth/login` → `AccountDetailsService.loadUserByUsername()` đọc tài khoản/role → `LoginAttemptService` cập nhật bộ đếm → session cookie. Request ghi dữ liệu lấy CSRF token trước. Controller dùng `Principal`; `CurrentUserService` đổi username thành ID hồ sơ.

### Đăng ký, giảm giá, thanh toán SePay

`CoursesPage` → `api.openCheckout()` → `EnrollmentController` → `EnrollmentService.openCheckout()` → `CouponService.price()` → `SePayClient.create()` tạo QR. Sau khi ngân hàng báo tiền, endpoint `/api/payments/sepay/webhook` gọi `SePayWebhookService.accept()` rồi `EnrollmentService.settle()`. Backend kiểm tra key, tài khoản nhận, mã giao dịch, số tiền, trạng thái đơn và sức chứa; ghi nhận đơn/biên nhận/đăng ký/hóa đơn trong transaction. Giao dịch không khớp vào danh sách kế toán xử lý.

- Trong **Đăng ký lớp → Đơn đăng ký của tôi**, học viên xem đơn của mình, 20 đơn mỗi trang. Chọn một đơn đang chờ rồi bấm **Hủy đơn chưa thanh toán** để hủy. API tương ứng là `GET /api/enrollments?page=1` và `POST /api/enrollments/checkout/{code}/cancel`.
- Mã thanh toán có hạn 15 phút. Khi hết hạn, học viên có thể chọn lại lớp để tạo mã mới. Nếu cùng lớp và giá vẫn có mã còn hạn, hệ thống trả lại mã đó. Khi mở đơn mới cho cùng khóa, hệ thống hủy các đơn cũ còn chờ.
- Khoản chuyển về sau khi đơn bị hủy hoặc mã hết hạn xuất hiện trong mục đối soát của kế toán. Với giao dịch thật, kế toán chuyển hoàn qua ngân hàng rồi chọn **Xác nhận đã hoàn qua ngân hàng** và nhập mã chứng từ, ghi chú. Giao dịch demo dùng thao tác hoàn tiền demo.

**Học phí trọn khóa.** Quản lý đặt giá tại khóa và tạo lớp trực tiếp từ khóa. Đơn mới chốt giá theo khóa, kể cả với khóa từng có nhiều học phần. Hồ sơ đã có ngăn tạo thêm đăng ký cho cùng học viên và khóa. Thu đủ qua SePay hoặc tại quầy chuyển đăng ký mới sang **Đã thanh toán – Chờ xếp lớp**. Khi Đào tạo xếp lớp xong, học viên mới thấy lớp trong lịch. Bảng học phần và các bản ghi lịch sử được giữ để tra cứu.

### Thu tiền tại quầy

`TuitionPage/PaymentForm` → `api.pay()` → `InvoiceController` → `PaymentService.recordPayment()` → repository/JdbcTemplate. Tiền mặt còn yêu cầu `CashShiftService.requireOpen()`. Backend khóa hóa đơn, kiểm tra role, số tiền và mã tham chiếu trước khi xác nhận.

### Xếp phòng trực tiếp

`RoomSchedulingPage` tải phòng qua REST, mở WebSocket `/api/training/room-updates`, rồi `RoomSchedulingService.schedule()` khóa lớp/giảng viên/phòng, kiểm tra trùng giờ và lưu lịch. `BookingSaved` báo cho trình duyệt tải lại lịch.

## 6. Entity, repository và thay đổi dữ liệu

Các entity chính: `User`, `Account`, `Role`, `Student`, `Employee`, `Course`, `Module`, `Classroom`, `Enrollment`, `Invoice`, `InvoiceItem`, `Payment`. Repository tương ứng tìm/lưu qua JPA; một số truy vấn nghiệp vụ dùng SQL trực tiếp.

Khi thêm trường dữ liệu: (1) tạo migration mới; (2) cập nhật entity; (3) cập nhật repository hoặc query `JdbcTemplate`; (4) cập nhật DTO/controller/service; (5) cập nhật giao diện nếu cần nhập/hiển thị; (6) chạy migration trên database demo và bật backend với `ddl-auto=validate` để bắt lỗi lệch schema.

Không dùng `spring.jpa.hibernate.ddl-auto=update` để quản lý database thật. `application.properties` mặc định là `validate`, nhưng `start-demo.ps1` đặt `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`. Ưu tiên migration rõ ràng.

## 7. SQL và database

`database/schema.sql` là schema nền. Đầu file tự ghi “draft/not executed”, trong khi `database/DEMO.md` hướng dẫn dùng nó cho schema demo trống. Chỉ thực hiện theo hướng dẫn trên database demo riêng `english_center_demo`, không chạy khởi tạo/seed trên dữ liệu thật.

Các file đánh số là migration tăng dần. Chạy đúng thứ tự, mỗi file một lần; không chạy lại migration đã áp dụng. Sao lưu database demo trước các migration đổi tên bảng hoặc thay khóa.

| File | Thay đổi chính |
|---|---|
| `schema.sql` | Các bảng nền: tài khoản/role, học viên/nhân viên, khóa/học phần/lớp, lịch, đăng ký, hóa đơn, phòng. |
| `06-academics.sql` | Số hóa đơn và lịch thi. |
| `07-learning.sql` | Nội dung lớp, tài liệu, bài tập, bài nộp. |
| `08-exam-management.sql` | Hình thức thi và giám thị. |
| `09-notifications.sql` | Thông báo và chỉ mục tra cứu. |
| `10-booking-staff-exam-invigilators.sql` | Người xếp lịch và nhiều giám thị cho kỳ thi. |
| `11-seat-holds-attendance-alerts.sql` | Giữ chỗ và dữ liệu phục vụ cảnh báo điểm danh. |
| `12-payos.sql` | Đơn thanh toán/biên nhận PayOS ban đầu. |
| `13-payment-review.sql` | Đối soát giao dịch, chuyển lớp/hoàn demo. |
| `14-account-management.sql` | Phiên bản tài khoản để vô hiệu hóa session cũ. |
| `15-student-requests.sql` | Yêu cầu hủy/bảo lưu và hoàn tiền. |
| `16-completion-certificates.sql` | Chính sách chốt kết quả và chứng chỉ. |
| `17-cash-shifts.sql` | Ca thu tiền mặt và báo cáo doanh thu. |
| `18-sepay.sql` | Đổi PayOS sang SePay và bảng sự kiện webhook; chạy sau 17. |
| `19-password-recovery.sql` | Đếm login sai, khóa tài khoản và token khôi phục. |
| `20-discount-codes.sql` | Mã giảm giá và lượt dùng. |
| `21-paid-pending-assignment.sql` | Trạng thái chờ thanh toán và chờ xếp lớp. |
| `22-staff-codes-and-schedule.sql` | Mã nhân viên tự tăng, lịch làm việc, ca học đăng ký và số điện thoại demo. |
| `23-course-tuition.sql` | Thêm học phí trọn khóa và lấy giá mặc định cho khóa cũ có đúng một học phần đang mở. |
| `24-course-registration-scope.sql` | Phân biệt đăng ký trọn khóa mới với hồ sơ lịch sử. |
| `51-completion-test-mode.sql` | Cài công tắc Test toàn hệ thống cho chốt lớp và cấp chứng chỉ kiểm thử. |

`demo-seed.sql` tạo tài khoản, role và dữ liệu lớp/phòng mẫu. `demo-catalog.sql` và `demo-learning.sql` thêm dữ liệu mẫu tùy chọn. `demo-*.mjs` là smoke/integration test, có thể ghi thêm đơn/biên nhận/đăng ký vào DB; chỉ chạy trên `english_center_demo` sau khi đọc mục tương ứng trong `database/DEMO.md`.

### Cài database demo mới

Để nạp bộ tình huống thu tại quầy vào database demo đã có các migration đến 20, xem mục **Bộ dữ liệu mẫu thu tại quầy** trong [DEMO.md](../database/DEMO.md). Bộ mẫu dùng phòng trực tiếp, tiền mặt và chuyển khoản do kế toán ghi nhận.

1. Bật MySQL, tạo database trống `english_center_demo` và chọn nó làm schema mặc định trong Workbench.
2. Chạy `database/schema.sql`.
3. Chạy migration `06` đến `24` đúng thứ tự, mỗi file một lần.
4. Chạy `database/demo-seed.sql` để nạp tài khoản test và lớp mẫu.
5. Nếu cần thêm dữ liệu, chạy `demo-catalog.sql`; bài học mẫu dùng `demo-learning.sql` sau khi lớp đã tồn tại.

Nếu DB đã đến migration nào, chỉ chạy migration chưa áp dụng. Xem `database/DEMO.md` trước từng smoke test để biết dữ liệu/biến môi trường mà bài đó cần.

## 8. Chạy chương trình trên Windows

### Dùng script demo

Yêu cầu: MySQL đang chạy, database đã tạo/migrate/seed, JDK 21 trở lên và Node.js. Từ `D:\my_code\english-center-1`, chạy:

```powershell
.\start-demo.cmd
```

Script hỏi mật khẩu MySQL nhưng không lưu; bật backend tại `http://127.0.0.1:8085`, frontend tại `http://127.0.0.1:5175`, bật SePay/email demo, đợi health check rồi mở trình duyệt. Log ở `%TEMP%\english-center-demo`. Script không tự tạo database hay chạy SQL.

### Chạy riêng

Backend, tại thư mục gốc dự án:

```powershell
$env:DB_PASSWORD = Read-Host -MaskInput 'Mật khẩu MySQL'
$env:SPRING_DATASOURCE_URL = 'jdbc:mysql://127.0.0.1:3306/english_center_demo?useSSL=false&allowPublicKeyRetrieval=true'
$env:SPRING_JPA_HIBERNATE_DDL_AUTO = 'validate'
$env:SERVER_ADDRESS = '127.0.0.1'
$env:SERVER_PORT = '8085'
$env:SEPAY_DEMO = 'true'
$env:AUTH_EMAIL_DEMO = 'true'
.\mvnw.cmd spring-boot:run
```

Frontend trong terminal khác:

```powershell
cd frontend
npm ci
npm run dev -- --host 127.0.0.1 --port 5175 --strictPort
```

Mở `http://127.0.0.1:5175`. Vite proxy `/api` và WebSocket về backend cổng 8085 trong `frontend/vite.config.js`.

### Tài khoản thử nghiệm

Đăng nhập bằng username; `000000000` là username số của tài khoản admin test.

| Username | Mật khẩu | Quyền |
|---|---|---|
| `000000000` | `123456` | ADMIN, admin kiểm thử nhanh |
| `demo.admin` | `123456` | ADMIN |
| `demo.training` | `123456` | TRAINING_STAFF |
| `demo.accountant` | `123456` | ACCOUNTANT |
| `demo.teacher` | `123456` | TEACHER |
| `demo.student` | `123456` | STUDENT |
| `demo.student2` | `123456` | STUDENT thứ hai, dùng thử tranh chỗ cuối |

Mật khẩu được lưu dạng BCrypt trong seed. Đây là mật khẩu yếu và chỉ dùng local/demo; không dùng ngoài máy thử nghiệm hoặc đưa lên Internet. `000000000` có hồ sơ nhân viên admin để gọi được API quản trị cần employee profile.

Tài khoản này được thêm khi chạy `demo-seed.sql` trên database demo mới. Nếu database hiện tại đã nạp seed trước đó, thay đổi file SQL không tự cập nhật dữ liệu; đăng nhập bằng `demo.admin` và tạo tài khoản `000000000` qua mục tạo tài khoản với role ADMIN, hoặc chuẩn bị database demo trống mới. Không chạy lại `demo-seed.sql` trên database đã có dữ liệu vì các mã demo đã tồn tại.

## 9. Chạy test

### Frontend

```powershell
cd frontend
npm test
npm run build
```

`npm test` chạy `frontend/test/api.test.js` và `passwordRules.test.js`; `npm run build` tạo `frontend/dist`.

### Backend unit test không cần database

Từ thư mục gốc, với JDK 21 trở lên:

```powershell
.\mvnw.cmd "-Dtest=SecurityConfigTest,CertificatePdfTest,CouponServiceTest,CreateUserServiceTest,PaymentServiceTest,SePayClientTest" test
```

Các test này kiểm tra Security/CSRF, PDF, coupon, tạo user, thanh toán và SePay client. `EnglishCenterApplicationTests` khởi động Spring với MySQL theo `application.properties`; chỉ chạy khi đã cấu hình DB demo đã migrate.

Các `database/demo-*.mjs` gọi server/DB và có thể tạo dữ liệu. Đọc đúng mục trong `database/DEMO.md` trước khi chạy.

## 10. Cách sửa chức năng

### Thêm trường trên giao diện

Tìm page trong `frontend/src/pages`, thêm state/input/hiển thị rồi gọi hàm ở `frontend/src/services/api.js`. Nếu server chưa trả dữ liệu đó, cập nhật DTO/response controller/service. Nếu cần lưu bền vững, thêm migration và entity/query.

### Thêm API

1. Tạo DTO có validation trong `src/main/java/vn/edu/center/dto`.
2. Thêm route trong controller đúng nhóm.
3. Viết nghiệp vụ và transaction ở service; lấy danh tính từ `Principal`/`CurrentUserService`.
4. Thêm repository/entity hoặc SQL; tạo migration mới nếu đổi database.
5. Thêm quyền trong `SecurityConfig`.
6. Thêm hàm trong `frontend/src/services/api.js`, rồi nối page/component.
7. Thêm unit test; integration test chỉ chạy trên DB demo.

### Nguyên tắc cần giữ

- Thanh toán, hoàn tiền, xếp lớp, xếp phòng cần khóa/kiểm tra lại dữ liệu bên trong transaction. Kiểm tra ở trình duyệt không đủ.
- Retry giao dịch phải dùng cùng mã tham chiếu/idempotency key; không phát sinh một giao dịch mới cho lần gửi lại.
- Không tin `studentId`, `employeeId` hoặc role từ trình duyệt; lấy từ phiên server và kiểm tra quyền ở backend.
- Request ghi dữ liệu dùng helper API để gửi CSRF.
- Thêm migration mới, không sửa migration đã áp dụng ở máy khác.
- Không commit mật khẩu MySQL, SePay API key hoặc email thật; dùng file local bị `.gitignore` loại khỏi Git.

## 11. Thư viện

### Frontend

| Thư viện | Dùng làm gì |
|---|---|
| React 19 và React DOM | Component, state, render giao diện. |
| Vite 7 | Dev server, proxy `/api`/WebSocket và build production. |
| `@fontsource-variable/roboto` | Font Roboto được đóng gói cùng ứng dụng. |
| Browser `fetch` | HTTP; dùng qua lớp bọc trong `services/api.js`. |

Frontend dùng JSX, CSS thuần và React hooks; hiện không dùng Redux hoặc router riêng.

### Backend (`pom.xml`)

| Dependency | Dùng làm gì |
|---|---|
| `spring-boot-starter-web` | Spring MVC, REST, JSON và embedded server. |
| `spring-boot-starter-security` | Login, session, role, CSRF, filter bảo mật. |
| `spring-boot-starter-data-jpa` | Entity/repository ORM. |
| `spring-boot-starter-validation` | `@Valid` và validation DTO. |
| `spring-boot-starter-websocket` | Cập nhật xếp phòng qua WebSocket. |
| `mysql-connector-j` | Kết nối MySQL. |
| `spring-boot-devtools` | Hỗ trợ reload lúc phát triển. |
| `spring-boot-starter-test` | JUnit, Spring Test, Mockito. |
| Apache PDFBox | Tạo PDF chứng chỉ. |


`pom.xml` đặt Java 21; cần JDK 21 trở lên. Spring Boot quản lý phiên bản các starter; PDFBox và ZXing có phiên bản khai báo riêng.

## 12. Sửa file nào và tránh sửa file nào?

Sửa source trong `frontend/src`, `src/main/java`, `src/main/resources`, migration mới trong `database`, hoặc test tương ứng. Không sửa file biên dịch trong `target`, thư viện trong `frontend/node_modules`, bundle trong `frontend/dist`, hay nội dung trong `.git`. Nếu tính năng dùng cả UI và dữ liệu, cập nhật đủ frontend + API/service + schema/migration + test để các phần khớp nhau.


## Quy tắc thay thế hiện hành — 10/12/2026, bản trình diễn 8080

Phần này thay thế hướng dẫn Test/8088/finalize-test cũ ở các ghi chép phía trên. Bản hiện tại chỉ chạy localhost:8080. Không tự tạo điểm tối đa, không bỏ kiểm tra lịch học hoặc tự cấp chứng nhận qua finalize-test. Endpoint cũ từ chối thao tác này.

Test của Admin điều khiển đồng hồ nghiệp vụ riêng cho lớp có metadata DEMO. Mốc thời gian được tính từ lịch/kỳ thi đã lưu và vẫn kiểm tra quyền, đủ điểm FINAL, chốt, hoàn thành, học phí và chống cấp trùng. Thi thử không bắt buộc và không tham gia điểm cuối khóa của quy chế mới. Lớp thật và dữ liệu lịch sử không được chuyển giờ hoặc tính lại.

Migration56 bổ sung registry dataset, đồng hồ từng lớp, audit chuyển mốc/ghi nhận demo, trigger ngăn trộn đăng ký thật/demo và view loại demo khỏi báo cáo tài chính thật. Không tạo lại bảng nghiệp vụ lớp, học viên hoặc hóa đơn.

Xem [báo cáo đối chiếu Railway và kế hoạch triển khai](RELEASE_READINESS_2026-12-10.md) cùng [hướng dẫn nghiệm thu 8080](LOCAL_DEMO_ACCEPTANCE_8080.md). Bản hiện tại đạt 61 test backend và 23 test frontend; chưa push/deploy/migration production.