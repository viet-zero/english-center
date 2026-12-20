# Tên đăng nhập và email liên hệ

- Đăng nhập bằng `tai_khoan.username` duy nhất. Họ tên là thông tin hồ sơ.
- Tạo học viên/nhân viên, tạo nhanh và tạo tài khoản demo đều tự sinh tên đăng nhập: tên cuối không dấu, viết thường + năm tạo tại Việt Nam + số thứ tự ít nhất 3 chữ số, ví dụ `Nguyễn Văn An` → `an2026001`. Một tên chuẩn hóa trong cùng năm dùng chung bộ đếm; người trùng tên kế tiếp là `an2026002`.
- Máy chủ cấp tên cuối cùng; trường username từ client không quyết định tên mới. Giao diện hiển thị tên sau tạo, email kích hoạt nêu tên đó. Bộ đếm `account_username_sequence` khóa theo tên/năm trong giao dịch tạo tài khoản, tránh trùng khi tạo đồng thời; giao dịch lỗi hoàn tác cả bộ đếm. Tên đã được dùng sẽ được bỏ qua. Tên dài tối đa 60 chữ cái; tên không chuyển được sang chữ Latin dùng `user`.
- Email liên hệ được dùng chung giữa nhiều hồ sơ. Các giới hạn số điện thoại hiện có giữ nguyên.
- Quản trị viên có thể sửa tên đăng nhập trong Quản lý tài khoản. Sửa tài khoản vô hiệu các phiên cũ như trước.
- Quên mật khẩu nhận tên đăng nhập, chỉ cấp mã/liên kết cho tài khoản đó. Email hướng dẫn nêu rõ tên đăng nhập; token vẫn gắn account ID.
- Tài khoản đang có giữ nguyên tên đăng nhập, ID, mật khẩu và vai trò. Tài khoản cũ có tên đăng nhập dạng số vẫn dùng được đúng tên đó; quản trị viên có thể đổi tên khi cần.

## Cập nhật cơ sở dữ liệu

Chạy `database/migrations/58-username-login-shared-email.sql` trên schema ứng dụng trước khi dùng email trùng. Migration chỉ bỏ UNIQUE trên riêng cột email của `nguoi_dung`, giữ/chuyển sang index tra cứu thường; không sửa hay xóa bản ghi. Chạy lại không tạo index trùng.

Bản cài mới từ `database/english-center.sql` và DDL `database/docs/refactored/english-center-refactored.sql` đã dùng index email thường. Các bản dump lịch sử cần áp dụng migration 58 sau các migration liên quan.

Trước khi triển khai tự sinh tên, chạy `database/migrations/59-generated-usernames.sql`. Migration chỉ tạo bộ đếm nếu chưa có, không đổi tên tài khoản cũ. Số thứ tự bắt đầu 001 theo từng tên/năm, tăng tiếp sau 999 thành 1000; tên không tự đổi khi sửa họ tên hay sang năm mới. Bộ đếm được lưu trong MySQL nên khởi động lại ứng dụng không đặt lại số.

## Kiểm tra bắt buộc

Tạo hai tài khoản tên khác nhau, số điện thoại hợp lệ khác nhau và cùng email; đăng nhập riêng từng tài khoản; tên trùng bị từ chối. Cấp lại mật khẩu theo tên A chỉ thay đổi token/mật khẩu của A; tài khoản B và phiên của B không bị thay đổi. Kiểm tra sửa tên/email, số lần đăng nhập sai và đăng xuất/vô hiệu phiên.

## Luồng khôi phục mật khẩu

Màn hình đầu chỉ có hành động chính Gửi mật khẩu tạm. Backend xác nhận tên tài khoản đủ điều kiện và tiếp nhận yêu cầu gửi thư trước khi trả lại username chuẩn để giao diện chuyển bước. Tên không hợp lệ hoặc gửi thư thất bại được báo lỗi; giao diện giữ nguyên bước nhập tên.

Ở bước tiếp theo, giao diện hiện rõ tên đăng nhập đang khôi phục và gửi kèm tên đó khi đặt mật khẩu. Backend đối chiếu tên với chủ sở hữu mã tạm; dùng mã của tài khoản khác bị từ chối và không tiêu thụ mã đó. Email ghi rõ tên đăng nhập, mã một lần và liên kết đặt mật khẩu. Liên kết kích hoạt cũ vẫn dùng được.

Điều kiện mật khẩu được hiển thị từng dòng; giữ nguyên giới hạn độ dài, chữ hoa/thường/số và kiểm tra khác mật khẩu hiện tại. Không cần migration database cho thay đổi này.

## Số điện thoại liên hệ dùng chung

Áp dụng migration 60-shared-contact-phone.sql để bỏ UNIQUE riêng trên phone và giữ index thường. Email và số điện thoại có thể dùng chung; API vẫn bắt buộc số điện thoại đúng 10 chữ số. Không thay đổi tên đăng nhập, mật khẩu, học phí hoặc giao dịch của tài khoản có sẵn. Tên đăng nhập vẫn duy nhất và là định danh cho đăng nhập/khôi phục. Tra cứu học viên trả danh sách, người dùng chọn đúng mã học viên; hóa đơn và khoản thu tiếp tục liên kết theo student_id/enrollment_id, không theo số điện thoại.
