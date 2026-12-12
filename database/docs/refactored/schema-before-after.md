# Đối chiếu schema trước và sau tinh gọn

Nguồn: `red_english_railway_restore_20261212114619` sau M56; đích: `red_english_refactor_20261212114623260` sau M57. Tên đối tượng và số lượng được truy vấn trực tiếp từ MySQL.

| Trước | Sau | Cách xử lý |
|---|---|---|
| `dang_ky_hoc_phan` | `dang_ky_hoc` | Đổi tên, giữ toàn bộ hồ sơ đăng ký |
| `chi_tiet_hoa_don` | `hoa_don` | Gộp một-một; giữ ID dòng cũ và số tiền/giảm giá/đối trừ trên hóa đơn |
| `hoan_tien_demo` | `hoan_tien` | Đổi tên, giữ dữ liệu và liên kết |
| `giam_thi_ky_thi` | `lich_thi.invigilator_id` | Gộp giám thị duy nhất; migration dừng nếu một kỳ có nhiều giám thị/conflict |
| `cash_handover_batch + cash_handover_batch_item + cash_handover_cashbook` | `cash_handover` | Gộp dữ liệu theo từng lệnh; giữ ID lô/sổ quỹ tham chiếu và khoản thực nhận; không đoán số cũ không được ghi |
| `ma_don_hien_thi` | `don_thanh_toan.display_number` | Gộp bộ đếm mã hóa đơn hiển thị vào lệnh thanh toán |
| `ma_giam_gia_khoa_hoc` | `legacy_coupon_scope_archive` | Lưu lịch sử phạm vi; mã hiện tại áp dụng toàn khóa |
| `thong_bao + app_notification` | `thong_bao` | Hợp nhất hộp thư theo người dùng, giữ trạng thái đọc và thời điểm |
| `canh_bao_chuyen_can` | `thong_bao` | Chuyển lịch sử nhắc thành thông báo; cảnh báo mới tính từ điểm danh |
| `noi_dung_lop + bai_nop` | `Chỉ tạo legacy archive nếu có dữ liệu` | Bỏ API và tính năng nội dung/bài nộp; không tạo bảng archive rỗng |
| `hoc_phan` | `lop_hoc.course_id + class offering attributes` | Chuyển tên, thứ tự, học phí, thời lượng và trạng thái sang lớp đang tham chiếu; bỏ FK và bảng học phần, không tạo archive |
| `deferred_course_order` | `Chỉ tạo legacy archive nếu có dữ liệu` | Bỏ điều kiện tiên quyết khỏi đăng ký; không tạo bảng archive rỗng |
| `ca_thu_tien + ma_ca_thu_tien` | `—` | ca_thu_tien + ma_ca_thu_tien → removed with incoming FKs and the three unused nullable link columns (source rows=0; referenced rows=0; empty unused storage) |

## Số lượng theo tên bảng

- Trước M57: 61 bảng vật lý, 5 VIEW.
- Sau M57: 47 bảng vật lý, 5 VIEW.
- Còn nguyên tên: 44; tên nguồn không còn: 17; tên mới: 3.
- Tên nguồn không còn: `app_notification`, `bai_nop`, `ca_thu_tien`, `canh_bao_chuyen_can`, `cash_handover_batch`, `cash_handover_batch_item`, `cash_handover_cashbook`, `chi_tiet_hoa_don`, `dang_ky_hoc_phan`, `deferred_course_order`, `giam_thi_ky_thi`, `hoan_tien_demo`, `hoc_phan`, `ma_ca_thu_tien`, `ma_don_hien_thi`, `ma_giam_gia_khoa_hoc`, `noi_dung_lop`.
- Tên mới: `dang_ky_hoc`, `hoan_tien`, `legacy_coupon_scope_archive`.
- Nhóm thao tác gộp nghiệp vụ được mô tả ở trên: 5; số bảng vật lý ròng chỉ được xác định bằng số BASE TABLE đã truy vấn trước/sau.
- Đổi tên bảng hoặc chuyển bảng sang `legacy_*` không tự giảm số bảng vật lý.
- Bảng `legacy_*` là vùng lưu lịch sử đã gỡ khỏi luồng nghiệp vụ; không tính là bảng đang hoạt động.
- Bảng demo/sequence được giữ khi còn phục vụ cách ly demo hoặc cấp mã đồng thời.
