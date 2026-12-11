# Kiểm thử Red English trên localhost:8080

Bản bàn giao ngày 10/12/2026. Mở **http://localhost:8080**. Frontend và backend chạy chung cổng này. Nhấn Ctrl+F5 nếu trình duyệt vẫn giữ giao diện cũ.

## Đăng nhập

Số điện thoại và mật khẩu của 5 vai trò nằm trong file riêng **TAI-KHOAN-DEMO-8080.txt** cùng thư mục. File chỉ chứa tài khoản thử local, không đưa lên GitHub. Mỗi tài khoản demo có đúng một vai trò để dễ trình diễn. Dùng cửa sổ riêng hoặc đăng xuất trước khi đổi vai trò.

Bộ nghiệm thu hiện tại: **Bảo vệ đồ án CEA319**. Các tài khoản QA cũ vẫn giữ nguyên. Nếu dùng QA Admin cũ, chọn **Quản trị viên** ở ô Vai trò rồi mở **Trình diễn đồ án**; tài khoản này có nhiều vai trò và có thể đang mở ở Kế toán.

## Chọn lớp để thử

| Mã lớp | Dữ liệu hiện có | Nên thử |
|---|---|---|
| DEMO-CEA319-1 | Thang 10, đã kiểm thử xong gửi → chốt → hoàn thành; 3 người đạt đã có giấy, 1 người trượt/còn học phí không có giấy | Xem kết quả đã chốt, kiểm tra giấy và chống cấp trùng |
| DEMO-CEA319-2 | TOEIC, đang ở mốc bắt đầu; chưa tạo FINAL | Tạo thi cuối khóa, chuyển giai đoạn, nhập Listening/Reading |
| DEMO-CEA319-3 | IELTS đã kết thúc thi; có người đạt 7, trượt 3, thiếu điểm và thiếu học phí | Nhập điểm còn thiếu, chốt/hoàn thành; chỉ cấp giấy cho người đủ điều kiện |
| DEMO-CEA319-4 | Lớp mẫu đã hoàn thành, có giấy chứng nhận được tạo qua quy trình bình thường | Học viên xem trước/tải PDF; Đào tạo kiểm tra không cấp trùng |
| DEMO-CEA319-5 | Lớp trống, chưa khai giảng; khóa “Đăng ký và thanh toán” | Trình diễn từ đăng ký, thanh toán, xếp lớp đến hoàn thành; bảo lưu/học lại |

Trạng thái trong bảng là lúc bàn giao. Sau thao tác của bạn, website sẽ hiển thị trạng thái mới. Không chuyển lùi đồng hồ của lớp; nếu cần bắt đầu lại, dùng QA Admin thật → **Chuẩn bị bộ demo mới**. Không đặt lại database chung.

## Thử nhanh chốt điểm và cấp giấy

1. Đăng nhập **Giảng viên demo** → **Lớp giảng dạy** → chọn `DEMO-CEA319-3` → **Nhập điểm** → chọn **Thi cuối khóa**.
2. Nhập đủ 4 kỹ năng cho học viên còn thiếu điểm, ví dụ đều 6.5. Giữ các ca đạt, trượt và thiếu học phí để quan sát kết quả khác nhau. IELTS mỗi kỹ năng 0–9, bước 0.5.
3. Ba nút vẫn được giữ: **Lưu bản nháp** lưu tạm; **Mở bản nháp** khôi phục phần nhập tạm; **Lưu bảng điểm** gửi điểm vào database. Có thể dùng **Lưu điểm** cho từng học viên. Phải lưu vào database trước khi gửi kết quả.
4. Mở **Kết quả** → **Gửi kết quả đến Đào tạo**. Nếu nút khóa, xem checklist và lý do thiếu ngay trên trang. Không cần tạo hoặc nhập điểm thi thử.
5. Đăng nhập **Đào tạo demo** → **Chốt kết quả cuối khóa** → chọn khóa IELTS rồi lớp `DEMO-CEA319-3`.
6. Nhấn **Chốt điểm** → **Hoàn thành lớp học** → xác nhận → **Cấp giấy chứng nhận**. Người trượt hoặc còn học phí không được cấp giấy. Việc lớp hoàn thành không tự biến người trượt thành đạt.
7. Đăng nhập **Học viên demo** → **Kết quả và chứng chỉ** → **Xem trước** / **Tải PDF**. Tài khoản này đã có sẵn chứng nhận của lớp `DEMO-CEA319-4` để kiểm tra ngay.

## Thử chuyển giai đoạn và tạo kỳ thi

1. Admin demo → **Trình diễn đồ án** → chọn `DEMO-CEA319-2`. Công tắc Test hiện đang bật.
2. Giảng viên demo → lớp TOEIC → **Lịch thi** → chọn **Cuối khóa**, chọn giờ bắt đầu/kết thúc trong thời gian lớp, chọn phòng từ danh sách đã lọc. Giờ kết thúc phải sau bắt đầu; tránh buổi học và các kỳ thi khác. Không cần nhập tên kỳ thi.
3. Admin chuyển lần lượt **Đang học**, **Giữa khóa**, **Kết thúc lịch học**, **Kết thúc kỳ thi**. Mốc cuối yêu cầu đã tạo FINAL. Đồng hồ chỉ áp dụng cho lớp được chọn, không đổi giờ Windows hoặc lớp thật.
4. Giảng viên mở lại lớp để nhận thời gian mới; nhập Listening và Reading, mỗi kỹ năng 5–495, bước 5. Ví dụ 350 + 300 = 650.
5. Lưu điểm cho đủ học viên rồi gửi kết quả; Đào tạo chốt/hoàn thành/cấp giấy như trên. Điểm không đủ vẫn bị chặn hoặc xét trượt đúng quy định.

Mốc **Giữa khóa** chỉ biểu diễn tiến độ học. Công thức mới vẫn chỉ xét kỳ thi cuối khóa. **Kết thúc lịch học**, **kết thúc thi**, **đủ điểm**, **chốt điểm** và **hoàn thành lớp** là các trạng thái riêng.

## Đăng ký, thanh toán, xếp lớp và bảo lưu

1. Học viên demo chọn khóa **DEMO CEA319 · Đăng ký và thanh toán**, chọn ca sáng và nhóm Thứ 2–4–6, rồi tạo thanh toán QR. Không chuyển tiền ngân hàng thật vào QR demo.
2. Admin demo → **Trình diễn đồ án** → phần **Thanh toán giả lập** → ghi nhận đơn vừa tạo. Học viên không có quyền tự xác nhận giao dịch giả lập. Một đơn không được ghi thu hai lần.
3. Đào tạo demo → **Xếp lớp theo ca** → xếp đăng ký vào `DEMO-CEA319-5` trong lúc lớp còn chưa khai giảng.
4. Dùng các mốc Admin để mở nghiệp vụ điểm danh, tạo thi, nhập điểm và hoàn thành như bình thường. Muốn thử bảo lưu/học lại, giữ lớp ở giai đoạn phù hợp và dùng **Yêu cầu học viên**; chưa hoàn thành lớp trước khi thử nhánh này.
5. Nếu thử tiền mặt: Đào tạo ghi nhận nhận tiền → phía học viên hiển thị đã thanh toán; Kế toán xác nhận việc nhân viên bàn giao tiền cho công ty. Bàn giao không tạo thêm một khoản doanh thu. Chuyển khoản đã ghi nhận không đi qua bước bàn giao tiền mặt.

Các nhánh đăng ký/thanh toán/xếp lớp/bảo lưu/học lại/thu tiền và bàn giao đã được kiểm tra bằng integration test trên bản sao MySQL riêng; bạn có thể tự nghiệm thu thao tác tương ứng trên 8080. Lượt trình duyệt đã đi qua 5 vai trò, tạo FINAL, lọc phòng, nhập/lưu điểm, giảng viên gửi, Đào tạo chốt và hoàn thành, cấp giấy, học viên xem trước/tải PDF. Đã kiểm tra mỗi giấy được cấp thuộc học viên đạt và đủ học phí; nút cấp trùng bị khóa.

## Phạm vi kiểm tra và những việc chưa triển khai production

- 61/61 kiểm thử backend đạt, không bỏ qua bài; 23/23 kiểm thử frontend đạt, build thành công. Giao diện trình diễn đã kiểm tra sáng/tối, desktop và mobile 390 px không tràn ngang.
- Database Railway đã được sao lưu và restore trên MySQL local cô lập; thử đủ migration 39–56, gồm cả hai file 49. Điểm, giao dịch, hóa đơn, ngày lớp và PDF lịch sử được đối chiếu giữ nguyên.
- Railway đang chạy commit cũ, `SEPAY_DEMO=false`; chưa thử thanh toán giả lập trên website production. Không coi lượt kiểm tra local là bằng chứng thanh toán thật đã hoạt động.
- Cần bạn kiểm tra công tắc Auto Deploy trên Dashboard vì CLI hiện không trả rõ mục này. Chưa chạy Docker build vì máy kiểm tra chưa có Docker CLI.
- Tài khoản demo giới hạn thao tác quản trị để tránh tác động dữ liệu thật; không dùng tài khoản này sửa cấu hình trường, tạo tài khoản thật hoặc mở rộng lớp thật. Tạo bộ demo mới bằng QA Admin cũ.
- Không push GitHub, không đổi biến môi trường, không migration hoặc deploy production trong lần bàn giao này.

Ảnh thực tế cùng thư mục: `demo-8080-admin.png`, `demo-8080-completion.png` (trước khi nhập đủ điểm), `demo-8080-completion-issued.png` (đã hoàn thành/cấp giấy), `demo-8080-grades.png`, `demo-8080-student-certificates.png`, `demo-8080-admin-dark.png`, `demo-8080-admin-mobile.png`.

Website đang chạy nền; đóng cửa sổ cập nhật không tắt website. Lần sau cần mở lại dùng `Start-Red-English.ps1` ở thư mục dự án công cụ hiện tại. Không cần khởi động 8088.
