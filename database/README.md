# Cơ sở dữ liệu Red English — vận hành thông thường

Bộ cài duy nhất: **english-center.sql** — **41 bảng vật lý, 5 VIEW**.
Đã bỏ 6 bảng demo_* và completion_test_mode. Không có tài khoản, mật khẩu hoặc
giao dịch mẫu. Năm vai trò và cấu hình bảo lưu mặc định được khởi tạo sẵn.
Lớp thuộc trực tiếp khóa học; không có HOC_PHAN.

## Cài mới

1. Tạo database MySQL 8 trống, chọn nó trong Workbench.
2. Chạy toàn bộ english-center.sql một lần. Không dùng --force hoặc import lại
   lên database đã có dữ liệu.
3. Cấu hình datasource và giữ ddl-auto=validate. Cấp tài khoản quản trị đầu tiên
   bằng quy trình quản trị riêng; bộ cài không đưa sẵn mật khẩu dùng chung.

Đây là bộ cài mới, không phải migration hoặc backup. Không import lên Railway
hiện có. Nâng cấp dữ liệu cũ cần bảo toàn lịch sử, đánh dấu dữ liệu ngoài nghiệp vụ,
khóa tài khoản trình diễn cũ trước khi bỏ cơ chế cách ly, rồi kiểm thử trên clone.
Source mới chặn khởi động nếu thiếu hai cột reporting_excluded bắt buộc.

## Thanh toán

- Chuyển khoản: học viên xác nhận đã thanh toán thì ghi nhận đủ tiền theo đơn,
  tạo hóa đơn/đăng ký và thông báo Đào tạo chờ xếp lớp ngay; không chờ webhook.
- Tiền mặt: nhân viên thu và kế toán xác nhận theo quy trình từng khoản.
- Webhook ngân hàng là tùy chọn để đối chiếu; không cộng lại khoản đã xác nhận.
- Không còn đồng hồ giả, QR giả, email giả hoặc nút chuyển nhanh giai đoạn.

reporting_excluded là dấu loại trừ lịch sử ngoài nghiệp vụ khỏi báo cáo tài chính;
không cấp khả năng tạo dữ liệu mô phỏng và không có API thay đổi dấu này.
class_business_time chỉ trả thời gian Việt Nam hiện tại từ UTC_TIMESTAMP().

## Kiểm thử và tài liệu

Chạy tools/Test-Database-Installer.ps1: tự tạo MySQL trên cổng local riêng, import
SQL, chạy test và dọn đúng dữ liệu tạm của lượt chạy; không cần mật khẩu server
MySQL đang sử dụng. tools/Export-Schema-Docs.ps1 chỉ đọc schema local được chỉ định,
xuất CSV cột, PK/FK, index, CHECK và từ điển dữ liệu; không tạo SQL thứ hai.

docs/current chứa metadata được xuất trong kiểm thử schema mới. docs/refactored
là snapshot M57 cũ; không dùng các số lượng/bảng kỹ thuật cũ làm schema hiện hành.
Các công cụ/SQL cũ đã được sao lưu ngoài repository trước khi loại bỏ.
