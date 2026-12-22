# Vận hành thông thường và xác nhận chuyển khoản — 2026-12-21

## Phạm vi và kết quả

Đây là thay đổi **local**, chưa push/deploy hoặc sửa MySQL Railway. Không sửa báo cáo Word/PDF ở lượt này.
Source Spring Boot/React giữ năm vai trò. Không có Python trong mã ứng dụng hoặc Dockerfile.

- Học viên bấm “Đã thanh toán” cho đơn chuyển khoản hợp lệ: ghi nhận số tiền do backend lấy từ đơn,
  tạo đăng ký/hóa đơn, chuyển PAID_PENDING_ASSIGNMENT và gửi thông báo PLACEMENT cho Đào tạo ngay.
- Không chờ SePay hoặc ngân hàng gửi webhook. Đây là xác nhận của người dùng, **không phải bằng chứng
  hệ thống đã kiểm tra sao kê ngân hàng**; lưu reference SELF-CONFIRMED để truy vết đúng nguồn ghi nhận.
- Đơn cũ đã báo chuyển khoản còn PENDING có thể xác nhận lại bằng nút thanh toán. Không tự sửa hàng loạt
  lịch sử đang có. Đơn hết hạn chưa báo chuyển khoản không được tự cộng tiền.
- Chuyển khoản tại quầy/đóng thêm sau bảo lưu cũng ghi nhận ngay. Bảo lưu chỉ đối trừ, không tạo dòng tiền
  mới; khoản tiền ghi nhận là phần thực tế cần đóng thêm theo hóa đơn. Đã sửa đồng bộ bộ nhớ JPA của hóa đơn.
- Tiền mặt giữ quy trình Đào tạo thu và kế toán xác nhận từng khoản. Bàn giao không tạo doanh thu lần hai.
- Bấm lặp không tạo thêm hóa đơn/đăng ký/giao dịch/thông báo. Callback khớp đến sau chỉ đối chiếu lần đầu;
  một lần chuyển khác biệt tiếp theo được đưa vào đối soát, không âm thầm bỏ qua tiền thừa.
- QR chuyển khoản chỉ cần ngân hàng và tài khoản nhận. Webhook API key chỉ dùng để xác thực callback tùy chọn.
- Đã gỡ cờ CHECKOUT_SELF_CONFIRM và endpoint payment-mode, không còn nhánh chờ webhook phụ thuộc cờ local.

## Phần demo đã loại bỏ thực sự

Đã xóa các bảng khỏi bộ cài mới: completion_test_mode, demo_dataset, demo_member, demo_class_clock,
demo_stage_audit, demo_payment_audit, demo_email_outbox. Đã gỡ service/controller/filter, trang, API,
CSS và launcher tạo dữ liệu tương ứng. Không dùng class no-op thay cho chức năng đã bỏ.
class_business_time vẫn là VIEW nhưng chỉ trả giờ Việt Nam hiện tại bằng UTC_TIMESTAMP()+7 giờ;
không có dữ liệu override, dataset, stage hoặc revision. Giữ kiểm tra thời điểm nhập/chốt điểm thật.
Password reset giữ token băm, hạn dùng, ràng buộc tên đăng nhập và chống dùng lại; chỉ gửi qua Brevo,
không lưu đường dẫn khôi phục dạng rõ vào hộp thư giả. Lượt QA không gửi email thật.
Hoàn tiền là kế toán ghi nhận khoản **đã chi trả**, bắt buộc confirmedPaid=true và chứng từ/ghi chú;
không có API tự chuyển tiền ngân hàng hoặc nút hoàn tiền mô phỏng.

Bộ cài trước lượt gỡ demo đã có 48 bảng (gồm account_username_sequence của thay đổi tài khoản);
bỏ đúng 7 bảng thành **41 bảng vật lý, 5 VIEW**. Đây không phải phép đổi tên bảng để giảm số lượng.
ERD 22 thực thể là phạm vi báo cáo riêng; không tự thay phạm vi đó theo số bảng kỹ thuật.

## Lịch sử và điều kiện nâng cấp production

Không chạy bộ cài mới lên database đang có dữ liệu. Không push khi Auto Deploy có thể triển khai
source chưa tương thích schema. SchemaCompatibilityCheck chỉ đọc information_schema để chặn schema cũ;
đó là điểm kiểm tra tên bảng đã nghỉ, không phải mã đọc/ghi nghiệp vụ demo.

Hai cột reporting_excluded trên hoc_vien và sepay_su_kien là dấu loại trừ lịch sử ngoài nghiệp vụ khỏi
báo cáo, không phải chế độ mô phỏng. Không có API cấp cho người dùng để bật hoặc tạo dữ liệu loại này.
Chúng không được tự động đặt trên dữ liệu production. Bản cài mới để FALSE, không có dữ liệu học viên.

Trước khi triển khai cần:

1. Tắt Auto Deploy theo quyền đã được phê duyệt, lên lịch bảo trì và lấy backup production mới; xác minh SHA-256,
   restore vào schema local riêng. Giữ deployment/commit cũ và cấu hình cũ để quay lại.
2. Kiểm kê membership, lớp, tài khoản, tiền thu, hoàn, bảo lưu, đối trừ và các định danh giả lập cũ.
   Xuất bản lưu chỉ đọc ngoài repository để bảo toàn lịch sử trước khi bỏ các bảng phụ trợ.
3. Trên clone, khóa tài khoản demo cũ và thu hồi phiên bằng cơ chế auth_version hiện có trước khi bỏ filter.
   Không để tài khoản từng bị giới hạn theo dataset trở thành tài khoản có quyền không giới hạn.
4. Đối chiếu từng dòng và tổng của bốn report_* cũ với phương án loại trừ mới. Nếu một học viên bị trộn dòng
   tiền thật và giả lập, **không đánh dấu toàn bộ học viên rồi che doanh thu thật**: dừng phần nâng cấp đó,
   lập danh sách riêng và chốt phương án bảo toàn theo từng giao dịch trước khi áp dụng.
5. Lập migration nâng cấp riêng, chuyển các dấu/lịch sử cần thiết, thay VIEW, kiểm tra FK và chỉ bỏ bảy bảng
   sau khi xác minh đầy đủ. Không lấy english-center.sql làm migration cho database đang dùng.
6. Chạy lại test trên bản restore đã nâng cấp; so sánh số dòng, PK/FK, tổng tiền và bảng kê từng giao dịch.
   **Lượt này chưa thực hiện bước chuyển đổi dữ liệu production hoặc diễn tập chuyển đổi lịch sử mới.**
7. Chỉ sau báo cáo và phê duyệt phù hợp mới push/deploy vào Railway hiện có, kiểm tra trực tiếp luồng tiền mặt,
   chuyển khoản, hàng chờ và hoàn tiền. Không cần đổi các cờ demo production cũ để bật tính năng mới: source đã bỏ chúng.

Rollback ứng dụng và database là hai việc riêng. Nếu đã đổi schema thì không chạy app cũ trên schema mới
mà chưa thử tương thích. Giữ dữ liệu giao dịch mới, không restore đè backup cũ khi đã có phát sinh.
Docker Build thực tế và UI production của bản này **chưa kiểm thử**; không đánh dấu PASS.

## Bằng chứng local

- Maven Wrapper verify trên MySQL local mới cô lập: **107 test, 0 failure, 0 error, 0 skipped**.
- Frontend node --test: **29/29**, Vite build thành công.
- StudentTransferConfirmationMySqlTest: **10 ca**, gồm đăng nhập/CSRF thật ở API học viên, luồng quầy,
  khoản đóng thêm sau bảo lưu, lặp thao tác, quyền sở hữu, callback muộn, doanh thu và thời gian thật.
- StudentRequestRefundControllerTest: **3 ca** bắt buộc xác nhận đã chi trả.
- SchemaCompatibilityCheckTest: **3 ca** chặn schema cũ/cho schema phù hợp.
- Bộ SQL một file import mới thành công; năm vai trò, toàn bộ năm VIEW đọc được, 78 FK trong metadata.
- SQL SHA-256: 9C5B40095F72ACAC7184D8C6EFDCB03509473718C4B98A990B2AC244C42E4888.
- Metadata/cột/PK/FK/index/CHECK hiện hành: database/docs/current/ (truy vấn local, không phải production).
- XML test và log: target/surefire-reports và target/installer-qa. Báo cáo riêng và archive trước thay đổi
  giữ ngoài repository tại thư mục làm việc demo-removal. Không đưa backup hoặc thông tin đăng nhập lên Git.

Không tuyên bố đã nghiệm thu lại mọi màn hình năm vai trò; không thay kết quả UI production trước đây
bằng kết quả API/service local này. Những snapshot M57 trong docs/refactored được ghi rõ là lịch sử.

Đóng gói `mvnw -Pproduction-web -DskipTests package`: thành công sau lượt verify ở trên.
JAR có React web/index.html; không còn class demo hoặc endpoint frontend đã nghỉ.
SHA-256 JAR: 4a2b93508902eac0eeb7b07a85f44bfaaf0823d3b7cb8a834c4eaf07d13ed4e2
Đây là kiểm tra đóng gói local, không phải Docker Build hoặc deploy Railway.
