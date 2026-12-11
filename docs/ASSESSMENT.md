# Nghiệm thu kỳ thi và kết quả Red English

## Chạy thử trên máy

Môi trường nghiệm thu dùng http://localhost:8088 và MySQL riêng ở 127.0.0.1:33317, schema assessment_qa.
Nhập số điện thoại vào màn hình đăng nhập. Mật khẩu chung của các tài khoản QA là RedEnglishQA2026!.

| Vai trò | Số điện thoại | Dữ liệu |
|---|---|---|
| Giảng viên | 0000000104 | Phụ trách các lớp QA |
| Đào tạo | 0000000102 | Chốt điểm, hoàn thành lớp và cấp giấy |
| Học viên | 0000000105 | Có điểm đạt và đủ học phí cho ba lớp mở nghiệm thu |
| Học viên đã có giấy | 0000000106 | Lớp QA-PROOF, TOEIC 750 và giấy CC4 |

1. Vào /giang-vien/lop-hoc/qa-TOEIC/nhap-diem. Chọn FINAL, nhập Listening 350 và Reading 400. Có thể lưu nháp trong tab hiện tại hoặc lưu bảng điểm vào MySQL.
2. Mở /giang-vien/lop-hoc/qa-TOEIC/ket-qua và chọn **Gửi kết quả**.
3. Đăng nhập Đào tạo, mở /dao-tao/results, chọn khóa Luyện thi TOEIC và lớp **QA-TOEIC**. Đối chiếu kết quả, chốt điểm, nhấn **Hoàn thành lớp học** và xác nhận.
4. Cấp giấy cho QA Student hoặc chọn cấp hàng loạt. Quan sát lý do ở hai dòng trượt và thiếu học phí. Trong sổ cấp giấy, tìm theo mã CC và mở PDF để in.
5. Đăng nhập học viên 0000000105, mở /tai-khoan/ket-qua-va-chung-chi, xem điểm, mở PDF hoặc tải về. Thông báo cấp giấy nằm trong hộp thông báo của học viên.
6. Lặp lại với QA-GEN (6 giữa khóa, 8 cuối khóa, tổng 7,40) và QA-IELTS (Overall 7). QA-MISSING dùng để thử thiếu điểm cuối khóa. QA-LICH dành cho tạo lịch thi mới trong khoảng 01/01–01/02/2027; dùng phòng QA Room 01. Chọn một khung giờ chưa bị đặt.
7. Thi thử: trong menu **Thi thử theo khóa**, dùng Đào tạo để mở đợt, hai học viên cùng khóa để đăng ký/hủy, giảng viên được phân công để chấm khi thi xong và Đào tạo để công bố. QA-PROOF có kết quả một đợt thi thử riêng để xem.

## Quy chế và dữ liệu

Mỗi lớp lưu thang, mục tiêu đầu ra và ngưỡng đạt khi tạo. Chỉ dùng tên kỳ thi để hiển thị. MIDTERM, FINAL và QUIZ là các loại chính thức của lớp. Lớp GENERAL_10 cần cả giữa khóa và cuối khóa. Tỷ lệ giữa khóa được lưu trong lop_hoc.midterm_weight; tỷ lệ cuối khóa bằng 100% trừ tỷ lệ giữa khóa. Nếu một lớp có nhiều bài cùng loại, lấy trung bình của loại đó. TOEIC_LR cần điểm Listening và Reading đã quy đổi (5–495, bội số 5); IELTS cần cả bốn kỹ năng (0–9, bước 0,5), trung bình làm tròn nửa band gần nhất và làm tròn lên khi ở giữa. Điểm 0 là điểm đã nhập. Thiếu kỹ năng không tạo điểm hoàn chỉnh. QUIZ và thi thử tự nguyện không tham gia chốt điểm.

Giảng viên gửi kết quả khi hết lịch học, hết lịch thi và đủ điểm. Đào tạo chốt, xác nhận hoàn thành lớp, sau đó cấp giấy riêng. Chốt lớp cho phép có người trượt hoặc thiếu học phí. Backend xét tất cả học phần bắt buộc (hiện dùng các học phần ACTIVE của chương trình), tình trạng đăng ký, hóa đơn, thanh toán và hoàn tiền. Với nhiều học phần cùng thang, điểm chương trình thang 10 tính theo số giờ; đối với TOEIC/IELTS giấy dùng điểm bài đánh giá tổng kết của học phần cuối theo thứ tự chương trình. Khác thang giữa các học phần cần Đào tạo đối chiếu. Kết quả nội bộ không phải điểm chứng chỉ quốc tế.

### ERD phần đánh giá

~~~mermaid
erDiagram
    KHOA_HOC ||--o{ HOC_PHAN : gom
    HOC_PHAN ||--o{ LOP_HOC : mo
    LOP_HOC ||--o{ LICH_THI : thi_chinh_thuc
    LOP_HOC ||--o{ DANG_KY_HOC_PHAN : danh_sach_lop
    HOC_VIEN ||--o{ DANG_KY_HOC_PHAN : hoc
    LICH_THI ||--o{ DIEM_THI : diem
    DANG_KY_HOC_PHAN ||--o{ DIEM_THI : ket_qua
    DANG_KY_HOC_PHAN ||--o| KET_QUA_CUOI_KHOA : chot
    KHOA_HOC ||--o{ DOT_THI_THU : mo_dot
    PHONG_HOC ||--o{ DOT_THI_THU : dia_diem
    NHAN_VIEN ||--o{ DOT_THI_THU : cham
    DOT_THI_THU ||--o{ DANG_KY_THI_THU : gioi_han_cho
    HOC_VIEN ||--o{ DANG_KY_THI_THU : tu_nguyen
    KHOA_HOC ||--o{ CHUNG_CHI : chung_nhan
    HOC_VIEN ||--o{ CHUNG_CHI : nhan
~~~

| Bảng | Khóa và thuộc tính liên quan |
|---|---|
| khoa_hoc | PK id; grading_model, learning_target, pass_score làm mặc định cho lớp mới |
| lop_hoc | PK id; FK module_id, teacher_id, reviewed_by, finalized_by; bản sao quy chế và ngưỡng đạt, submitted_at/reviewed_at/finalized_at |
| lich_thi | PK id; FK class_id; exam_kind, ngày giờ, phòng; danh sách dự thi lấy từ đăng ký hợp lệ của lớp |
| diem_thi | PK (exam_id, enrollment_id), hai FK; score do backend tính, listening, reading_score, writing, speaking |
| ket_qua_cuoi_khoa | PK/FK enrollment_id; course_id, module_id, điểm, ngưỡng, quyết định và người chốt |
| dot_thi_thu | PK id; FK course_id, room_id, teacher_id; model, sức chứa, cửa sổ đăng ký, thời gian thi và công bố |
| dang_ky_thi_thu | PK/FK (exam_id, student_id); ngày đăng ký, components JSON, score |
| chung_chi | PK id, UNIQUE certificate_number và (student_id, course_id); pdf, điểm, thang điểm, người cấp. BLOB đã cấp được giữ nguyên |

### API chính (tiền tố /api)

| Vai trò | Phương thức và đường dẫn |
|---|---|
| Giảng viên | POST /academics/teacher/classes/{class}/exams (title, examKind, startsAt, endsAt, room); PUT /academics/teacher/classes/{class}/exams/{exam}/grades/{enrollment} (score hoặc từng kỹ năng); PUT .../grades cho bảng điểm |
| Giảng viên | POST /academics/teacher/completion/classes/{class}/submit |
| Đào tạo | GET /training/completion/classes/{class}; POST .../{class}/review, .../{class}/finalize, .../{class}/certificates/{enrollment}, .../{class}/issue-eligible |
| Đào tạo | GET /training/certificates?code=CC4; GET /training/certificates/{id}/pdf |
| Học viên | GET /academics/student/official-exams, /academics/student/class-history, /academics/student/certificates; GET .../certificates/{id}/pdf?preview=true |
| Thi thử | GET/POST /training/mock-exams, GET /training/mock-exams/options; GET /training/mock-exams/{id}/roster; POST .../{id}/publish |
| Thi thử | GET /academics/teacher/mock-exams, GET .../{id}/roster; PUT .../{id}/scores/{student}; GET /academics/student/mock-exams; PUT .../{id} với join=true/false |

## Migration và triển khai sau nghiệm thu

Dùng migration 42, 43, 44, 45, 46 theo thứ tự sau 41; chạy **một lần** cho mỗi schema. MySQL DDL tự commit. Tạo bản sao lưu hoàn chỉnh và diễn tập khôi phục trước khi chạy trên môi trường có người dùng. Phiên bản ứng dụng cũ chưa hiểu các điểm trên 10. Khi triển khai Railway, đặt chế độ bảo trì, sao lưu DB và artifact đang chạy, chạy từng migration trên DB đã xác nhận, lưu danh sách kỳ thi chưa phân loại từ 42. Chỉ phát hành backend và frontend đồng bộ sau khi kiểm đếm điểm và giấy cũ, thử đăng nhập và xuất PDF trên staging. Nếu có lỗi, dừng ghi và khôi phục DB sang instance riêng từ bản sao lưu cùng artifact cũ. Đối soát các phát sinh sau thời điểm sao lưu trước khi chuyển traffic. Không hạ kiểu cột điểm ngay trên dữ liệu đã phát sinh.

Migration 42 sử dụng quy tắc nhận diện cũ duy nhất để chuyển dữ liệu cũ sang LEGACY_MOCK hoặc FINAL. Tên mơ hồ giữ NULL và được in để đối chiếu. Migration không chuyển điểm 0–10 thành điểm quốc tế. Các mẫu PDF đã lưu trong chung_chi không được dựng lại.


## Cập nhật lưu điểm và chỉ xét cuối khóa — 10/12/2026

- Lớp chưa hoàn thành chỉ xét các kỳ thi phân loại FINAL. Thi thử tự nguyện đánh giá trình độ, không tính điểm tổng kết và không chặn gửi/chốt/hoàn thành. Giữa khóa và QUIZ không tính vào điểm cuối khóa của lớp chưa chốt. Loại thi dùng trường exam_kind, không suy ra từ tên.
- Gửi kết quả được bật khi có FINAL, các kỳ thi FINAL đã kết thúc và mọi học viên có đủ điểm FINAL đã lưu. Không phải đợi lịch học, ngày kết thúc lớp, thi thử hoặc QUIZ kết thúc. Khi gửi, lưu final_only=true cho lớp. Lớp đã hoàn thành tiếp tục dùng kết quả và quy chế lưu lịch sử.
- Màn hình nhập điểm bỏ Lưu bản nháp, Mở bản nháp, Lưu bảng điểm. Giữ nút Lưu điểm từng học viên; lưu một dòng không xóa điểm đang sửa ở dòng khác. Rời trang vẫn nhắc khi còn điểm chưa lưu.
- GENERAL_10 và lớp LEGACY chưa hoàn thành xét điểm cuối khóa trên thang 10; TOEIC xét tổng Listening/Reading, IELTS xét Overall bốn kỹ năng. Không chuyển điểm thang 10 cũ thành điểm quốc tế.
- Đào tạo: Chốt kết quả cuối khóa → Chốt điểm → Hoàn thành lớp học → cấp giấy cho học viên đạt, đủ học phí và đủ điều kiện khóa. Chống cấp trùng vẫn áp dụng.
- GET `/api/academics/teacher/classes/{id}/exam-rooms?startsAt=...&endsAt=...&except=...` trả phòng đang hoạt động, đủ chỗ, không trùng lịch học, thi chính thức hoặc thi thử. Khoảng thời gian [bắt đầu, kết thúc); kiểm tra lại có khóa khi lưu lịch.
- Không cần thao tác chuyển chế độ QA riêng để chỉ xét cuối khóa; endpoint local-final-only và nút chuyển thử đã bỏ.


## Trang Chốt kết quả cuối khóa — bố cục và điều kiện

- Chi tiết lớp thay cho danh sách lớp khi đang xem, nút chốt/hoàn thành/cấp giấy/quay lại ở đầu. Bảy chỉ số được tính từ học viên, không hiển thị trùng. Thông tin lớp và checklist tách riêng; bảng có tìm mã/tên, lọc kết quả/học phí/chứng nhận, sắp xếp và phân trang 20 dòng. Mobile dùng thẻ học viên, hỗ trợ sáng/tối.
- API preview trả riêng `lessonsComplete`, `examsComplete`, `gradesComplete`, `classComplete`, `checks`, `actions`. Điểm tổng kết giữ công thức đã duyệt. `ended` giữ điều kiện tổng hợp phục vụ thao tác; giao diện luôn dùng các trạng thái riêng, không suy ra lịch học hoàn tất từ một nhãn chung.
- Lịch học hoàn tất khi có ít nhất một buổi không hủy và không còn buổi kết thúc sau thời điểm hiện tại. Giờ nghiệp vụ lấy Asia/Ho_Chi_Minh và truyền vào SQL, không phụ thuộc CURRENT_TIMESTAMP của máy MySQL. Ngày kết thúc lớp là điều kiện độc lập.
- Gửi/chốt/hoàn thành giữ các điều kiện backend về lịch học, ngày kết thúc lớp, kỳ thi bắt buộc và điểm đã lưu. Giảng viên gửi trước, Đào tạo chốt điểm rồi mới hoàn thành lớp. Backend tính lại toàn bộ khi nhận thao tác, không tin cờ frontend.
- Cấp giấy vẫn kiểm tra đạt, hoàn thành lớp/khóa, học phí và chống trùng; giấy lịch sử không được dựng lại.
- Chế độ Test không thay điểm hiển thị/statistics/checklist. Nút chỉ được trả về nếu profile local-qa, datasource khớp đúng schema local được cho phép, và cờ Test ở DB bật. POST `/api/training/completion/classes/{id}/finalize-test` là luồng riêng; endpoint finalize bình thường luôn kiểm tra đầy đủ kể cả cờ Test đang bật. Test ngoài môi trường local bị trả 404; production không được bật cờ này.
- Thử thực tế: lớp 23 học viên có một buổi đang diễn ra (0/1), FINAL đã kết thúc, thiếu một điểm. Thiếu điểm chặn gửi; lưu đủ cho phép gửi/chốt; hoàn thành bị chặn do lịch học. Kiểm tra quyền Giảng viên bị 403 khi gọi hoàn thành Đào tạo, Test tắt bị 404, lịch sử TOEIC 750 giữ nguyên. Ảnh sáng/tối và mobile chụp từ trình duyệt QA.


Bản review giao diện đang chạy tại localhost:8088, dùng bản sao `assessment_qa` ở 127.0.0.1:33318 trong thư mục `completion-review-mysql`, khởi động bằng `local-test-current/Start-Completion-Review.ps1` trong workspace công cụ. Không thay thế hoặc sửa database local 3306/33317 và không đụng production. Bản sao đã được bổ sung schema thông báo 53 để giao dịch hoàn thành có thể phát thông báo bình thường. Chế độ Test mặc định tắt; backend chỉ cho bật khi local-qa và datasource khớp đúng 3306/red_english_test, 33317/assessment_qa hoặc 33318/assessment_qa.


## Rà soát nhập điểm và ca đăng ký — 10/12/2026

- Các ô nhập số dùng NumericInput chung: không gõ dấu âm/số mũ, từ chối nội dung dán âm/vượt max, xóa giá trị vượt giới hạn và báo lỗi; form không gửi được cho tới khi sửa lại. Không tự đổi điểm sai thành điểm tối đa.
- Điểm đầu vào theo thang khóa học: GENERAL_10 0–10 (bước 0,01), TOEIC_LR tổng 10–990 (bước 5), IELTS 0–9 (bước 0,5). IELTS từng kỹ năng: 0–9, bước 0,5. TOEIC từng kỹ năng: 5–495, bước 5; tổng tối đa 990. Ngưỡng đạt khóa học giữ giới hạn theo thang. Các form tạo/sửa khóa, đăng ký hộ, nhập điểm chính thức/thi thử và form lớp cũ được rà soát.
- Đăng ký hộ chỉ có MORNING/AFTERNOON/EVENING, bỏ mục Chưa chọn ca; không chọn mặc định. Thiếu ca hoặc nhóm lịch thì khóa xác nhận. Điểm nhập lỗi cũng khóa xác nhận. Backend từ chối ca trống/sai cả tại DTO lẫn service.
- Bổ sung kiểm tra điểm đầu vào tại service và trước xử lý đăng ký. Giữ nguyên kiểm tra requireOwnCounter trước lưu điểm theo đơn, không nới quyền sở hữu đơn.
- Kiểm thử đã qua: 20 tests frontend, 14 tests backend; trình duyệt ba thang điểm với nhập/dán âm, vượt max, số mũ và sai bước IELTS; form đăng ký ca bắt buộc; 18 yêu cầu API sai bị từ chối, điểm đã lưu không thay đổi. Không tạo đăng ký/thanh toán trong kiểm thử nhập form.
- Bản review đang chạy localhost:8088; artifact cập nhật 8080 được chuẩn bị nhưng vẫn cần quy trình restart local hiện có.


## Điểm đầu vào và ngày tạo lớp — 10/12/2026

- Form tạo/sửa khóa, đăng ký hộ và backend dùng cùng thang điểm đầu vào. Đổi thang khi tạo khóa xóa giá trị cũ để nhập lại; không quy đổi điểm tự động.
- Migration 55 mở rộng entry_score, bỏ CHECK cũ 0–10 và lưu entrance_grading_model theo học viên. Các điểm lịch sử giữ nguyên; điểm khác thang không được dùng để vượt điều kiện đầu vào.
- Mã KH nội bộ được giữ để liên kết dữ liệu, ẩn khỏi thẻ danh mục.
- Gõ ngày quá khứ hoặc ngày không tồn tại hiện lỗi ngay dưới ô, chặn gửi và xóa giá trị ngày hợp lệ truyền cho form. API tạo lớp cũng chặn ngày quá khứ theo Asia/Ho_Chi_Minh với lý do rõ ràng.
- Đã thử tạo khóa TOEIC đầu vào 500, ngưỡng đạt 550; đăng ký QA với điểm 700; chặn điểm âm, vượt thang, sai bước và thiếu đầu vào. Chỉ áp dụng schema mới trên bản sao QA 33318; cổng 8080 cần restart bằng runner để nhận artifact và migration 55. Không thay số điểm hoặc chứng nhận lịch sử.

## Thống nhất một cổng local — 10/12/2026

- Website sử dụng duy nhất http://localhost:8080, Java PID 13468 sau cập nhật. Frontend và backend mới nhất chạy cùng cổng; dữ liệu chính giữ tại red_english_test trên MySQL local3306.
- Đã sao lưu database và artifact trước cập nhật. Artifact8080 khớp SHA256 bản build mới nhất. Không nhập đè dữ liệu từ assessment_qa.
- Đã đăng nhập thành công cả5vai trò trên8080; đọc danh mục từ API và kiểm tra điểm đầu vào TOEIC10–990/bước5 bằng trình duyệt.
- Đã tắt Java8088. Start-Assessment-QA.ps1 và Start-Completion-Review.ps1 nay gọi Start-Red-English.ps1 để tránh mở lại cổng khác. Các database QA cũ được giữ nguyên.
- Lần sau mở bằng Start-Red-English.ps1; muốn cập nhật build dùng Run-Red-English-Local.ps1 -Restart và nhập mật khẩu MySQL local trực tiếp.
- Đã sửa UTF8 BOM cho runner để Windows PowerShell5.1 đọc tiếng Việt đúng. Chưa push/deploy/migration production.
## Quy tắc thay thế hiện hành — 10/12/2026, bản trình diễn 8080

Phần này thay thế hướng dẫn Test/8088/finalize-test cũ ở các ghi chép phía trên. Bản hiện tại chỉ chạy localhost:8080. Không tự tạo điểm tối đa, không bỏ kiểm tra lịch học hoặc tự cấp chứng nhận qua finalize-test. Endpoint cũ từ chối thao tác này.

Test của Admin điều khiển đồng hồ nghiệp vụ riêng cho lớp có metadata DEMO. Mốc thời gian được tính từ lịch/kỳ thi đã lưu và vẫn kiểm tra quyền, đủ điểm FINAL, chốt, hoàn thành, học phí và chống cấp trùng. Thi thử không bắt buộc và không tham gia điểm cuối khóa của quy chế mới. Lớp thật và dữ liệu lịch sử không được chuyển giờ hoặc tính lại.

Migration56 bổ sung registry dataset, đồng hồ từng lớp, audit chuyển mốc/ghi nhận demo, trigger ngăn trộn đăng ký thật/demo và view loại demo khỏi báo cáo tài chính thật. Không tạo lại bảng nghiệp vụ lớp, học viên hoặc hóa đơn.

Xem [báo cáo đối chiếu Railway và kế hoạch triển khai](RELEASE_READINESS_2026-12-10.md) cùng [hướng dẫn nghiệm thu 8080](LOCAL_DEMO_ACCEPTANCE_8080.md). Bản hiện tại đạt 61 test backend và 23 test frontend; chưa push/deploy/migration production.