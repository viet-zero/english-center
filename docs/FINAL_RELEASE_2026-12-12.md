# Final release gate — 2026-12-12

Trạng thái: **chưa đủ điều kiện triển khai**. Người dùng đã cho phép commit/push/deploy khi mọi gate bắt buộc đạt; không cần xin lại quyền triển khai. Không được hiểu các kết quả cũ là PASS cho mã thay đổi sau đó.

## Bằng chứng và việc còn thiếu

| Hạng mục | Kết quả hiện tại |
|---|---|
| Branch | `refactor/simplify-red-english` |
| HEAD trước commit refactor | `984183398689858f7c6e18070a6ef890589f7706` |
| So với origin/main sau fetch | 0 commit thiếu, 2 commit local thêm; refactor còn trong working tree |
| Frontend | 23 tests PASS, 0 skipped; production build PASS trong lượt phát hành này |
| Backend | Maven clean verify 11:31:06 PASS: 63 tests, 0 failures/errors/skipped, clone `red_english_rehearsal_20261212112946502` |
| Script PowerShell QA | Parser PASS sau sửa; chỉ dừng PID khớp metadata schema webqa, URL loopback và đúng đường dẫn JAR |
| Schema gần nhất đã chứng minh | Clone sạch `red_english_refactor_20261212112946502`: 47 BASE TABLE, 5 VIEW; installer `red_english_install_20261212112946502`: 90 FK không orphan; installer/migrated column và FK signatures giống nhau theo kết quả QA 11:31 |
| M57 trên production mới nhất | Chưa diễn tập; bắt buộc backup/restore mới trước khi triển khai |
| Vai trò trên browser | Có bằng chứng học viên; các vai trò còn lại chưa hoàn tất trên bản refactor |
| Khôi phục mật khẩu | Gửi yêu cầu local trả thông báo chung, số điện thoại hiển thị ở màn hình mật khẩu tạm sau bước nhập số; chưa hoàn thành đổi mật khẩu/đăng nhập lại trên browser |
| Tư vấn | Không có role riêng trong source; không đánh dấu PASS và không tự thêm role ngoài nghiệp vụ đã thống nhất |
| UC_29 | Chưa tìm thấy chức năng nhật ký hệ thống chung; audit chuyên biệt không đủ bằng chứng nghiệm thu UC_29 |
| Docker | Chưa build thực tế; kiểm tra trong Railway deployment có kiểm soát |
| ERD core22 | Có Mermaid/PNG/SVG; ảnh hiện còn thuộc tính và đường nối chưa đáp ứng bản chỉ tên + Crow's Foot, cần hoàn thiện |

## Railway kiểm tra chỉ đọc

Project `bubbly-learning`, environment `production`, services `english-center` và `MySQL` đều SUCCESS. App online vẫn là `f6ca2f8eef73cfdd74dabfe47b4b4e96a282514f`, branch `main`, repo `viet-zero/english-center`. MySQL volume READY, mount `/var/lib/mysql`. Không thay đổi volume.

`PUBLIC_BASE_URL` có HTTPS, đúng host, không user info/query/fragment. Brevo API key/sender tồn tại, chưa chứng minh gửi thư thật. `CHECKOUT_SELF_CONFIRM=false`; SePay chưa ở demo mode; chưa có cấu hình bật demonstration. Không đưa giá trị secret vào báo cáo.

Dockerfile dùng Node 24, Maven/JDK 21 và runtime Java 21; production dùng `PORT`, Hibernate `validate`, cookie secure/httpOnly/SameSite lax. Auto Deploy phải kiểm tra riêng; branch main không tự chứng minh trạng thái bật/tắt Auto Deploy.

## Thứ tự phát hành khi đủ gate

1. Hoàn tất QA local và bằng chứng browser; xử lý các mục chưa đạt phía trên.
2. Tạo backup mới ngoài repo, SHA-256; restore local cô lập và diễn tập đúng các migration còn thiếu, gồm M57. Xác minh 5 VIEW, FK, số hàng và tổng tài chính.
3. Xác nhận Auto Deploy; chuẩn bị tạm ngừng ghi và dừng app cũ trước M57 vì schema đổi không tương thích app cũ. Không để app cũ ghi sau đổi tên bảng.
4. Rà secret/file backup, commit refactor local; tích hợp main không force push, chỉ push khi kiểm soát được việc auto deploy.
5. Trong cửa sổ bảo trì: backup lại sau ngừng ghi; migration theo manifest đã diễn tập; deploy đúng commit; kiểm tra Docker logs/startup/health/HTTPS.
6. Tạo demo qua chức năng được cấp quyền, chỉ dùng dữ liệu demo; xác minh thanh toán mô phỏng không mở cho người dùng thường. Nghiệm thu online và email bằng địa chỉ QA được phép.

Rollback app và database là hai quyết định riêng. M57 không cho phép đơn giản chạy app cũ lên schema mới. Nếu chưa có ghi mới, phục hồi backup có kiểm chứng trong cửa sổ bảo trì; nếu đã có ghi mới, giữ nguyên bằng chứng, ngừng ghi và đối chiếu giao dịch trước mọi restore. Không restore đè hoặc xóa volume tự động.

Tài liệu manual cũ có nhắc học phần chỉ là mô tả lịch sử trước M57; không dùng để nghiệm thu schema mới. Từ điển/schema thực tế ở `database/docs/refactored/` là cơ sở cập nhật tài liệu cuối.

## Cập nhật QA browser và backup 11:41

- Admin QA: bật Test, chuẩn bị dataset demo local, tua tới kết thúc lịch học thành công; tua kết thúc kỳ thi bị chặn đúng vì lớp chưa có kỳ thi cuối khóa.
- Đào tạo demo: đăng nhập, danh mục khóa/lớp trực tiếp, sĩ số 4/20, danh sách yêu cầu và badge công việc đã đọc được trên browser.
- Kế toán demo: đăng nhập, giao diện hoàn tiền/bảo lưu, tab và empty state hoạt động. Phát hiện GET cash-handover chưa scope theo dataset, làm lộ 2 phiếu cũ ngoài bộ demo. Đã áp dụng DemoScopeService.scopeRead cho danh sách Đào tạo và Kế toán, bổ sung assertion MySQL tài khoản demo không nhìn thấy phiếu ngoài dataset. Cần QA/retest JAR mới cho thay đổi này.
- Giảng viên demo: đăng nhập, lớp giảng dạy, tổng quan tiến độ 6/6 và biểu mẫu tạo kỳ thi/phòng trống hoạt động. Lưu kỳ thi bị gián đoạn bởi server dừng để chạy QA; không đánh dấu tạo kỳ thi PASS.
- Backup đầy đủ mới: `railway-complete-20261212-113817.sql`, ngoài repo trong `local-test-current/private-production-backups/`. 75.124 byte, 41 CREATE TABLE, 25 INSERT statements, có marker kết thúc dump, exit 0. SHA-256 `05323BC5717EFA968CDFBD0564411B792968245365B3F5998124CB90D50A5A57`.
- Nguyên nhân chẩn đoán ban đầu sai: dump đọc chậm qua proxy; file result được buffer. Lượt verbose hoàn tất, không có bằng chứng lỗi MySQL/server. Không kết luận backup treo chỉ từ file 0 byte. Script backup đã thêm verbose, events và column-statistics=0.
- Script diễn tập bản mới ngoài repo: `Rehearse-Final-Backup-M57.ps1`; kiểm tra hash, restore local, M39–M56 rồi gọi M57 QA với SourceDatabase là schema vừa restore. Chờ nhập mật khẩu local để chạy. Backup chưa được đánh dấu restore PASS.

## Đối chiếu sau khởi động QA 11:44

Test cách ly cash-handover đã biên dịch 11:40:26 và PASS 11:40:38, sau sửa source 11:38:42. Tổng Surefire 63 tests, 0 failures/errors/skipped. Bản JAR mới đã được launcher mở tại 8080 với schema `red_english_webqa_20261212114404779`; cần đăng nhập lại vì clone mới không giữ bộ demo/phiên cũ.

Chưa có bằng chứng diễn tập backup mới: metadata hiện lưu source `red_english_railway_restore_20261211134853`, generated 11:41:10, không phải restore của backup kết thúc 11:41:00. Đang yêu cầu đối chiếu phần log cuối script mới; không kết luận FAIL hoặc PASS trước khi có log.

## Diễn tập backup production mới đã xác minh

Log người dùng gửi và metadata schema khớp: nguồn `red_english_railway_restore_20261212114619`, đích M57 `red_english_refactor_20261212114623260`, test clone `red_english_rehearsal_20261212114623260`. Maven BUILD SUCCESS 11:48:26, 63 tests không fail/error/skip. 47 BASE TABLE, 5 VIEW query được; installer khớp cột/FK, 90 FK không orphan. Các tổng tài chính và số bản ghi quan trọng qua kiểm tra bảo toàn. Kết quả này thay thế trạng thái chờ diễn tập ở các mục trước.

Manifest phát hành đã bổ sung checksum M57 sau 19 migration M39–M56 (hai migration mang số 49); tổng cộng 20 file theo đúng thứ tự. `productionApplied=false` vẫn giữ nguyên. Backup SHA-256 hiện trỏ bản mới 12/12 đã restore/diễn tập.

Server QA đã bị script diễn tập dừng để clean/build. Browser tại 8080 hiện connection refused, chưa thể retest bản sửa trên UI cho đến khi launcher được mở lại. Không đánh dấu browser retest PASS dựa trên DOM còn lưu.

## Browser retest trên JAR sau bản sửa — dataset D8B885

- Kế toán demo đăng nhập: không còn dòng 2 phiếu tiền mặt cũ ngoài dataset; danh sách chỉ còn dữ liệu tài chính demo của tài khoản.
- Giảng viên demo tạo FINAL cho lớp D8B885-1 ngày 25/01/2027 11:45–12:45, phòng 20 chỗ; web trả “Đã tạo lịch thi”.
- Admin demo chuyển đúng lớp tới EXAMS_ENDED, business time 12:46; Giảng viên nhập 4 điểm (8, 8, 4, 8), lưu từng hàng và gửi Đào tạo thành công.
- Đào tạo chốt điểm, xác nhận hoàn thành lớp, cấp giấy cho hai học viên đủ điều kiện. Học viên còn học phí không được cấp; học viên điểm 4/10 không được cấp.
- Student dashboard hiển thị đúng 4 khóa và nạp thông báo. Đánh dấu tất cả đã đọc cập nhật badge 5 → 0 ngay, không reload.
- Học viên thấy CC6 GENERAL_10 điểm 8/10, ngày 25/01/2027 và CC4 có sẵn; các liên kết preview/PDF hiển thị.
- Browser đang ở viewport mobile khoảng 319px; bảng có vùng cuộn riêng. Chưa ghi nhận nghiệm thu desktop, chưa tuyên bố tải PDF đạt ở ca này.
- Không có thay đổi mã nghiệp vụ sau lần backend 63/63 gần nhất; các thao tác trên đều thực hiện trong clone QA local.

## Kết quả retest UI cuối — D8B885

Đã xác minh bản sửa trên JAR mới: Kế toán demo không thấy phiếu tiền mặt cũ ngoài dataset. Chuỗi FINAL → EXAMS_ENDED → 4 điểm → giảng viên gửi → Đào tạo chốt → hoàn thành → cấp giấy chạy thành công. CC6 xuất hiện ở tài khoản học viên, 8/10, ngày business time 25/01/2027. Hai học viên được cấp, học viên 4/10 và học viên còn thiếu học phí bị loại đúng. Dashboard student có 4 khóa. Đọc toàn bộ thông báo cập nhật badge 5 về 0 ngay không reload. Kiểm tra viewport DOM desktop 1366×900: document scrollWidth=1366, không tràn ngang toàn trang; screenshot native bị giới hạn theo pane IAB nên chưa có ảnh desktop đầy đủ để lưu làm minh chứng.

Chưa đóng gate: khôi phục mật khẩu trọn luồng với bước người dùng tự nhập mật khẩu mới; gửi Brevo thật tới QA email được phép; PDF download trực quan; các ca tài chính và học vụ còn thiếu bằng chứng UI; ERD chỉ tên + Crow's Foot xuất ảnh; quyết định phạm vi Tư vấn/UC_29. Các test tự động cũ vẫn có giá trị nhưng không thay thế bằng chứng UI chưa thực hiện. Không push/deploy khi các gate bắt buộc chưa đạt.

## Quyết định phạm vi và tài liệu cuối

Người dùng chốt giữ 5 vai trò, chưa bổ sung Tư vấn/UC_29. Hai mục này không phải blocker bản phát hành này. Người dùng yêu cầu bỏ kiểm thử lại email thật/luồng email không đổi; giữ cấu hình hiện có, không báo Brevo live PASS mới.

ERD tổng quan 22 thực thể chỉ tên/Crow’s Foot đã xuất Mermaid/SVG/PNG (4800 px) và kiểm tra ảnh thực tế. Cardinality lấy theo nullable và unique index của FK; không dùng đề xuất chưa triển khai. `erd-overview.*` đồng bộ với `erd-core22.*`.

PDF UI: nhấn Tải PDF không trả download event trong browser tool; mở chính URL PDF bị net::ERR_BLOCKED_BY_CLIENT. Đây là hạn chế công cụ chưa chứng minh lỗi backend; không truy xuất qua kênh khác để vượt chặn và không đánh dấu browser download PASS.

## Chốt commit local theo yêu cầu mới nhất

Người dùng yêu cầu chốt commit local sau kiểm tra; commit là bản mã để rà soát/phát hành, không phải bằng chứng đã deploy. Chỉ giữ 5 vai trò; Tư vấn và UC_29 ngoài phạm vi. Email không thay đổi và được người dùng miễn kiểm thử lại.

Bản sửa cuối: StudentRequestsWorkspace khóa nút gửi khi lý do trống hoặc chỉ khoảng trắng, reset lý do khi đổi loại và sau gửi. Frontend chạy lại 23/23 và build PASS. UI Vite trên backend QA xác nhận các empty state, một loại được chọn, khóa nút và không có lỗi console. Không thay đổi backend/schema sau lần Maven 63/63 gần nhất.

PDF: controller trả Content-Type application/pdf và Content-Disposition attachment hoặc inline; integration test đã assert HTTP 200, dữ liệu bắt đầu %PDF, trong lần 63/63 vừa qua. Lượt browser download bị công cụ chặn (ERR_BLOCKED_BY_CLIENT), không kết luận là lỗi ứng dụng và không đổi nghiệp vụ PDF để né cơ chế chặn. Cần smoke test download bằng trình duyệt người dùng/online khi triển khai.

Bảo lưu trên UI: gửi HOLD thành công, pending tăng 0→1, mã YC-9055CB5B; đăng ký bị loại khỏi eligibility ngay để không gửi trùng. UI Đổi lớp và Học trở lại hiển thị đúng không đủ điều kiện khi không có lớp/khoản bảo lưu phù hợp. Các nhánh duyệt tài chính/học trở lại cùng/khác học phí có bằng chứng integration MySQL (DemonstrationMySqlTest), chưa được coi là đầy đủ bằng chứng browser cuối cho mọi nhánh.

Trạng thái production chưa đổi: chưa push/deploy/migrate. Docker Build thực tế và smoke online thực hiện trong đợt Railway có kiểm soát sau khi đóng các gate production còn lại. Không tuyên bố toàn bộ UI đã nghiệm thu nếu chỉ có bằng chứng integration.

## Nghiệm thu tài chính UI bổ sung — dataset 4ECE99

- Học viên tạo đơn COUNTER HD93 100.000đ, chọn ca sáng T3-T5-T7. Đào tạo thấy đúng 1 khoản, xác nhận thu và chuyển Kế toán. Kế toán thấy dòng gọn 1 phiếu/100.000đ, mở chi tiết và xác nhận; dòng chờ biến mất, tổng thu trước/sau xác nhận vẫn 1.100.000đ, không cộng lần hai.
- Học viên gửi CANCEL cho đăng ký HD93 chờ xếp lớp và HOLD cho GENERAL_10. Đào tạo duyệt riêng hai yêu cầu. Kế toán thấy Chờ hoàn 100.000đ/1 yêu cầu và số dư bảo lưu 100.000đ/1 khoản.
- Tạo phiếu chi chỉ mở dialog, chưa đánh dấu hoàn. Sau chọn xác nhận và đồng ý confirm trên dữ liệu DEMO, hàng chờ 0, đã hoàn 100.000đ/1. Không có giao dịch ngân hàng thật.
- Học viên chọn khoản bảo lưu còn hiệu lực tới 12/06/2027, đăng ký lại khóa thanh toán sau hoàn tiền. UI tính 100.000đ học phí, đối trừ 100.000đ, đóng thêm 0. Đào tạo chọn lớp 4ECE99-5 còn20 chỗ và duyệt. Sổ kế toán ghi đúng 1 đối trừ 100.000đ, số dư về0, đủ học phí.
- Hai nhánh học phí cao/thấp hơn số dư có bằng chứng MySQL integration trong lần63/63, chưa tuyên bố thêm bằng chứng browser cho hai nhánh đó. Không lặp các test đã có bằng chứng hợp lệ.

Không sửa mã nghiệp vụ trong lượt UI này. Trước push nhánh release phải xác minh service Railway chỉ theo main; push nhánh refactor không tương đương triển khai production. Migration/app deployment vẫn phải thực hiện theo cửa sổ bảo trì và backup mới.

## Online acceptance and demo UI correction — 2026-12-12

Production QA used only synthetic dataset C1AFE2. All five roles logged in successfully. Student checkout rejected overlapping study days. Admin recorded a mock payment of 100,000 VND; student payment history shows PAID and the order left the pending list. Closing an unpaid QR intentionally cancels it: keep the student QR open and use a separate authenticated Admin browser profile when demonstrating.

Teacher saved attendance, created a final exam, saved four scores (8, 8, 4, 8) and submitted results. Admin moved the class clock to EXAMS_END. Training finalized grades, completed the class and issued two eligible certificates. Low-score and unpaid students were excluded. Student saw CC6 at 8/10 and read-all cleared the bell immediately. Student navigation to the Admin demonstration URL showed the student portal, with no Admin controls.

Accountant demo portal and refund/retention/offset empty states loaded successfully and showed only dataset records. Full refund/retention/cash workflows retain earlier local acceptance evidence; they are not newly claimed as end-to-end online tests here. New paid registration remains unassigned because requested Tue/Thu/Sat does not match the existing Mon/Wed/Fri demo class; UI correctly offers creating a suitable class.

Read-only production totals after QA: report_giao_dich = 5 real transactions / 18,000 VND; report_hoan_tien = 0 / 0 VND. Demo payment did not inflate real revenue.

Small frontend correction: broadcast server-confirmed Test state to sidebar and demonstration page; correct stale Test confirmation wording; show a disabled “Chờ Admin ghi nhận” action for mock QR instead of sending a bank-transfer report for a QR without bank payment code. No backend, schema, migration, real-payment or credential changes. Frontend tests 24/24 and production frontend build passed. Prior backend 63/63 remains applicable unchanged. PDF browser download remains unverified because the browser client blocked it; backend PDF tests passed earlier. Email retest was waived by the user.