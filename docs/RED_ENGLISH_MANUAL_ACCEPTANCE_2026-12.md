> LƯU Ý: Hồ sơ này là tư liệu lịch sử. Checklist chính thức duy nhất hiện tại là [RED_ENGLISH_FINAL_ACCEPTANCE_2026-12-10.md](RED_ENGLISH_FINAL_ACCEPTANCE_2026-12-10.md). Không dùng trạng thái cũ dưới đây để kết luận nghiệm thu.

# Red English — hướng dẫn nghiệm thu thủ công và trạng thái test

Ngày lập: 09/12/2026. Không dùng tài khoản production hoặc chuyển tiền thật khi chạy test. Mọi test dưới đây chưa được chạy end-to-end qua UI/DB trong lượt rà soát này; chỉ các bộ unit test được ghi PASS trong báo cáo chính.

## Chuẩn bị môi trường cô lập

1. Dùng staging hoặc bản sao database, không trỏ app test tới `english_center_demo` hay production. Tạo backup có thể khôi phục.
2. Áp dụng migrations 39 và 40 vào bản sao theo đúng thứ tự; kiểm tra có cột `don_thanh_toan.preferred_days` và bảng `lop_hoc_code_sequence`.
3. Bật SePay demo/test hoặc dùng hóa đơn tiền mặt nội bộ chưa ghi nhận; tuyệt đối không chuyển khoản thật.
4. Chuẩn bị bốn tài khoản thử nghiệm: Đào tạo, Kế toán, Giảng viên, Học viên; một khóa học ACTIVE/catalog-listed có học phí; ít nhất một học phần, giảng viên ACTIVE, phòng AVAILABLE; phòng có nhiều sức chứa để kiểm tra lựa chọn.
5. Chọn ngày bắt đầu tương lai và ngày kết thúc phù hợp lịch test. Với trường hợp hoàn thành, dùng staging có thể điều chỉnh ngày hoặc seed dữ liệu lịch sử, không chỉnh production.
6. Mở DevTools Network và lưu request/response, ảnh màn hình, mã đơn, mã lớp, mã hóa đơn và mã chứng chỉ đã che dữ liệu cá nhân.

## Quy trình từ tạo lớp đến chứng chỉ

### 1. Đào tạo tạo khóa và lớp

1. Đăng nhập vai trò **Đào tạo** → **Danh mục đào tạo**.
2. Tạo hoặc chọn khóa ACTIVE, hiển thị trong catalog, có học phí và học phần ACTIVE. Ghi lại mã/tên khóa.
3. Chọn tạo lớp. Nhập giảng viên đang hoạt động, ngày bắt đầu/kết thúc hợp lệ, ca sáng/chiều/tối, đúng giờ của ca, nhóm T2–4–6 hoặc T3–5–7 hoặc cả tuần.
4. Chọn sức chứa từ dropdown. Kiểm tra hệ thống chỉ cho chọn sức chứa hiện có từ phòng AVAILABLE và chỉ hiện phòng phù hợp, còn trống theo thời gian/ngày đã chọn.
5. Lưu và ghi lại mã lớp mới. Kỳ vọng mã gồm mã khóa, ký hiệu ca, nhóm lịch và số thứ tự; lớp phải có giảng viên, lịch, phòng và sức chứa.

### 2. Học viên đăng ký và chọn phương thức

1. Đăng nhập **Học viên** → **Đăng ký khóa học**.
2. Chọn khóa, chọn một ca và đúng một nhóm lịch. Không chọn thì nút thanh toán không xuất hiện.
3. Nếu test coupon, nhập mã coupon hợp lệ. So sánh giá gốc, giảm giá và số phải trả trước khi tiếp tục.
4. Bấm **Thanh toán học phí** để tạo đơn SePay test; hoặc **Lấy hóa đơn thu tại quầy** nếu kiểm tra tiền mặt.
5. Xác nhận học viên thấy `Đã thanh toán` sau khi payment test đã được ghi nhận. Trạng thái xếp lớp vẫn được giữ cho Đào tạo.

### 3. Kế toán xác nhận tiền mặt

1. Nếu đăng ký thu tại quầy, học viên được hướng dẫn đến quầy; chọn tiền mặt chưa làm hóa đơn chuyển sang đã thu.
2. Đăng nhập **Kế toán** → **Ghi nhận học phí** → tìm hóa đơn vừa tạo.
3. Nhập đúng số dư phải thu, phương thức **Tiền mặt**, mã chứng từ test duy nhất; bấm ghi nhận một lần.
4. Gửi lại cùng request/mã chứng từ để kiểm tra retry không tạo giao dịch thứ hai. Thử dùng một mã đã gắn hóa đơn khác để xác nhận bị từ chối.
5. Nếu học viên còn QR chuyển khoản hiệu lực, thử tạo đơn cash từ tài khoản Đào tạo; hệ thống phải chặn và yêu cầu chờ QR hết hạn.
6. Mở biên lai, đối chiếu HDxx, học viên, khóa, ca/ngày, phương thức, mã chứng từ, tổng thu, người nộp và người thu; tải PDF và so sánh với preview.

### 4. Đào tạo xếp lớp

1. Đăng nhập **Đào tạo** → **Đăng ký khóa học** hoặc **Xếp lớp theo ca** → lọc học viên đã thanh toán/chờ xếp.
2. Chọn lớp cùng khóa học; đối chiếu ca và nhóm ngày. Chọn lớp còn chỗ và không trùng thời khóa biểu học viên.
3. Xác nhận xếp lớp. Kiểm tra học viên vào roster, chỗ trống giảm đúng một, lịch sử xếp lớp có thao tác viên và thời điểm.
4. Thử lớp khóa khác, đầy, đã đóng, chưa trả đủ học phí, hoặc trùng giờ; mọi trường hợp không hợp lệ phải bị từ chối.

### 5. Giảng viên thực hiện lớp

1. Đăng nhập **Giảng viên** → **Lớp giảng dạy** → mở lớp vừa xếp; tải lại trực tiếp URL chi tiết lớp.
2. Kiểm tra tổng quan: mã lớp, khóa, giảng viên, phòng, sĩ số, ngày, ca/giờ, lịch tuần và trạng thái.
3. Tab **Hoạt động lớp**: tạo một tài liệu và một bài tập; đăng nhập học viên để xác nhận nội dung hiển thị đúng lớp.
4. Tab **Điểm danh**: chọn buổi, đặt trạng thái cho từng học viên, lưu cả lớp; bỏ trống một học viên thì không cho lưu.
5. Tab **Lịch thi**: tạo kỳ thi với tên bất kỳ và loại rõ ràng (MIDTERM/FINAL); sửa một lịch trong tương lai. Kỳ thi đã qua hoặc trùng lịch không được sửa/lưu.
6. Tab **Nhập điểm**: chọn kỳ thi, lưu điểm 0 cho một học viên và để học viên khác trống. 0 phải khác với chưa nhập; thử điểm âm và trên 10 phải bị chặn.
7. Tab **Lịch sử lớp**: xác nhận buổi học, lịch thi và trạng thái được liệt kê.

### 6. Đào tạo chốt và cấp chứng chỉ

1. Trên staging, đảm bảo mọi buổi học và kỳ thi đã kết thúc. Không cần điểm danh đủ để chốt nếu nghiệp vụ chưa quy định chuyên cần.
2. Đăng nhập **Đào tạo** → **Chốt kết quả cuối khóa** → chọn khóa và lớp.
3. Kiểm tra tổng học viên, điểm thiếu, điểm theo quy chế lưu trên lớp (chỉ LEGACY lấy trung bình thi thử và cuối khóa), ngưỡng đạt theo lớp, trạng thái học phí, lớp đã hủy/bảo lưu và số chứng chỉ.
4. Khi thiếu điểm hoặc lịch chưa kết thúc, chốt phải bị khóa/từ chối. Khi hợp lệ, xác nhận chốt; học viên đạt nhưng còn nợ phải ở trạng thái chờ hoàn tất học phí.
5. Cấp chứng chỉ cho học viên PASS, đã thanh toán và đủ các học phần yêu cầu. Người trượt, chưa đủ học phí, hoặc chưa hoàn thành chương trình không được cấp. Cấp lại không tạo chứng chỉ trùng.
6. Đăng nhập **Học viên** → **Kết quả và chứng chỉ**. Kiểm tra lớp/khóa/điểm/ngày hoàn thành/trạng thái chứng chỉ, mở PDF, tải PDF, quét QR xác minh; thử URL chứng chỉ của học viên khác phải nhận 404.

## Bảng trạng thái test acceptance

`NOT RUN` nghĩa là chưa thực hiện kịch bản end-to-end. Không suy ra PASS từ việc build hoặc unit test helper.

| Mã | Kịch bản | Kỳ vọng | Kết quả thực tế | Trạng thái | Bằng chứng |
|---|---|---|---|---|---|
| A01 | Đăng ký không chọn ca | Không mở bước thanh toán | Chưa chạy UI | NOT RUN | Cần tài khoản staging |
| A02 | Đăng ký không chọn lịch | Không mở bước thanh toán | Chưa chạy UI | NOT RUN | Cần tài khoản staging |
| A03 | Chọn T2–4–6 | Payload lưu `2,4,6` | Helper nhóm lịch được test | NOT RUN | Frontend unit test không chạy UI |
| A04 | Chọn T3–5–7 | Payload lưu `3,5,7` | Helper nhóm lịch được test | NOT RUN | Frontend unit test không chạy UI |
| A05 | Chọn cả tuần | Payload lưu đủ T2–CN | Helper nhóm lịch được test | NOT RUN | Frontend unit test không chạy UI |
| A06 | Gửi nhóm ngày tùy ý qua API | Backend từ chối | Helper Java kiểm tra nhóm hợp lệ | NOT RUN | Chưa chạy endpoint trên DB |
| A07 | Đào tạo đăng ký hộ | Ca/ngày bắt buộc, đơn hợp lệ | DTO unit test xác nhận ca, nhóm ngày, phương thức bắt buộc; API/DB chưa chạy | NOT RUN | DB test credentials thiếu |
| A08 | Học viên tự đăng ký | Đơn cấp khóa tạo không cần lớp neo | Chưa chạy API/DB | NOT RUN | Migration và DB staging cần có |
| A09 | Không đủ điều kiện | Backend từ chối có lý do | Chưa chạy API/DB | NOT RUN | Cần seed staging |
| A10 | Đăng ký trùng | Không tạo đơn/enrollment trùng | Chưa chạy API/DB | NOT RUN | Cần seed staging |
| B01 | Kế toán xác nhận tiền mặt | Ghi giao dịch và biên lai | Unit payment hiện có không đại diện case này | NOT RUN | Cần DB staging |
| B02 | Chọn cash nhưng chưa thu | Invoice chưa PAID | Chưa chạy UI/DB | NOT RUN | Cần staging |
| B03 | Xác nhận thu nhiều lần | Retry không thu trùng | Existing `PaymentServiceTest` có kiểm tra retry chung; case cash thực tế chưa chạy | NOT RUN | Cần staging |
| B04 | Thanh toán SePay test | Order/invoice chuyển trạng thái đúng | Chưa chạy integration SePay | NOT RUN | Không dùng giao dịch thật |
| B05 | QR còn hạn rồi chọn cash | Từ chối lập đơn cash | Unit test xác nhận khóa học viên trước khi kiểm tra QR; tình huống DB chưa chạy | NOT RUN | Cần seed order QR |
| B06 | Thanh toán đơn hủy | Không tạo payment hợp lệ | Chưa chạy DB | NOT RUN | Cần staging |
| B07 | Thanh toán đơn đã hoàn tất | Không thu lại | Chưa chạy DB | NOT RUN | Cần staging |
| B08 | Coupon | Giá/discount đúng | `CouponServiceTest` chạy trong test suite trước; flow checkout chưa chạy | NOT RUN | API/DB chưa chạy |
| B09 | Số thực thu | Bằng số dư yêu cầu | Chưa chạy DB | NOT RUN | Cần staging |
| B10 | Mã hóa đơn | Duy nhất, HD01 → HD100 | PDF test xác nhận HD01; chưa chạy đồng thời trong DB | NOT RUN | ReceiptPdfTest |
| B11 | Phát hành đồng thời | Không trùng/thu hai lần | Chưa chạy DB concurrency | NOT RUN | Cần MySQL test credentials |
| B12 | Preview và tải PDF | Cùng nội dung | Unit test PDF + PNG render đạt | PASS (PDF artifact) | ReceiptPdfTest, `target/receipt-preview.png`; chưa mở dialog website |
| C01 | Tạo lớp thiếu dữ liệu | Validation chặn | Chưa chạy UI/API | NOT RUN | Cần staging |
| C02 | Tạo lớp nhóm hợp lệ | Tạo lớp/tiết/phòng | Unit lịch được test, tạo lớp thật chưa chạy | NOT RUN | Cần DB |
| C03 | Nhóm lịch không hợp lệ | Backend từ chối | Java helper test nhóm không hợp lệ | NOT RUN | Endpoint chưa chạy |
| C04 | Sĩ số vượt sức chứa | Không lưu lớp/phòng | Chưa chạy DB | NOT RUN | Integration MySQL bị BLOCKED |
| C05 | Trùng phòng | Không đặt phòng trùng | RoomSchedulingMySqlTest không kết nối được | BLOCKED | MySQL local từ chối `root` không mật khẩu |
| C06 | Trùng lịch giảng viên | Không đặt trùng | Chưa chạy DB | BLOCKED | MySQL credentials thiếu |
| C07 | Ngày bắt đầu/kết thúc sai | Backend từ chối | Chưa chạy DB | NOT RUN | Cần staging |
| C08 | Mã lớp trùng | Sequence duy nhất, mã cũ giữ nguyên | Chưa chạy DB concurrency | NOT RUN | Cần staging |
| C09 | Xếp đúng khóa/ca/ngày | Enrollment vào lớp đúng | Chưa chạy DB | NOT RUN | Cần seed staging |
| C10 | Xếp học viên chưa trả tiền | Bị chặn | Chưa chạy DB | NOT RUN | Cần seed staging |
| C11 | Lớp đầy | Bị chặn | Chưa chạy DB | NOT RUN | Cần seed staging |
| C12 | Trùng lịch học viên | Bị chặn | Chưa chạy DB | NOT RUN | Cần seed staging |
| C13 | Xếp lớp đồng thời | Không vượt sức chứa | Chưa chạy concurrency test | NOT RUN | Cần MySQL test credentials |
| C14 | Lịch sử xếp lớp | Có lịch sử/undo đúng | Unit hiện có bao phủ một luồng lịch sử, không chạy suite trên DB | NOT RUN | Cần DB staging |
| D01 | Mở lớp giảng viên | Trang chi tiết hiển thị | Build frontend đạt; UI chưa chạy | NOT RUN | Cần login browser |
| D02 | Tải lại route lớp | Vẫn vào được lớp | Unit test route; GET local dev `/giang-vien/lop-hoc/class-123/hoat-dong` trả 200 và SPA index; chưa xác minh API/auth | NOT RUN | Cần staging và tài khoản giảng viên |
| D03 | Truy cập lớp không phụ trách | 403 | Chưa chạy API | NOT RUN | Cần hai tài khoản GV |
| D04 | Đăng tài liệu | Nội dung lưu và hiển thị | Chưa chạy UI/DB | NOT RUN | Cần staging |
| D05 | Đăng bài tập | Bài tập lưu riêng | Chưa chạy UI/DB | NOT RUN | Cần staging |
| D06 | Học viên xem nội dung | Chỉ xem nội dung lớp mình | Chưa chạy API | NOT RUN | Cần staging |
| D07 | Điểm danh cả lớp | Lưu mọi trạng thái | Chưa chạy API/DB | NOT RUN | Cần staging |
| D08 | Tạo lịch thi | Kỳ thi được lưu | Chưa chạy API/DB | NOT RUN | Cần staging |
| D09 | Nhập điểm | Điểm lưu đúng kỳ thi/học viên | Chưa chạy API/DB | NOT RUN | Cần staging |
| D10 | Điểm ngoài 0–10 | Validation từ chối | DTO validation chưa chạy endpoint | NOT RUN | Cần staging |
| D11 | Điểm 0 và chưa nhập | Hai trạng thái khác nhau | UI code phân biệt; browser chưa chạy | NOT RUN | Cần login browser |
| D12 | Lưu điểm | Reload thấy điểm | Chưa chạy DB | NOT RUN | Cần staging |
| D13 | Validation chéo form | Form khác không chặn | Build đạt; thao tác UI chưa chạy | NOT RUN | Cần browser |
| D14 | Lịch sử lớp ba vai trò | Học viên/Đào tạo/Giảng viên xem đúng lớp, kết quả, chứng chỉ, lịch sử chuyển; tìm/lọc/sắp xếp/phân trang theo quyền | Code có API/trang lịch sử học viên và bộ lọc đào tạo/giảng viên; UI/API chưa chạy trên DB | NOT RUN | Cần schema test và ba tài khoản |
| E01 | Chốt khi đủ điểm | Lưu kết quả theo ngưỡng lớp | Chưa chạy DB; ngưỡng 5.00 đã sửa code | NOT RUN | Cần staging |
| E02 | Chốt thiếu điểm | Chặn chốt và nêu thiếu | Chưa chạy DB | NOT RUN | Cần staging |
| E03 | Học viên đạt | PASS nếu đạt ngưỡng | Chưa chạy DB | NOT RUN | Cần staging |
| E04 | Học viên trượt | FAIL, không cấp chứng chỉ | Chưa chạy DB | NOT RUN | Cần staging |
| E05 | Đạt nhưng thiếu học phí | Financial hold | Chưa chạy DB | NOT RUN | Cần staging |
| E06 | Hủy/bảo lưu | Không tính vào danh sách chốt | Code hiển thị số bị loại; chưa chạy DB | NOT RUN | Cần staging |
| E07 | Hoàn thành lớp đủ điều kiện | Chốt đúng | Chưa chạy DB | NOT RUN | Cần staging |
| E08 | Hoàn thành lớp thiếu điều kiện | Chặn | Chưa chạy DB | NOT RUN | Cần staging |
| E09 | Cấp chứng chỉ hợp lệ | Mỗi học viên/khóa tối đa một chứng chỉ | CertificatePdfTest xác nhận PDF, không kiểm thử DB issuance | NOT RUN | Cần staging |
| E10 | Cấp cho học viên trượt | Từ chối | Chưa chạy API/DB | NOT RUN | Cần staging |
| E11 | Cấp trùng | Không tạo record thứ hai | Unique constraint/code chưa chạy concurrent | NOT RUN | Cần staging |
| E12 | Học viên xem chứng chỉ | Chỉ danh sách của mình | Chưa chạy API | NOT RUN | Cần staging |
| E13 | Tải chứng chỉ | PDF đầy đủ/QR đúng | PDF test render và QR xác thực PASS; endpoint học viên chưa chạy | NOT RUN | CertificatePdfTest |
| E14 | Tải chứng chỉ người khác | 404 | Chưa chạy API | NOT RUN | Cần hai tài khoản |
| E15 | Tải lại trang | Dữ liệu chứng chỉ tồn tại | Chưa chạy DB | NOT RUN | Cần staging |
| E16 | End-to-end hoàn thành khóa | Đăng ký → học → chốt → cấp → tải | Chưa chạy | NOT RUN | Cần staging và 4 role |
| F01 | Header năm vai trò | Hiển thị đúng | Build đạt; chưa chạy UI | NOT RUN | Cần browser |
| F02 | Search giữa header | Căn giữa | Build đạt; chưa đo viewport | NOT RUN | Cần browser |
| F03 | Menu tài khoản | Hồ sơ/theme/logout | Build đạt; chưa chạy UI | NOT RUN | Cần browser |
| F04 | Sidebar/menu con | Không vỡ dòng | Chưa chạy UI | NOT RUN | Cần browser |
| F05 | Theme sáng | Màu tương phản đúng | Chưa chạy visual | NOT RUN | Cần browser |
| F06 | Theme tối | Đủ tương phản | Chưa chạy visual | NOT RUN | Cần browser |
| F07 | Desktop | Bố cục đúng | Chưa chạy visual | NOT RUN | Cần browser |
| F08 | Laptop | Bố cục đúng | Chưa chạy visual | NOT RUN | Cần browser |
| F09 | Tablet | Search/sidebar responsive | Chưa chạy visual | NOT RUN | Cần browser |
| F10 | Mobile | Không tràn ngang | Chưa chạy visual | NOT RUN | Cần browser |
| F11 | Cuộn trang | Không có thanh cuộn thừa | Chưa chạy visual | NOT RUN | Cần browser |
| F12 | Biên lai | Preview/PDF không chồng lấn | PDF render test được kiểm tra trực quan; dialog chưa chạy | NOT RUN | `target/receipt-preview.png` |
| F13 | Trang chi tiết lớp | Layout hoạt động | Build đạt; chưa chạy UI | NOT RUN | Cần browser |
| F14 | Loading/empty/error | Có trạng thái đúng | Build đạt; chưa chạy UI | NOT RUN | Cần browser |

## Kết thúc kiểm thử

Sau khi chạy trên staging, thay từng `NOT RUN` bằng `PASS`, `FAIL` hoặc `BLOCKED`, kèm request/log/ảnh chụp. Không ghi PASS chỉ vì endpoint trả HTTP 200; phải kiểm tra cả database state và các role liên quan. Lưu ý mã giao dịch, tên, số điện thoại và mã học viên cần được che khi chia sẻ log/screenshot.

