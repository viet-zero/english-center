# Các quy tắc tạm phục vụ kiểm thử local

Ngày cập nhật: 11/12/2026.

Chỉ xét điểm cuối khóa là quy tắc nghiệp vụ chính thức theo yêu cầu mới, không còn là chế độ QA riêng. Đã bỏ nút và endpoint chuyển lớp thử. Lớp đã hoàn thành vẫn giữ kết quả lịch sử.

Cờ `app.local-qa.relax-schedule` chỉ có hiệu lực khi profile local-qa và URL database khớp đúng 127.0.0.1:3306/red_english_test hoặc 127.0.0.1:33317/assessment_qa. Luồng lớp chưa hoàn thành hiện kiểm tra thời gian FINAL kết thúc; không cần bật cờ để chỉ xét cuối khóa. Tắt cờ sau nghiệm thu để tránh tác động tới nhánh quy chế lịch sử.

Không nới kiểm tra điểm, học phí hoặc chống cấp giấy trùng. Không chạy migration hay deploy production trước nghiệm thu.


Cập nhật trang chốt kết quả: bỏ việc dùng cờ nới lịch để kết luận lịch học hoàn tất. Điều kiện lịch học/thi/điểm/ngày kết thúc độc lập và hiển thị đúng trạng thái thực. Luồng hoàn thành bình thường không bỏ điều kiện lịch dù cờ Test bật. Nếu cần tạo chứng nhận trên dữ liệu thử, dùng endpoint finalize-test riêng, bị khóa ngoài local-qa và schema được phép; không biến các chỉ số checklist thành dữ liệu giả trước thao tác Test.

## Quy tắc thay thế hiện hành — 10/12/2026, bản trình diễn 8080

Phần này thay thế hướng dẫn Test/8088/finalize-test cũ ở các ghi chép phía trên. Bản hiện tại chỉ chạy localhost:8080. Không tự tạo điểm tối đa, không bỏ kiểm tra lịch học hoặc tự cấp chứng nhận qua finalize-test. Endpoint cũ từ chối thao tác này.

Test của Admin điều khiển đồng hồ nghiệp vụ riêng cho lớp có metadata DEMO. Mốc thời gian được tính từ lịch/kỳ thi đã lưu và vẫn kiểm tra quyền, đủ điểm FINAL, chốt, hoàn thành, học phí và chống cấp trùng. Thi thử không bắt buộc và không tham gia điểm cuối khóa của quy chế mới. Lớp thật và dữ liệu lịch sử không được chuyển giờ hoặc tính lại.

Migration56 bổ sung registry dataset, đồng hồ từng lớp, audit chuyển mốc/ghi nhận demo, trigger ngăn trộn đăng ký thật/demo và view loại demo khỏi báo cáo tài chính thật. Không tạo lại bảng nghiệp vụ lớp, học viên hoặc hóa đơn.

Xem [báo cáo đối chiếu Railway và kế hoạch triển khai](RELEASE_READINESS_2026-12-10.md) cùng [hướng dẫn nghiệm thu 8080](LOCAL_DEMO_ACCEPTANCE_8080.md). Bằng chứng mới nhất: backend 63 test, 0 lỗi/0 error/0 skip trên MySQL clone cô lập; frontend 23/23 và Vite build đạt ở lượt trước. Brevo thật chưa cấu hình local. Chưa push/deploy/migration production.

MySQL integration test DemonstrationMySqlTest requires DEMO_TEST_DB_URL and DEMO_TEST_DB_PASSWORD to be set in the local test process. The database password is read from the environment and must not be stored in source or sent in chat.
