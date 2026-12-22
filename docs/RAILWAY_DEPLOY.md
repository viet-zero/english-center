> **BẢN LOCAL BỎ DEMO — 2026-12-21:** Chưa triển khai bản này. Đọc
> `NORMAL_OPERATION_2026-12-21.md` trước; các số migration và cấu hình demo ở phần
> lịch sử bên dưới không còn là hướng dẫn cho source mới. Không import SQL cài mới
> vào production hoặc push nhánh Auto Deploy trước khi diễn tập nâng cấp dữ liệu.

# Triển khai English Center trên Railway

> **M57 RELEASE NOTICE — 2026-12-12:** Các đoạn M38/học phần/bài nộp bên dưới mô tả phiên bản cũ. Bản refactor dùng manifest 20 migration M39–M57 (hai file M49), đã diễn tập từ backup mới. Xem `FINAL_RELEASE_2026-12-12.md` cho bằng chứng hiện tại. App cũ không tương thích schema M57: phải ngừng ghi/dừng app cũ trong bảo trì, backup mới, xác minh rồi mới migrate và deploy. Không rollback app cũ lên schema M57; không restore đè nếu đã có giao dịch mới. Không import SQL cài đặt mới vào production.


## Nguyên nhân và kiến trúc

Bản main cũ đóng gói `src/main/resources/static/index.html` làm trang mặc định. Nội dung này có tiêu đề “Tự tin dùng tiếng Anh mỗi ngày”. Maven chưa có bước lấy frontend đã build. Khi chạy local, Vite phục vụ React trên cổng riêng nên không gặp tình trạng này.

Service `english-center` dùng Dockerfile ở gốc repo để chạy `npm ci`, build React rồi đóng gói `frontend/dist` vào thư mục `web/` trong JAR bằng Maven profile `production-web`. Spring Boot chạy profile `production`, phục vụ React, tài nguyên tĩnh và API cùng domain. Các route React theo vai trò được forward về entry point. API và phân quyền Spring Security chạy độc lập với SPA fallback.

## Build và chạy

Trong checkout đã tích hợp mã nghiệp vụ và cấu hình triển khai, với Node 24 và JDK 21 trở lên, chạy trên PowerShell:

```powershell
Push-Location frontend
npm.cmd ci
npm.cmd run build
Pop-Location
.\mvnw.cmd -Pproduction-web -DskipTests package
```

Lệnh chạy trong container là `java -XX:MaxRAMPercentage=50 -jar /app/app.jar`. Spring đọc `PORT` từ Railway. Docker image kích hoạt profile `production`. Trên máy local, tiếp tục dùng `start-demo.cmd` để chạy Vite và backend. Nếu muốn thử đúng JAR production, dùng môi trường test có MySQL tương thích và HTTPS phù hợp với cookie secure.

## Biến môi trường Railway

Đặt các biến ở service `english-center`; giữ bí mật trong Railway Variables.

| Biến | Giá trị |
|---|---|
| `DB_HOST` | `${{MySQL.MYSQLHOST}}`, kiểm tra giá trị trỏ đến `mysql.railway.internal` |
| `DB_PORT` | `${{MySQL.MYSQLPORT}}`, thường là `3306` |
| `DB_NAME` | `${{MySQL.MYSQLDATABASE}}`, dự kiến `railway` |
| `DB_USER`, `DB_PASSWORD` | Tham chiếu `${{MySQL.MYSQLUSER}}`, `${{MySQL.MYSQLPASSWORD}}` |
| `DB_SSL` | `false` cho cấu hình mạng nội bộ hiện tại |
| `PUBLIC_BASE_URL` | `https://english-center-production.up.railway.app/` |
| `BREVO_API_KEY`, `BREVO_SENDER_EMAIL` | API key và địa chỉ người gửi đã xác minh. Source hiện không đọc biến sender name. |
| `SEPAY_WEBHOOK_API_KEY`, `SEPAY_ACCOUNT_NUMBER`, `SEPAY_BANK` | API key webhook, tài khoản nhận và mã ngân hàng. Cần cấu hình trước khi dùng thanh toán online. |
| Cờ demo và CHECKOUT_SELF_CONFIRM cũ | Source mới không đọc các cờ này. Chuyển khoản xác nhận trực tiếp theo quyết định mới; chỉ tiền mặt giữ quy trình thu/xác nhận riêng. AUTH_ALLOW_LOOPBACK_EMAIL vẫn chỉ dành local. |

`PORT` do Railway cấp. `SERVER_ADDRESS=0.0.0.0` đã có trong profile; `SHOW_SQL` không cần vì profile đặt tắt log SQL. `BACKEND_URL` chỉ dành cho Vite dev. Service dùng Dockerfile thì gỡ lệnh build/start cũ của Railpack nếu đang đặt trong dashboard, để ENTRYPOINT của Docker chạy. Xác nhận Root Directory là gốc repo. Giữ healthcheck `/`.

SePay gửi POST trực tiếp tới `https://english-center-production.up.railway.app/api/payments/sepay/webhook` với API Key, không cần relay local. Backend xác minh khóa, tài khoản nhận, mã và số tiền, lưu mã giao dịch để xử lý lặp an toàn. Đơn sai điều kiện cần xử lý qua đối soát. Dùng chức năng gửi thử của nhà cung cấp hoặc môi trường thử trước khi kiểm bằng giao dịch thật.

Email kích hoạt mới có hiệu lực 24 giờ, mã khôi phục mới có hiệu lực 30 phút. Token đã phát trước bản này giữ thời hạn cũ. Có thể rà soát và vô hiệu token tồn đọng bằng quy trình riêng sau khi được duyệt. Nếu Brevo chưa gửi được, kiểm tra cấu hình người gửi, URL HTTPS và trạng thái gửi trong giao diện tài khoản.

## Kiểm tra trước và sau deploy

- Đối chiếu schema MySQL hiện tại với bản source trước khi đổi traffic. Chỉ so sánh cấu trúc, số lượng bảng và số hàng theo bảng, cùng metadata của view, trigger, routine và event. Dùng kết nối quản trị đã cấp quyền, tránh sao chép dữ liệu cá nhân vào log. Hibernate dùng `validate`; Docker không chạy import hoặc migration.
- Rà tài khoản mặc định và quyền truy cập. Đổi mật khẩu MySQL từng xuất hiện trong ảnh bằng quy trình đã duyệt: cập nhật credential service MySQL, kiểm tra tham chiếu ở backend rồi xác minh lại kết nối. Chưa thực hiện đổi mật khẩu ở bản sửa này.
- Ảnh mặc định và 10 ảnh khóa học đóng gói cùng frontend. Mã hiện lưu nội dung bài nộp, dữ liệu hóa đơn, chứng chỉ và liên kết học tập trong MySQL; tài liệu đính kèm kiểu link vẫn phụ thuộc nơi lưu bên ngoài. PDF được tạo từ dữ liệu ứng dụng. Nếu bổ sung upload ghi xuống filesystem, cấu hình volume hoặc object storage trước khi phát hành tính năng đó.
- Kiểm tra trang gốc, tải lại route như `/dao-tao/registrations`, tải logo/CSS/JS/font, và xác minh API quản trị trả 401/403 ở phiên không được cấp quyền. Sau đó đăng nhập bằng tài khoản thử đã được cấp quyền phù hợp để kiểm tra từng vai trò, nghiệp vụ đào tạo, xuất hóa đơn, email và duy trì dữ liệu sau redeploy.
- Theo dõi RAM của cả backend lẫn MySQL trong Metrics. JVM ban đầu giới hạn heap ở 50% giới hạn RAM container. Kiểm tra thời gian phản hồi và đo lại PageSpeed sau khi giao diện thực tế hoạt động.

## Sao lưu và migration

Tạo snapshot tại **MySQL → Backups** trên đúng môi trường Railway. Ghi nhận thời điểm và trạng thái backup. Nếu cần bản sao logic, dùng `mysqldump --single-transaction --no-tablespaces --routines --events --triggers` với kết nối được cấp quyền. Lưu ngoài repo và thử khôi phục vào MySQL cô lập trước khi cập nhật production.

Bộ cài mới duy nhất là `database/english-center.sql`. Không import vào production đang có dữ liệu. Đối chiếu schema thực tế với bộ cài, chuẩn bị thay đổi nâng cấp tối thiểu trên bản sao backup và xin phê duyệt riêng; các số migration cũ chỉ là dấu vết lịch sử. Docker và ứng dụng không tự import SQL.

## Phát hành và quay lui

Sau khi được duyệt, đưa nhánh đã tích hợp lên GitHub và mở PR vào `main`. Chỉ hợp nhất khi đã kiểm tra cấu hình bên Railway, vì hợp nhất có thể kích hoạt tự deploy. Trong build logs, kiểm tra Railway nhận Dockerfile, npm build và đóng gói JAR thành công. Deployment cần qua healthcheck và kiểm tra giao diện public trước khi coi là hoàn tất.

Nếu có lỗi, trong Deployments chọn bản hoạt động trước đó và chọn Rollback. Railway rollback image và biến liên quan của deployment, không khôi phục dữ liệu MySQL. Ứng dụng không chạy migration tự động khi khởi động hoặc rollback.

Tham khảo [Dockerfile](https://docs.railway.com/builds/dockerfiles), [Healthchecks](https://docs.railway.com/deployments/healthchecks) và [Rollback](https://docs.railway.com/deployments/deployment-actions).
