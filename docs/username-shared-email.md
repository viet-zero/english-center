# Tên đăng nhập và email liên hệ

- Đăng nhập bằng `tai_khoan.username` duy nhất. Họ tên là thông tin hồ sơ.
- Tạo học viên/nhân viên và tạo nhanh đều nhập tên đăng nhập riêng, không tự thay bằng số điện thoại.
- Email liên hệ được dùng chung giữa nhiều hồ sơ. Các giới hạn số điện thoại hiện có giữ nguyên.
- Quản trị viên có thể sửa tên đăng nhập trong Quản lý tài khoản. Sửa tài khoản vô hiệu các phiên cũ như trước.
- Quên mật khẩu nhận tên đăng nhập, chỉ cấp mã/liên kết cho tài khoản đó. Email hướng dẫn nêu rõ tên đăng nhập; token vẫn gắn account ID.
- Tài khoản đang có giữ nguyên tên đăng nhập, ID, mật khẩu và vai trò. Tài khoản cũ có tên đăng nhập dạng số vẫn dùng được đúng tên đó; quản trị viên có thể đổi tên khi cần.

## Cập nhật cơ sở dữ liệu

Chạy `database/migrations/58-username-login-shared-email.sql` trên schema ứng dụng trước khi dùng email trùng. Migration chỉ bỏ UNIQUE trên riêng cột email của `nguoi_dung`, giữ/chuyển sang index tra cứu thường; không sửa hay xóa bản ghi. Chạy lại không tạo index trùng.

Bản cài mới từ `database/english-center.sql` và DDL `database/docs/refactored/english-center-refactored.sql` đã dùng index email thường. Các bản dump lịch sử cần áp dụng migration 58 sau các migration liên quan.

## Kiểm tra bắt buộc

Tạo hai tài khoản tên khác nhau, số điện thoại hợp lệ khác nhau và cùng email; đăng nhập riêng từng tài khoản; tên trùng bị từ chối. Cấp lại mật khẩu theo tên A chỉ thay đổi token/mật khẩu của A; tài khoản B và phiên của B không bị thay đổi. Kiểm tra sửa tên/email, số lần đăng nhập sai và đăng xuất/vô hiệu phiên.
