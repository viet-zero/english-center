# Bảo lưu học phí và học trở lại

## Quy tắc nghiệp vụ

- Một đăng ký chỉ có một yêu cầu `PENDING`; khóa duy nhất `pending_enrollment` trong `yeu_cau_hoc_vien` vẫn là chốt chống gửi đồng thời.
- Học phí phải thanh toán đủ và đã đối soát tiền thực thu. Chỉ tiếp nhận bảo lưu khi số buổi đã kết thúc không vượt `cau_hinh_bao_luu.max_elapsed_percent` (mặc định 50%). Giá trị được tính bằng tiền thực đóng nhân số buổi còn lại chia tổng số buổi, làm tròn xuống đến đồng.
- Mỗi đăng ký nguồn chỉ có một dòng `gia_tri_bao_luu` nhờ `uq_retention_source_enrollment`. Hạn dùng mặc định 6 tháng, lấy từ cấu hình; bảo lưu không tạo phiếu chi hay giao dịch hoàn tiền.
- Học viên gửi yêu cầu học lại trên số dư còn hạn, có thể chọn khóa gốc hoặc khóa khác. Đào tạo chọn lớp. Backend khóa sổ số dư, lớp và yêu cầu trong transaction; kiểm tra khóa/lớp đang nhận, lịch lớp, sức chứa và trùng lịch trước khi tạo order/hóa đơn.
- Phần dùng ghi trong `su_dung_bao_luu` và cột điều chỉnh riêng trên hóa đơn, dòng hóa đơn và order. Khoản phải thu mới chỉ bằng phần còn thiếu; chỉ khi thu tiền thật mới ghi `giao_dich`. Phần dư tiếp tục nằm ở số dư nguồn đến ngày hết hạn.
- Các lần dùng cùng một yêu cầu không lặp được (`uq_retention_use_request`); mỗi lần dùng có một đăng ký/hóa đơn đích riêng. `FOR UPDATE` trên sổ bảo lưu ngăn hai yêu cầu đồng thời trừ cùng số dư. Hóa đơn cũ và giao dịch cũ được giữ nguyên.

## ERD phần bảo lưu

~~~mermaid
erDiagram
    DANG_KY_HOC_PHAN ||--o{ YEU_CAU_HOC_VIEN : yeu_cau
    DANG_KY_HOC_PHAN ||--o| GIA_TRI_BAO_LUU : toi_da_mot_so_du
    YEU_CAU_HOC_VIEN ||--o| GIA_TRI_BAO_LUU : tao_so_du
    HOC_VIEN ||--o{ GIA_TRI_BAO_LUU : so_huu
    GIA_TRI_BAO_LUU ||--o{ SU_DUNG_BAO_LUU : ghi_no
    YEU_CAU_HOC_VIEN ||--o| SU_DUNG_BAO_LUU : duyet_mot_lan
    DANG_KY_HOC_PHAN ||--o| SU_DUNG_BAO_LUU : dang_ky_dich
    HOA_DON ||--o| SU_DUNG_BAO_LUU : hoa_don_dich
    KHOA_HOC ||--o{ YEU_CAU_HOC_VIEN : khoa_dich
    LOP_HOC ||--o{ YEU_CAU_HOC_VIEN : lop_dich
    CAU_HINH_BAO_LUU {
      tinyint id PK
      tinyint max_elapsed_percent
      smallint validity_months
      tinyint max_holds_per_enrollment
    }
    GIA_TRI_BAO_LUU {
      varchar id PK
      varchar source_enrollment_id UK
      varchar source_request_id UK
      decimal original_paid
      decimal original_value
      decimal remaining_value
      datetime expires_at
      varchar status
    }
    SU_DUNG_BAO_LUU {
      varchar id PK
      varchar retention_id FK
      varchar request_id UK
      varchar target_enrollment_id UK
      varchar target_invoice_id FK
      decimal amount
    }
~~~

## API

- Học viên: `GET /api/academics/student/retention-credits`, `GET /api/academics/student/retention-credits/{id}/courses`, `POST /api/academics/student/resume-requests`.
- Đào tạo: `GET /api/training/student-requests`, `GET /api/training/student-requests/{id}/classes`, `PUT /api/training/student-requests/{id}` với `targetClassId` khi duyệt học lại.
- Kế toán: `GET /api/accounting/retention-credits` (chỉ role `ACCOUNTANT`), theo dõi số dư, khoản đã đối trừ và phải thu hóa đơn.
- Hàng chờ đào tạo dùng bộ đếm yêu cầu đang PENDING; sự kiện gửi yêu cầu được ghi vào chuông với event key riêng, việc đọc chuông không đổi trạng thái nghiệp vụ.

## Migration và nghiệm thu

Migration `54-course-retention-credit.sql` tạo cấu hình, sổ số dư, sổ sử dụng, các cột điều chỉnh hóa đơn/order và chuyển các yêu cầu bảo lưu đã duyệt sang sổ mới. Chạy migration chỉ trên schema local/QA sau khi kiểm tra tên database; không chạy trên production. Migration DDL có implicit commit trên MySQL.

Đã biên dịch backend; bộ test backend không cần DB có 48 test đạt, 0 lỗi và 2 test MySQL bị skip. Frontend có 23 test đạt và Vite build thành công. Full Spring context và nghiệm thu trình duyệt chưa chạy được: không có listener MySQL trên các cổng local QA đã cho phép (3306, 33317, 33318) hoặc app local. Vì vậy migration 54 chưa được áp dụng, chưa tạo QA fixture và chưa chụp ảnh trình duyệt. Sau khi DB local QA hoạt động, cần áp dụng migration tại schema test rồi chạy lại các kịch bản hết hạn, số dư, thu chênh lệch, sức chứa, trùng lịch, đồng thời chụp giao diện thực tế. Không chạy migration, seed dữ liệu hoặc thao tác thanh toán trên Railway production.
