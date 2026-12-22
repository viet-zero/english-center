# Sửa giao diện điện thoại — 22/12/2026

Phạm vi: chỉ CSS và tài liệu. Không sửa Java, JSX, API, phân quyền, SQL, dependency, cấu hình Railway hoặc biến môi trường.

- Popup chuông thông báo ở điện thoại neo theo viewport, có lề hai bên và giới hạn chiều cao/cuộn.
- Tiêu đề dialog co và ngắt chuỗi dài; nút đóng không bị ép nhỏ. Mã lớp dài ở chi tiết Giảng viên được phép xuống dòng.
- Dòng thu tiền mặt dùng cột co được, cho mã hóa đơn xuống dòng; ở màn hình hẹp chuyển một cột, giữ thứ tự nội dung và nút xác nhận.
- Giảm padding/gap của panel, hộp thoại, thẻ ca, thống kê, lớp/khóa học trên điện thoại. Giữ chữ ô nhập ở 1rem, không thu nhỏ chữ toàn trang để ép nội dung.
- Có breakpoint một cột cho vùng rất hẹp khi màn hình nhỏ hoặc phóng to. Giữ bảng rộng trong vùng cuộn riêng.
- Giữ viewport width=device-width, initial-scale=1; không thêm maximum-scale, user-scalable=no, CSS zoom/transform scale hoặc sự kiện chặn cử chỉ phóng to. Chưa kiểm tra pinch zoom trên thiết bị thật.

Kiểm tra: 33/33 test frontend đạt, không skip; Vite production build đạt; diff chỉ CSS/tài liệu, mã nghiệp vụ và database có cùng hash Git với commit 86657ec. Backend 109/109 là bằng chứng bản nền, không tuyên bố chạy lại trong lượt CSS này.

Giới hạn: runtime trình duyệt vẫn lỗi CreateProcessWithLogonW failed: 3. Chưa có ảnh mobile mới hoặc phép đo layout/zoom Android/iPhone; không đánh dấu toàn bộ UI PASS. Kiểm tra HTTPS, asset và API online không thay thế kiểm thử trực quan.

Rollback bằng commit 86657eccde939352bcb486e03614fda61c889337; không chạy SQL hoặc restore database. Giữ Auto Deploy và ứng dụng cũ chạy trong lúc build; chuyển sang bản mới sau healthcheck.
