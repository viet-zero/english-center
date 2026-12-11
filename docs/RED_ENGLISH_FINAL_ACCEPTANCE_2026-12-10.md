# Red English — checklist nghiệm thu chính thức (11/12/2026)

Đây là checklist hiện hành cho phiên bản bảo vệ. Các ghi chú ngày 9–10/12 là hồ sơ lịch sử; dùng trạng thái và bằng chứng trong tài liệu này cho kết luận hiện tại.

## Trạng thái phát hành local

| Hạng mục | Trạng thái | Bằng chứng và giới hạn |
|---|---|---|
| Repo / nhánh | PASS | D:/my_code/english-center-1, nhánh feature/registration-room-accounting, nền f6ca2f8. Working tree có 161 mục: 77 sửa, 1 xóa, 83 mới. |
| Rà soát thay đổi | PASS | Đã phân nhóm frontend (57), backend/test (71), migrations mới (19), docs (13), schema snapshot (1). Một file frontend bị xóa được giữ nguyên theo working tree. Không tự ý bỏ các thay đổi hợp lệ. |
| Secret và QA data | PASS có giới hạn | Không thấy file env, dump/backup DB, key hoặc mật khẩu cố định trong repo. Hai ảnh PDF mẫu dưới docs/acceptance-artifacts chứa dữ liệu liên hệ/hóa đơn QA nên được giữ local và loại khỏi commit. |
| Java / Maven | PASS | Maven Wrapper chạy verify trên MySQL clone riêng. Source target Java 21; máy dùng JDK 25. |
| Backend | PASS | Surefire mới nhất: 63 test, 0 lỗi, 0 error, 0 skip; DemonstrationMySqlTest chạy thật trên schema rehearsal cô lập. |
| Frontend | PASS | Bằng chứng giữ lại: 23/23 test và production Vite build thành công. Không có sửa frontend sau lần xác minh đó. Bundle chính khoảng 617.52 kB, vượt cảnh báo 500 kB nhưng không làm hỏng build. |
| git diff --check | WARN (format-only) | Staged diff báo dòng trống cuối file ở migration 53, hai tài liệu có dòng trống cuối file và hard-break Markdown có trailing spaces trong remediation. Không có lỗi whitespace trong logic Java/JS; không sửa migration bytes để giữ nguyên checksum đã rehearsal. |
| Docker Build | NOT RUN | Không cài Docker Desktop theo yêu cầu. Không chặn commit local. Xác minh image/build log trong đợt Railway được duyệt. |
| Vercel staging | NOT RUN | Không có staging theo xác nhận của người dùng. |
| Commit phát hành local | READY | Test hiện hành đạt, checklist và rà soát đã cập nhật. Commit sẽ chỉ tồn tại local; không push. |
| Railway | CHƯA XÁC MINH LẠI | Không có Railway CLI trong môi trường hiện tại. Báo cáo ngày 10/12 ghi nhận service/app và MySQL cũ; Auto Deploy và biến hiện hành cần xem lại trên Dashboard trước đợt phát hành. Không thay đổi production trong lượt này. |

## Checklist chức năng

| Chức năng | Vai trò | Trạng thái | Bằng chứng / giới hạn |
|---|---|---|---|
| Đăng nhập và điều hướng | Cả 5 vai trò | PASS | Bằng chứng trình duyệt 5 vai trò trước đó và kiểm tra API theo role trong MySQL integration. |
| Tạo tài khoản học viên | Đào tạo | PASS backend | Tạo tài khoản không yêu cầu email trả 201, mật khẩu được hash, học viên đăng nhập lại được; tài khoản học viên bị chặn khỏi API quản trị. |
| Kích hoạt tài khoản qua email | Đào tạo | BLOCKED — email | Khi thiếu Brevo, endpoint yêu cầu kích hoạt trả 503 và không tạo người dùng. Chưa gửi email thật. |
| Quên mật khẩu / mật khẩu tạm | Học viên | PASS backend; UI một phần | Trên Edge InPrivate, số điện thoại xuất hiện ngay ở màn hình nhập mật khẩu tạm. MySQL integration đi hết forgot → token demo outbox → đổi mật khẩu → đăng nhập lại. Trình duyệt không hoàn tất bước lưu mật khẩu vì local không gửi được email/mã và thay credential cần người dùng thao tác. |
| Brevo gửi email thật | Học viên, Đào tạo | BLOCKED — điều kiện môi trường | Không có biến Brevo trong môi trường local. Chưa thử gửi email thật; không đổi cấu hình production. Cần kiểm tra BREVO_API_KEY và BREVO_SENDER_EMAIL trên service hiện có trước khi bật luồng email cho người dùng. Đây không chặn commit local. |
| Thanh toán giả lập | Học viên, Admin | PASS backend | Integration tạo đơn demo, Admin thanh toán lặp vẫn chỉ có một biên nhận; học viên và vai trò sai bị từ chối. Dữ liệu demo không làm tăng doanh thu thật. |
| Tiền mặt và bàn giao | Đào tạo, Kế toán | PASS backend | Test MySQL xác nhận nhận tiền, lập batch bàn giao, Kế toán xác nhận một lần; lần lặp bị chặn và chỉ có một giao dịch thành công. |
| Hủy / hoàn tiền | Học viên, Đào tạo, Kế toán | PASS backend | Chặn yêu cầu PENDING trùng; hàng chờ chỉ dành cho Kế toán; xử lý hoàn tiền lặp không tạo phiếu thứ hai và không tăng doanh thu hai lần. |
| Bảo lưu / học trở lại / đối trừ | Học viên, Đào tạo, Kế toán | PASS backend | Kiểm tra học phí bằng, cao và thấp hơn số dư; hóa đơn, phần phải thu, số dư còn lại và bảng giao dịch được đối chiếu; không phát sinh giao dịch thu giả hoặc doanh thu trùng. |
| Đổi lớp | Học viên, Đào tạo | PASS backend | Tạo yêu cầu, duyệt sang lớp lịch khác rồi chuyển lại; backend cập nhật đúng lớp. |
| Ca học, nhóm ngày, phòng và sức chứa | Đào tạo | PASS backend | Schedule validation và RoomSchedulingMySqlTest chạy trên MySQL; kiểm tra trùng lịch/sức chứa. Không tuyên bố đã duyệt mọi biến thể UI qua trình duyệt. |
| Điểm danh, thi và điểm | Giảng viên, Đào tạo | PASS backend | Từ chối điểm danh trước thời gian; tạo FINAL; chặn gửi/chốt trước điều kiện; kiểm tra General English, TOEIC, IELTS và dữ liệu điểm ngoài biên. |
| Test và chuyển giai đoạn nhanh | Admin | PASS backend | Đồng hồ chỉ áp dụng lớp demo, chỉ tiến về trước; lớp thật bị từ chối; điều kiện thời gian/FINAL/điểm vẫn chạy. |
| Hoàn thành lớp và chứng chỉ | Giảng viên, Đào tạo, Học viên | PASS | Integration chốt, hoàn thành, cấp chứng chỉ một lần, chặn cấp trùng/không đủ điều kiện, kiểm tra PDF. Browser E2E cấp và tải chứng chỉ đã đạt ở lượt nghiệm thu trước. |
| Chuông, thông báo và hàng chờ | Cả 5 vai trò | PASS backend | Thông báo đúng tài khoản, đọc một/đọc tất cả cập nhật unread; tài khoản khác không thấy nội dung; role không đúng không đọc được queue. Browser đã xác nhận chuông ở 5 vai trò trước đó. |
| Giao diện responsive / sáng tối | Các trang đã nghiệm thu | PASS có giới hạn | Giữ lại bằng chứng trước đó cho các trang admin/kế toán và layout mobile; lượt này chỉ xác minh trực quan trang nhập mật khẩu tạm. Chưa khẳng định mọi trang và mọi kích thước đã được rà lại. |
| SePay chuyển tiền thật | Kế toán, Học viên | NOT RUN | Không thử giao dịch ngân hàng thật theo yêu cầu; tài khoản SePay đang có vấn đề. QR/webhook production phải được nghiệm thu riêng. |

## Phạm vi và dữ liệu kiểm thử

Lần Maven QA gần nhất dùng helper tạo bản clone từ MySQL local vào schema red_english_rehearsal_* và tài khoản DB tạm chỉ có quyền trên schema đó. DemonstrationMySqlTest thực thi, không bị skip. Bài test bao gồm tạo tài khoản, khôi phục mật khẩu, thanh toán demo, hủy/hoàn tiền, bảo lưu ba mức đối trừ, đổi lớp, thông báo, phân quyền, điểm, hoàn thành và chứng chỉ. Không dùng DB Railway.

Hai ảnh docs/acceptance-artifacts/certificate-pdf-render.png và receipt-pdf-render.png được giữ ngoài commit do chứa dữ liệu liên hệ/tài chính QA. Không xóa file. Bằng chứng màn hình nhập mật khẩu tạm được xem trong Edge InPrivate; số điện thoại hiển thị đúng trên cùng màn hình. Trình duyệt InPrivate và Vite QA đã đóng sau khi kiểm tra.

## Migration và schema

Release manifest liệt kê 19 migration mới từ 39 đến 56. SHA-256 của cả 19 file khớp manifest. File 38-placement-audit.sql là migration lịch sử đã có, không thuộc 19 file release trong manifest. Hai file số 49 đều có mặt; giữ nguyên thứ tự:

39 → 40 → 41 → 42 → 43 → 44 → 45 → 46 → 47 → 48 → 49-deferred-course-order → 49-short-order-codes → 50 → 51 → 52 → 53 → 54 → 55 → 56.

Manifest ghi productionApplied=false; đây là dữ liệu trong file, không phải kiểm tra trực tiếp trạng thái Railway. Trước production phải đọc migration markers/schema live, lập danh sách migration còn thiếu, tạo backup mới và xác nhận restore. Một số DDL tự commit hoặc không idempotent; không chạy lặp toàn bộ danh sách. Rehearsal/backup cũ không thay backup mới ngay trước deploy.

## Cấu hình Railway cần giữ hoặc xác minh khi được duyệt

- Dùng đúng một website, service ứng dụng và MySQL Railway hiện có.
- Giữ SPRING_PROFILES_ACTIVE=production, PORT do Railway cấp, DB_HOST/DB_PORT/DB_NAME/DB_SSL/DB_USER/DB_PASSWORD và các thông tin kết nối hiện hữu.
- Giữ khóa SePay hiện tại; không in, đổi hoặc thử giao dịch thật. CHECKOUT_SELF_CONFIRM phải giữ false.
- Email thật cần BREVO_API_KEY, BREVO_SENDER_EMAIL và PUBLIC_BASE_URL HTTPS hợp lệ. Chỉ thêm/sửa biến sau phê duyệt; hiện không có cấu hình Brevo local.
- Báo cáo đọc Railway ngày 10/12 cho biết APP_DEMONSTRATION_ENABLED chưa bật và SEPAY_DEMO=false. Để trình diễn thanh toán giả lập/chuyển giai đoạn trên bản mới cần duyệt bật APP_DEMONSTRATION_ENABLED và SEPAY_DEMO sau khi backend mới đã chạy; không bật trên bản cũ. Trạng thái live hiện tại chưa được xác minh lại.
- Root railway.toml vẫn có trong repo. Dockerfile dùng Node 24, Maven với Temurin 21 và runtime Temurin 21; ứng dụng bind 0.0.0.0 và nhận PORT. Chưa chạy Docker Build.
- Railway CLI không có trong shell hiện tại; kiểm tra Auto Deploy trên Dashboard chưa hoàn tất. Nhánh local hiện là feature/registration-room-accounting; báo cáo 10/12 ghi branch GitHub/deploy là main. Không push hoặc kích hoạt deploy trong lượt này.

## Kế hoạch triển khai có kiểm soát — chưa thực hiện

1. Sau khi được duyệt riêng, xác nhận đúng project, service, MySQL, branch, domain và trạng thái Auto Deploy trên Railway Dashboard. Kiểm tra cách tránh deploy ngoài lịch khi mã được push.
2. Tạo backup MySQL production mới, lưu checksum ngoài Git, thử restore vào môi trường/schema cô lập rồi so sánh dữ liệu quan trọng.
3. So sánh schema và migration markers live với 19 checksum trong manifest. Chỉ chạy migration còn thiếu, đúng thứ tự, sau phê duyệt rõ ràng.
4. Đưa commit local lên nhánh release theo quy trình được duyệt. Dùng service hiện tại để Railway build Dockerfile; đọc log frontend Node 24, backend Maven/Java 21, runtime Java 21, healthcheck và xác nhận không tạo service/database mới.
5. Smoke test URL hiện tại với cả 5 role. Xác minh email chỉ bằng tài khoản QA được phép; thử chế độ demo trên dataset demo, không tạo giao dịch ngân hàng hoặc tác động dữ liệu thật. Theo dõi log, doanh thu và dữ liệu lớp thật.
6. Nếu deploy lỗi trước migration, rollback ứng dụng về deployment ổn định trước. Rollback DB là thao tác riêng: nếu chưa có giao dịch mới, restore backup đã kiểm chứng trong cửa sổ bảo trì; nếu đã phát sinh ghi mới, đối soát và lập kế hoạch phục hồi riêng, không ghi đè mù.

Config-as-Code của Railway có thời hạn chuyển khỏi railway.toml/json trước 01/01/2027. Việc chuyển sang .railway/railway.ts và cutover cấu hình là thay đổi riêng, chưa thực hiện. Auto Deploy, cấu hình live và Docker Build phải được xác minh khi có phê duyệt. Tham khảo [Railway Config as Code](https://docs.railway.com/config-as-code), [GitHub Auto Deploy](https://docs.railway.com/deployments/github-autodeploys), [Deployment rollback](https://docs.railway.com/deployments/deployment-actions) và [Backups](https://docs.railway.com/volumes/backups).

Chưa push GitHub, deploy Railway, đổi biến môi trường hoặc chạy migration production.