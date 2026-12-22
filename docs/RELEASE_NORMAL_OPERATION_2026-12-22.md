# Phát hành vận hành thông thường — 22/12/2026

## Hành vi được chốt

- Giữ năm vai trò hiện có; gỡ chức năng trình diễn, tạo bộ dữ liệu giả và chuyển nhanh thời gian.
- Học viên xác nhận chuyển khoản hợp lệ thì ghi nhận ngay theo số tiền của đơn, tạo đăng ký/hóa đơn/giao dịch và thông báo chờ xếp lớp. Nguồn giao dịch là `SELF-CONFIRMED-<orderCode>`. Đây là lời xác nhận của người dùng, không phải xác nhận đã nhận tiền từ ngân hàng. Không chờ SePay và không dựng callback ngân hàng giả.
- Tiền mặt vẫn cần Đào tạo thu và kế toán xác nhận từng khoản. Xác nhận bàn giao không tạo thêm doanh thu. Giữ chống lặp, đối soát khoản không khớp, bảo lưu, đối trừ và hoàn tiền đã thực chi.
- Tổng quan xếp lớp đếm **lượt đăng ký**, đồng nhất với các thẻ ca. Tách lượt đã xếp khỏi chỗ đang giữ. Chỉ tính chỗ có thể nhận học viên; lớp không còn nhận, đã hủy hoặc quá sức chứa không tạo chỗ có thể xếp. Có nhóm chưa chọn ca và nhiều ca, tránh bỏ sót hoặc đếm một lớp nhiều lần.
- Ca chưa chọn và nhiều ca xuất hiện khi có dữ liệu hoặc được chọn lọc. Thẻ ca sử dụng toàn chiều rộng trên điện thoại.
- Không bỏ các kiểm tra điểm, học phí, thời điểm thật hoặc phân quyền.

## Dữ liệu và bộ cài

`database/english-center.sql` là bộ cài mới duy nhất trong thư mục database. Không nhập file này vào production đã có dữ liệu.

`ops/production/61-retire-simulation-controls.sql` là bản nâng cấp riêng cho schema hiện hành. Sau nâng cấp: **41 bảng vật lý, 5 VIEW, 78 FK**. Bỏ bảy bảng phụ trợ và hai trigger `demo_enrollment_insert`, `demo_enrollment_update`; không đổi tên để tính giảm số bảng.

Trước khi bỏ bảng, sao lưu đầy đủ và lưu archive ngoài Git. Hai cột `reporting_excluded` bảo toàn phạm vi báo cáo của lịch sử tổng hợp cũ, không phải chế độ demo. Migration từ chối nếu cùng học viên có cả dòng tiền hiển thị và dòng bị loại trừ. Tài khoản bị giới hạn bởi dataset phải được xem xét riêng nếu có; bản backup diễn tập có `demo_member` rỗng nên không tự khóa nhầm tài khoản thường.

Đã diễn tập từ backup production trên MySQL local riêng: bảo toàn từng PK và giá trị của **623 dòng thuộc 41 bảng giữ lại**, bốn báo cáo tài chính không thay đổi, năm VIEW đọc được, không có FK mồ côi. Đã chạy lặp migration, rollback riêng phần cấu trúc nghỉ dùng rồi nâng cấp lại. Cấu trúc bộ cài mới và bản nâng cấp giống nhau về bảng/VIEW, cột, FK, index, CHECK, trigger, routine và event. Những số liệu này là mốc backup diễn tập; phải kiểm tra lại trên backup cuối trong bảo trì.

Rollback database chỉ khôi phục bảy bảng phụ trợ, VIEW cũ và hai trigger; giữ các bảng nghiệp vụ và giao dịch phát sinh mới. Không restore đè backup cũ lên database đang có giao dịch mới.

## Bằng chứng trước triển khai

- Backend Maven verify: **109 test, 0 failure, 0 error, 0 skipped** trên MySQL local cô lập; Java biên dịch target 21.
- Frontend: **33/33** và Vite build thành công.
- HTTP thật với phiên đăng nhập và CSRF trên bản sao dữ liệu: **5 vai trò, 40 kiểm tra**, gồm phân quyền chéo, API nghỉ dùng, quyền sở hữu hóa đơn, số liệu xếp lớp.
- Ba đơn cũ đã báo chuyển khoản được xác nhận trên clone: tổng **4.804.000 đồng**, mỗi đơn tạo đúng một đăng ký/hóa đơn/giao dịch; gửi lại không nhân đôi, doanh thu tăng đúng tổng đó. Đây chưa phải bằng chứng đã xử lý ba đơn trên production.
- JAR có frontend production; SHA-256 `c97b4e2e504591090cc62f6d398c1063d7d4bd55ef8aaf33e37508ae1c174ad2`.
- Các biên bản backup, hash dữ liệu, tài khoản QA và nhật ký triển khai giữ ngoài Git. Không đưa mật khẩu hoặc dump vào repository.

Chưa đánh dấu kiểm thử trực quan desktop/mobile production: bộ điều khiển trình duyệt hiện không khởi tạo được (`CreateProcessWithLogonW failed: 3`). HTTP/API và kiểm tra CSS không thay thế bằng chứng ảnh chụp. Email thật không gửi lại theo yêu cầu người dùng. Docker build Java 21 và nghiệm thu online thuộc bước triển khai Railway tiếp theo.

## Thứ tự triển khai đã được cho phép

1. Chốt commit; đọc lại main, deployment, cấu hình và Auto Deploy. Giữ nguyên một app english-center và một MySQL, database/volume hiện có.
2. Lưu cấu hình raw ngoài Git; tạm tắt trigger Auto Deploy, dừng riêng ứng dụng để bảo trì.
3. Backup production mới, xác minh SHA-256 và restore local; diễn tập lại nâng cấp/rollback và kiểm tra dữ liệu.
4. Áp dụng M61 đã kiểm chứng. Kiểm tra bảo toàn dữ liệu, báo cáo và FK trước khởi động.
5. Gỡ bốn biến đã không còn được source sử dụng: APP_DEMONSTRATION_ENABLED, AUTH_ACTIVATION_DEMO, CHECKOUT_SELF_CONFIRM, SEPAY_DEMO. Giữ nguyên mọi biến khác và biểu thức tham chiếu, dùng skipDeploys.
6. Tích hợp và push main an toàn; deploy đúng commit trên Railway. Kiểm tra Docker build, log, HTTPS, API và dữ liệu. Chỉ xử lý đơn cũ theo danh sách đã đối chiếu, không tạo xác nhận ngân hàng giả.
7. Khôi phục Auto Deploy đúng cấu hình ban đầu khi ứng dụng ổn định. Nếu lỗi nghiêm trọng, dừng app, rollback phần cấu trúc phụ trợ và triển khai commit cũ, bảo toàn tiền phát sinh.

Railway CLI cảnh báo railway.toml ngừng hỗ trợ từ 01/01/2027. Giữ cấu hình đang chạy trong đợt này; chuyển Config as Code là công việc riêng cần đối chiếu sau, không thay đổi âm thầm trong phát hành.

Các tài liệu ngày 21/12 và snapshot M57 là lịch sử tại thời điểm ghi, không dùng số lượng test/bảng cũ thay cho biên bản phát hành này.
