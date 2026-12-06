# Danh mục file frontend

Đường dẫn trong bảng tính từ thư mục `frontend/`. `node_modules/` chứa thư viện cài đặt và `dist/` chứa kết quả build.

## Khởi động và cấu hình

| File | Mục đích |
|---|---|
| [index.html](../frontend/index.html) | Trang HTML chứa điểm gắn ứng dụng React. |
| [package.json](../frontend/package.json) | Khai báo thư viện và lệnh dev, test, build. |
| [package-lock.json](../frontend/package-lock.json) | Khóa phiên bản thư viện để cài lại nhất quán. |
| [vite.config.js](../frontend/vite.config.js) | Cấu hình chạy và build bằng Vite. |
| [README.md](../frontend/README.md) | Hướng dẫn frontend của dự án. |
| [.gitignore](../frontend/.gitignore) | Quy định tệp cục bộ và tệp sinh tự động được Git bỏ qua. |
| [public/course-cover.jpg](../frontend/public/course-cover.jpg) | Ảnh bìa dùng cho thẻ khóa học. |
| [src/main.jsx](../frontend/src/main.jsx) | Khởi động React và gắn ứng dụng vào trang HTML. |
| [src/App.jsx](../frontend/src/App.jsx) | Điều phối phiên đăng nhập, vai trò, URL và màn hình đang mở. |
| [src/styles/index.css](../frontend/src/styles/index.css) | Kiểu hiển thị chung, bố cục, màu sắc và kích thước màn hình. |

## Màn hình nghiệp vụ

| File | Mục đích |
|---|---|
| [src/pages/AcademicsPage.jsx](../frontend/src/pages/AcademicsPage.jsx) | Thông tin lớp của học viên hoặc lớp giảng viên phụ trách. |
| [src/pages/AccountingInvoicesPage.jsx](../frontend/src/pages/AccountingInvoicesPage.jsx) | Kế toán tra cứu hóa đơn và xem biên lai. |
| [src/pages/AccountsPage.jsx](../frontend/src/pages/AccountsPage.jsx) | Quản trị tìm, lọc và chỉnh sửa tài khoản. |
| [src/pages/AdminPage.jsx](../frontend/src/pages/AdminPage.jsx) | Biểu mẫu tạo tài khoản học viên hoặc nhân viên. |
| [src/pages/CashShiftPage.jsx](../frontend/src/pages/CashShiftPage.jsx) | Màn quản lý mở ca, chốt ca, bảng kê và lịch sử ca. |
| [src/pages/CatalogAdmin.jsx](../frontend/src/pages/CatalogAdmin.jsx) | Quản lý danh mục khóa, học phí, lớp và biểu mẫu tạo lớp theo ca. |
| [src/pages/CollectionsPage.jsx](../frontend/src/pages/CollectionsPage.jsx) | Ghi nhận học phí, xác nhận khoản thu và xem giao dịch theo nhân viên. |
| [src/pages/CompletionPage.jsx](../frontend/src/pages/CompletionPage.jsx) | Chốt kết quả, xem điểm tổng kết và chứng chỉ. |
| [src/pages/CouponsPage.jsx](../frontend/src/pages/CouponsPage.jsx) | Tạo, lọc và quản lý mã giảm học phí. |
| [src/pages/CoursesPage.jsx](../frontend/src/pages/CoursesPage.jsx) | Học viên chọn khóa mới, đăng ký và theo dõi thanh toán. |
| [src/pages/DemoEmailPage.jsx](../frontend/src/pages/DemoEmailPage.jsx) | Xem hộp thư khôi phục trong chế độ demo. |
| [src/pages/EnrollmentsPage.jsx](../frontend/src/pages/EnrollmentsPage.jsx) | File trống (0 byte). |
| [src/pages/ExamManagementPage.jsx](../frontend/src/pages/ExamManagementPage.jsx) | Quản lý lịch thi, lớp dự thi và giám thị. |
| [src/pages/HomePage.jsx](../frontend/src/pages/HomePage.jsx) | File trống (0 byte). Tổng quan học viên ở StudentDashboard.jsx. |
| [src/pages/LearningContent.jsx](../frontend/src/pages/LearningContent.jsx) | Nội dung học tập và bài tập của lớp. |
| [src/pages/LessonAttendance.jsx](../frontend/src/pages/LessonAttendance.jsx) | Hiển thị và ghi nhận điểm danh theo buổi. |
| [src/pages/LoginPage.jsx](../frontend/src/pages/LoginPage.jsx) | Biểu mẫu đăng nhập. |
| [src/pages/PasswordPage.jsx](../frontend/src/pages/PasswordPage.jsx) | Đổi mật khẩu khi đã đăng nhập. |
| [src/pages/PasswordRecoveryPage.jsx](../frontend/src/pages/PasswordRecoveryPage.jsx) | Yêu cầu khôi phục và đặt mật khẩu qua luồng kích hoạt hoặc khôi phục. |
| [src/pages/RevenuePage.jsx](../frontend/src/pages/RevenuePage.jsx) | Báo cáo doanh thu, hoàn tiền, biểu đồ và xuất báo cáo. |
| [src/pages/RoomSchedulingPage.jsx](../frontend/src/pages/RoomSchedulingPage.jsx) | Xem lịch phòng và xếp lớp vào phòng theo ngày, ca. |
| [src/pages/StudentDashboard.jsx](../frontend/src/pages/StudentDashboard.jsx) | Trang tổng quan, hồ sơ, lịch và thông báo của học viên. |
| [src/pages/StudentOrdersPage.jsx](../frontend/src/pages/StudentOrdersPage.jsx) | Khóa đã đăng ký, lịch sử và chi tiết đơn của học viên. |
| [src/pages/StudentRequestsPage.jsx](../frontend/src/pages/StudentRequestsPage.jsx) | Xử lý yêu cầu hủy, bảo lưu, đổi lớp và hoàn tiền theo vai trò. |
| [src/pages/TrainingPage.jsx](../frontend/src/pages/TrainingPage.jsx) | Xuất lại CatalogAdmin cho màn danh mục của Đào tạo. |
| [src/pages/TrainingRegistrationsPage.jsx](../frontend/src/pages/TrainingRegistrationsPage.jsx) | Đào tạo đăng ký hộ và xếp học viên vào lớp. |
| [src/pages/TuitionPage.jsx](../frontend/src/pages/TuitionPage.jsx) | Tra cứu học phí, định dạng tiền và cung cấp màn đối soát online. |
| [src/pages/WeekPage.jsx](../frontend/src/pages/WeekPage.jsx) | Thời khóa biểu theo tuần. |
| [src/pages/WorkSchedulePage.jsx](../frontend/src/pages/WorkSchedulePage.jsx) | Xem lịch làm việc cá nhân hoặc quản lý lịch nhân viên. |

## Thành phần dùng chung

| File | Mục đích |
|---|---|
| [src/components/ActionDialog.jsx](../frontend/src/components/ActionDialog.jsx) | Hộp thoại nổi có tiêu đề và nút đóng. |
| [src/components/CashShiftGuard.jsx](../frontend/src/components/CashShiftGuard.jsx) | Kiểm tra ca đang mở và hiển thị cảnh báo. Chưa thấy nơi dùng trong frontend. |
| [src/components/DateTimeField.jsx](../frontend/src/components/DateTimeField.jsx) | Nhập ngày hoặc ngày giờ bằng bàn phím, mở lịch và hiển thị thứ. |
| [src/components/GlobalSearch.jsx](../frontend/src/components/GlobalSearch.jsx) | Tìm kiếm từ thanh đầu trang và mở kết quả tương ứng. |
| [src/components/Header.jsx](../frontend/src/components/Header.jsx) | Thanh công cụ trên cùng. |
| [src/components/HeaderIdentity.jsx](../frontend/src/components/HeaderIdentity.jsx) | Tên, vai trò và ảnh đại diện trên thanh đầu trang. |
| [src/components/NotificationBell.jsx](../frontend/src/components/NotificationBell.jsx) | Chuông thông báo và danh sách thông báo. |
| [src/components/PaginatedTable.jsx](../frontend/src/components/PaginatedTable.jsx) | Bảng dữ liệu có phân trang. |
| [src/components/PasswordField.jsx](../frontend/src/components/PasswordField.jsx) | Ô nhập mật khẩu có nút hiện hoặc ẩn. |
| [src/components/SearchableSelect.jsx](../frontend/src/components/SearchableSelect.jsx) | Ô chọn có tìm kiếm, kèm hàm chuẩn hóa từ khóa. |
| [src/components/SearchableSelect.css](../frontend/src/components/SearchableSelect.css) | Kiểu hiển thị cho ô chọn và danh sách kết quả tìm kiếm. |
| [src/components/Sidebar.jsx](../frontend/src/components/Sidebar.jsx) | Menu điều hướng theo vai trò. |
| [src/components/StatusBadge.jsx](../frontend/src/components/StatusBadge.jsx) | Nhãn trạng thái đơn, điểm danh, lịch thi. |
| [src/components/StatusToast.jsx](../frontend/src/components/StatusToast.jsx) | Thông báo kết quả thao tác. |
| [src/components/useRevealEditor.js](../frontend/src/components/useRevealEditor.js) | Đưa vùng chỉnh sửa vào tầm nhìn khi mở. |

## Dịch vụ và kiểm thử

| File | Mục đích |
|---|---|
| [src/services/api.js](../frontend/src/services/api.js) | Gọi API backend, xử lý phiên và CSRF. |
| [src/services/passwordRules.js](../frontend/src/services/passwordRules.js) | Kiểm tra quy tắc đặt mật khẩu. |
| [src/services/revenueWorkbook.js](../frontend/src/services/revenueWorkbook.js) | Tạo bảng tính xuất báo cáo doanh thu. |
| [test/api.test.js](../frontend/test/api.test.js) | Kiểm tra cách giao diện gửi yêu cầu API bằng phản hồi giả lập. |
| [test/passwordRules.test.js](../frontend/test/passwordRules.test.js) | Kiểm tra quy tắc đổi mật khẩu. |
