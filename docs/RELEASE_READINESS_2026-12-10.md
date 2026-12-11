> LƯU Ý: Hồ sơ này là tư liệu lịch sử. Checklist chính thức duy nhất hiện tại là [RED_ENGLISH_FINAL_ACCEPTANCE_2026-12-10.md](RED_ENGLISH_FINAL_ACCEPTANCE_2026-12-10.md). Không dùng trạng thái cũ dưới đây để kết luận nghiệm thu.

# Red English — đối chiếu nghiệp vụ và chuẩn bị bảo vệ

Ngày kiểm tra: 10/12/2026, giờ máy khách UTC+08. Báo cáo không chứa mật khẩu, token, API key hoặc số tài khoản ngân hàng.

## Trạng thái đã xác minh

| Mục | Kết quả thực tế |
|---|---|
| Project / environment | `bubbly-learning` / `production` |
| Service | `english-center`; MySQL và ứng dụng đều Online |
| Website duy nhất | https://english-center-production.up.railway.app/ |
| Repository / branch đang triển khai | `viet-zero/english-center` / `main` |
| Deployment đang chạy | `c3854ddb-7ad4-4e02-9bce-99fcd21ce243`, SUCCESS |
| Commit đang chạy / GitHub main | `f6ca2f8eef73cfdd74dabfe47b4b4e96a282514f` |
| Nhánh local | `feature/registration-room-accounting`, có thay đổi chưa commit |
| Production MySQL | 8.4.13; schema `railway`; 41 bảng tại thời điểm chụp metadata |
| Cấu hình thanh toán production | `SEPAY_DEMO=false`; `CHECKOUT_SELF_CONFIRM=false`; cấu hình SePay có đủ các khóa bắt buộc nhưng chưa chứng minh ngân hàng gửi sự kiện được |
| Kết nối DB production | SSL từ CLI đọc/backup được. Nhóm `DB_*` và `SPRING_DATASOURCE_*` hiện khớp host/port/schema/user/password; không đổi các biến đang hoạt động |
| Local dùng để nghiệm thu | http://localhost:8080; giữ nguyên `red_english_test` trên MySQL local3306; không mở lại 8088 |

Liên kết GitHub/nhánh/deployment đã được CLI xác minh. CLI status/config graph hiện không trả rõ công tắc Auto Deploy. Cần kiểm tra trực tiếp Dashboard → service english-center → Settings → Source → Automatic Deployments trước đợt phát hành; không suy ra công tắc này chỉ từ một deployment thành công. Không bật/tắt công tắc trong đợt kiểm tra này.

## Những logic local đã khác bản trực tuyến — không tính thay đổi bố cục/frontend

| Nghiệp vụ | Bản đang chạy trên Railway | Mã local mới |
|---|---|---|
| Đăng ký khóa | Chưa có schema39 mới | Lưu khóa/ca/nhóm ngày, thanh toán rồi chờ xếp lớp; không yêu cầu tạo lớp trước để nhận đăng ký |
| Ca và nhóm lịch | Chưa có quy tắc mới đồng bộ | Bắt buộc sáng/chiều/tối và một nhóm246/357/cả tuần; backend kiểm tra lại |
| Điều kiện đầu vào | Cấu hình cũ | Theo thang10, TOEIC tổng10–990 bước5, IELTS0–9 bước0,5; lưu thang của điểm học viên, không tự quy đổi điểm cũ |
| Mã lớp / mã ưu đãi / mã đơn | Chưa có sequence mới | Sequence mã lớp; GD tự tăng; mã hiển thị đơn HD tối thiểu3 chữ số, giữ mã đối soát số nội bộ |
| Thi và nhập điểm | Chưa có migration42 | Có `exam_kind` riêng; giảng viên tạo kỳ thi cho lớp mình; phòng phải đủ chỗ và không trùng lịch |
| Quy chế và điểm lịch sử | Quy chế/field cũ | Thang/ngưỡng lưu theo lớp; chỉ xét FINAL cho luồng mới đã thống nhất; không tính thi thử vào điểm cuối khóa; không đổi số điểm hoặc PDF đã cấp |
| Thi thử tự nguyện | Chưa có bảng43 | Theo khóa; đăng ký tự nguyện; không là điều kiện gửi/chốt/hoàn thành; thời hạn đăng ký vẫn được kiểm tra |
| Gửi/chốt/hoàn thành | Chưa có các mốc44 mới | Giảng viên gửi, Đào tạo chốt, rồi hoàn thành; phân biệt lịch học/kỳ thi/đủ điểm/đã chốt/đã hoàn thành |
| Thu tiền mặt | Chưa có bảng47/50 | Đào tạo xác nhận nhận tiền → học viên đã thanh toán; Kế toán xác nhận nhân viên bàn giao cho công ty; không ghi thu hai lần |
| Chuyển khoản thật | Giữ SePay, demo đang tắt | Giữ QR và webhook thật. Bật khả năng demo không đổi QR/reference của đơn thật; webhook thật vẫn xác thực API key |
| Thanh toán giả lập | Chưa bật trên Railway | Dùng cơ chế settle hiện có, chỉ Admin ghi nhận đơn có metadata DEMO; reference/audit riêng, không giả webhook ngân hàng; học viên không tự xác nhận |
| Bảo lưu / học lại | Chưa có schema54 | Giá trị còn lại/hạn dùng, đối trừ khi học lại, hóa đơn phần còn thiếu; không giả lập phát sinh tiền khi chỉ dùng giá trị bảo lưu |
| Chứng nhận | Mẫu và luồng cũ | Kiểm tra kết quả, học phí, hoàn thành và chống trùng; tải/xem PDF, mã nội bộ; không QR hoặc logo theo thiết kế đã duyệt |
| Thông báo | Chưa có app_notification53 | Hộp thư vai trò; thông báo demo gửi đúng dataset, không broadcast công việc demo sang tài khoản thật |
| Test / chuyển giai đoạn | Chưa có chức năng mới | Đồng hồ riêng từng lớp được tạo demo; không tự đạt, không tự sinh điểm, không sửa thời gian hệ điều hành hoặc lớp thật |

Đây là đối chiếu từ commit production đã xác minh và schema production đọc trực tiếp, không suy đoán từ ảnh giao diện. Các tài khoản production chưa được dùng để tạo giao dịch/thay dữ liệu trong quá trình rà soát.

## Chuyển nhanh giai đoạn

- Tận dụng công tắc Test của Admin; trang **Trình diễn đồ án** chọn đúng lớp có metadata demo.
- Sáu mốc: Chưa khai giảng, Bắt đầu, Đang học, Giữa khóa, Kết thúc lịch học, Kết thúc kỳ thi.
- Thời gian lấy từ lịch học/kỳ thi thực sự của lớp, theo Asia/Ho_Chi_Minh. Kết thúc kỳ thi yêu cầu đã có FINAL; không tạo một kỳ thi giả để vượt điều kiện.
- Chỉ chuyển tiến; class revision chống ghi đè giữa hai thao tác. Lớp đã hoàn thành/bị hủy không được đổi thời gian. Muốn làm lại, chuẩn bị dataset mới; không xóa/reset bảng chung.
- Mốc Giữa khóa là tiến độ trình diễn, không khôi phục yêu cầu thi giữa khóa hoặc tỷ lệ30/70.
- Các kiểm tra điểm danh, tạo/sửa/nhập điểm, xếp lớp, học lại, checklist hoàn thành và ngày kết quả/PDF cùng dùng thời gian lớp. Hạn checkout, phiên đăng nhập và nghiệp vụ bảo mật tiếp tục dùng thời gian thật.
- Bỏ cơ chế Test cũ tự tạo điểm tối đa/chứng nhận. Endpoint cũ không còn thực hiện bỏ qua điều kiện.

### Dữ liệu demo

Mỗi bộ có5 tài khoản vai trò riêng,5 khóa/lớp, phòng và lịch riêng. Có lớp chưa khai giảng, lớp đang học, IELTS đã thi có ca đạt/trượt/thiếu điểm/thiếu học phí, lớp có chứng nhận mẫu được tạo qua luồng chốt/hoàn thành bình thường và lớp trống để tự đăng ký/thanh toán/xếp lớp/bảo lưu/học lại.

Metadata dataset/đồng hồ không được gán vào lớp thật có sẵn. Trigger chặn đăng ký trộn học viên demo với lớp/khóa thật. Truy vấn của tài khoản demo được giới hạn trong dataset. Demo không tiêu thụ mã giảm giá thật. Báo cáo thường loại dữ liệu demo; báo cáo tài khoản demo chỉ lấy dataset tương ứng. QR demo không chứa lệnh chuyển tiền ngân hàng thật.

Tài khoản demo ADMIN chỉ điều khiển bộ demo của mình, không được dùng API quản trị tài khoản thật. Không tự động công bố hoặc tạo các tài khoản này trên Railway trước phê duyệt.

```mermaid
erDiagram
    demo_dataset ||--o{ demo_member : owns
    demo_dataset ||--o{ demo_class_clock : scopes
    lop_hoc ||--o| demo_class_clock : has
    demo_class_clock ||--o{ demo_stage_audit : records
    don_thanh_toan ||--o| demo_payment_audit : simulated_by_admin
```

`demo_member` là registry metadata cho các entity hiện có; không tạo lại bảng lớp/học viên/hóa đơn. `class_business_time` và4 view báo cáo là view, không là bảng nghiệp vụ trùng lặp.

## Backup, restore và migration

Backup mới đọc từ production bằng mysqldump qua SSL, hoàn thành10/12/2026: **75.076 byte**; SHA256:

`E555E06EBBF0087C03E48F2D40D27B7D34E22F1614CC20B455CEE437719A166F`

Backup chứa dữ liệu riêng tư, giữ ngoài Git/repository. File trạng thái/checksum được lưu cùng backup tại workspace công cụ; không đưa dump lên GitHub.

Đã restore vào MySQL local33318, schema riêng `red_english_rehearsal_20261210193854` để chạy integration. Đã restore và diễn tập lại lần cuối trên schema mới `red_english_rehearsal_20261210201332` lúc 20:13 ngày 10/12/2026, sau đó đối chiếu dữ liệu bảo vệ. Thứ tự migration:

1. 39-course-level-enrollment-schedule.sql
2. 40-class-code-sequence.sql
3. 41-generated-discount-codes.sql
4. 42-class-assessments.sql
5. 43-course-mock-exams.sql
6. 44-grade-review.sql
7. 45-course-grading-defaults.sql
8. 46-class-weights.sql
9. 47-cash-handover.sql
10. 48-final-only.sql
11. 49-deferred-course-order.sql
12. 49-short-order-codes.sql
13. 50-cash-handover-batches.sql
14. 51-completion-test-mode.sql
15. 52-coupon-display-name.sql
16. 53-portal-notifications.sql
17. 54-course-retention-credit.sql
18. 55-entrance-score-scales.sql
19. 56-demo-business-time.sql

Hai migration49 là hai file khác nhau, đều cần chạy. Production hiện thiếu các thay đổi39 trở đi. Không import database local đè lên Railway. MySQL DDL tự commit; nếu dừng giữa chừng phải đối chiếu marker/schema trước khi tiếp tục, không chạy lại mù toàn bộ danh sách.

Đối chiếu trước/sau rehearsal: giá trị điểm, điểm đầu vào, giao dịch tài chính, tổng tiền/trạng thái hóa đơn, byte PDF chứng nhận và ngày bắt đầu/kết thúc các lớp gốc giữ nguyên. Bản sao đầu dùng chạy integration test; bản restore mới được giữ riêng để xác minh lại migration không làm đổi dữ liệu bảo vệ. Production không bị sửa.

## API bổ sung

| Quyền | API | Mục đích |
|---|---|---|
| Admin | GET /api/admin/demo | Lớp demo và đơn giả lập đang chờ |
| Admin thật | POST /api/admin/demo/datasets | Chuẩn bị dataset mới và tài khoản; trả mật khẩu demo một lần |
| Admin đúng dataset | PUT /api/admin/demo/classes/{id}/stage | `{stage, revision}`; kiểm tra Test, phạm vi và mốc có thật |
| Admin đúng dataset | POST /api/admin/demo/orders/{code}/pay | Ghi nhận giả lập qua settle có sẵn, audit và reference ổn định |
| Admin | GET/PUT /api/admin/completion-test-mode | Công tắc điều khiển; không bỏ validation nghiệp vụ |

Production chỉ cung cấp điều khiển sau khi bật có chủ đích `APP_DEMONSTRATION_ENABLED`. Để dùng thanh toán demo cần `SEPAY_DEMO=true` sau khi backend mới đã hoạt động. Giữ `CHECKOUT_SELF_CONFIRM=false`. Không đổi khóa/ngân hàng/tài khoản nhận hiện có. Trên backend mới, đơn thật tiếp tục lấy QR thật ngay cả khi khả năng demo được bật.

## Kiểm thử và giới hạn

- Production chỉ kiểm tra HTTP, CLI deployment/config, metadata và backup đọc. Chưa tạo đơn, ghi tiền, thử webhook hoặc tạo dữ liệu demo trên Railway.
- Frontend: 23/23 test đạt, production build đạt. Backend production-web build đạt; 61/61 test chạy đạt, 0 lỗi và 0 bỏ qua, gồm cả hai bài MySQL về phòng và bàn giao tiền. Credential kiểm thử chỉ trỏ MySQL bản sao local. Không dùng database production để chạy test.
- Integration trên bản restore local:5vai trò;6 mốc; chặn lớp thật, điểm danh sớm, nhập điểm trước thi, thiếu FINAL/điểm, chốt sai thứ tự, trượt/thiếu tiền/cấp trùng; TOEIC650, IELTS7.0; PDF; đăng ký/thanh toán idempotent/xếp lớp; bảo lưu/học lại; thu tiền mặt và bàn giao chỉ thu một lần; báo cáo thật không tăng do demo.
- Docker CLI không có trong môi trường kiểm tra. Chưa chạy `docker build`; đã kiểm tra Dockerfile Node24/MavenJava21/JRE21, gói React trong JAR và resource web/index.html. Mã được biên dịch targetJava21 bằng JDK local hiện có.
- Tài khoản SePay thật đang lỗi theo thông tin chủ dự án; không tuyên bố đã nghiệm thu chuyển khoản ngân hàng thật. CLI xác minh cấu hình hiện có, không thay cấu hình tài khoản ngân hàng.
- Không tuyên bố mọi đường đi/thiết bị/đồng thời của cả website đã được chứng minh chỉ bằng một kịch bản trình diễn; ưu tiên nghiệm thu tiếp các thao tác thực tế của chủ dự án trên8080.

## Cảnh báo cấu hình Railway ngày01/01/2027

Tài liệu Railway hiện hành xác nhận `railway.toml`/`railway.json` dừng được đọc từ01/01/2027. File hiện tại chỉ đặt DOCKERFILE và healthcheck `/` timeout180; không cần thay Dockerfile hay tạo service mới.

Đã chạy **dry run** `railway config migrate --variables=unmanaged --show`, giữ serviceenglish-center, sourcemain, Dockerfile, healthcheck và vùng/replica hiện có. Đã đọc graph bằng `config pull --variables=unmanaged --json`; không áp dụng hoặc ghi file IaC active. CLI status không thấy Config File path được gán tường minh nhưng dry run phát hiện rootrailway.toml: trường hợp auto-detect này vẫn phải xử lý theo hướng dẫn Railway, không coi là đã chuyển xong.

Phương án sau duyệt:

1. Lưu snapshot cấu hình, chọn đúng project/environment; sinh `.railway/railway.ts` bằng migrate với `--variables=unmanaged`, pin projectID. Không inline secret.
2. Review phạm vi service ứng dụng; MySQL và volume hiện có phải giữ nguyên. Không dùng lệnh init project/add service.
3. Xin duyệt riêng bước cutover Config File path và plan; `config migrate --apply` chỉ sinh file, còn `migrate cutover` thay cấu hình remote nên **chưa chạy**.
4. Sau cutover đã duyệt, yêu cầu plan không tạo/xóa service, volume, domain hoặc biến môi trường. Dừng nếu plan khác phạm vi mong đợi.
5. Chỉ apply/push/xóa rootrailway.toml sau khi plan được duyệt và xác minh Dockerfile/healthcheck tương đương. Có `migrate undo` để khôi phục path, không phải rollback database.

Tham khảo: https://docs.railway.com/infrastructure-as-code#migrating-from-config-as-code và https://docs.railway.com/cli/config .

## Thứ tự triển khai sau nghiệm thu/phê duyệt

1. Chốt bản source/commit dự kiến, checksum artifact và migration; kiểm tra Auto Deploy trực tiếp; chỉ thay công tắc khi được duyệt.
2. Bảo trì/ngừng nhận ghi theo lịch thống nhất, backup production mới và giữ artifact/commit cũ. Backup trong báo cáo là bằng chứng rehearsal, không thay backup ngay trước triển khai.
3. Chạy đúng migration còn thiếu trên schemaRailway đã xác nhận; đối chiếu snapshot điểm/giao dịch/PDF và schema trước khi phát hành.
4. Deploy backend/frontend mới trên service và domain hiện có, ban đầu giữ demo tắt. Kiểm tra đăng nhập/quyền/đơn thật/dữ liệu lịch sử.
5. Sau khi xác minh đang chạy backend mới, mới bật `APP_DEMONSTRATION_ENABLED` và khả năng `SEPAY_DEMO` theo phê duyệt. Không bật `SEPAY_DEMO` trên phiên bản backend cũ vì cờ cũ áp dụng toàn cục.
6. Admin tạo dataset bảo vệ bằng chức năng mới trên cùngwebsite, ghi lại tài khoản demo riêng, thử luồng hoàn chỉnh. Không chép datasetlocalhost vào bảng thật production.
7. Theo dõi lỗi, SQL, doanh thu thật và lớp thật; chỉ mở ghi/bật Auto Deploy lại theo quyết định đã duyệt.

### Rollback

- Ưu tiên sửa tiến nếu đã có giao dịch thật sau phát hành. Không import backup cũ đè lên các phát sinh mới.
- Trước rollback code cũ: tắt khả năng demo, khóa tài khoản demo vì code cũ không có bộ lọc scope và không hiểu đồng hồ/thang mới. Không để phiên bản cũ phục vụ báo cáo tài chính có dữ liệu demo chưa được tách.
- Schema thay đổi theoDDLkhông rollback bằng rollbackGit. Nếu chưa có ghi mới, phục hồi bằng đúng snapshot production trước đợt triển khai trong cửa sổ bảo trì; nếu đã có ghi mới phải đối soát và lập kế hoạch phục hồi riêng được chủ dự án duyệt.
- Không hạ cột điểm về0–10 khi đã có điểm quốc tế; không dựng lại chứng nhận lịch sử. Không xóa volumeMySQL hoặc tạo lại project.

**Chưa pushGitHub, chưa deploy, chưa đổi biến môi trường production và chưa chạy migration production.**

## Biên bản bàn giao localhost:8080

- Java PID 2180 phục vụ duy nhất 127.0.0.1:8080, HTTP 200; không còn listener 8088 tại lượt kiểm tra cuối. Người dùng đã xác nhận cửa sổ cập nhật SUCCESS.
- SHA256 backend đang chạy: `AE71A877977DD20310DAA81699B26B041EA242819B8FCB5DEC6A2D3D29843373`. Frontend đọc từ `frontend/dist` hiện tại; đã rebuild sau sửa trạng thái lịch thi phía học viên để dùng đồng hồ lớp demo, không cần khởi động lại database/server.
- Playwright trên Edge đã đăng nhập 5 vai trò; tạo FINAL từ danh sách phòng đã lọc, chuyển giai đoạn, nhập/lưu điểm, mở trang chốt kết quả và báo cáo kế toán; đã thao tác gửi → chốt → hoàn thành → cấp giấy và mở/tải PDF bằng phiên học viên. Mỗi giấy đã cấp được đối chiếu lại với trạng thái đạt và đủ học phí; nút cấp trùng bị khóa. Kiểm tra điểm âm bị từ chối. Đã kiểm tra giao diện trình diễn desktop, dark mode và mobile 390 px không tràn ngang.
- Bộ bàn giao **CEA319**, gồm `DEMO-CEA319-1` đến `DEMO-CEA319-5`. Lớp 1 đã hoàn thành qua trình duyệt với 3 người đạt có giấy và 1 người trượt/còn học phí không có giấy; lớp 2 TOEIC đang bắt đầu; lớp 3 IELTS đã thi có đủ ca đạt/trượt/thiếu điểm/thiếu tiền; lớp 4 có chứng nhận; lớp 5 trống để thử đăng ký đến hoàn thành.
- Hướng dẫn thao tác: [LOCAL_DEMO_ACCEPTANCE_8080.md](LOCAL_DEMO_ACCEPTANCE_8080.md). Tài khoản và mật khẩu test được lưu riêng ngoài repository; báo cáo này không chứa credential.
- Lượt CLI cuối xác nhận deployment vẫn `c3854ddb-7ad4-4e02-9bce-99fcd21ce243`, SUCCESS; `SEPAY_DEMO=false`, `CHECKOUT_SELF_CONFIRM=false`, chưa đặt `APP_DEMONSTRATION_ENABLED`. Không có thay đổi production.
- 19 checksum trong manifest khớp source migration cuối. Các file chứa backup, biến Railway hoặc tài khoản demo không nằm trong repository.

### Phần còn cần nghiệm thu hoặc xác minh

- Chủ dự án thao tác thực tế trên 8080 theo hướng dẫn; coverage tự động không thay thế nghiệm thu toàn bộ giao diện và mọi nhánh đồng thời.
- Kiểm tra công tắc Auto Deploy trên Dashboard; CLI đã xác minh source/repository/branch nhưng không trả rõ công tắc này.
- Chưa chạy Docker build trên máy có Docker; chưa kiểm thử chuyển tiền ngân hàng thật hoặc demo trên Railway vì chưa được duyệt phát hành và tài khoản SePay đang lỗi.
- Tài khoản demo có phạm vi quản trị thu hẹp; tạo dataset mới bằng QA Admin thật. Việc tạo/sửa cấu hình trường hoặc tổ chức thi thử bằng tài khoản nhân viên demo chưa nằm trong kịch bản trình diễn hiện tại; thi thử vẫn tự nguyện, không là điều kiện của FINAL.

Ảnh và hướng dẫn tài khoản nằm tại workspace local-test-current. Đã giữ nguyên hiện trạng production để chờ nghiệm thu; chưa xin triển khai hoặc thay cấu hình khi bản local chưa được chủ dự án duyệt.
