# Schema local hiện tại

Nguồn: red_english_release_restore_20261222d. 41 bảng, 5 VIEW. Không phải kiểm kê production.

## account_username_sequence

BASE TABLE; 2 cột; 12 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| prefix | varchar(64) | NO | NULL | PRI |  |
| last_number | bigint | NO | 0 |  |  |

## bien_nhan_thanh_toan

BASE TABLE; 13 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| reference | varchar(100) | NO | NULL | PRI |  |
| order_code | bigint | NO | NULL | MUL | don_thanh_toan.order_code |
| amount | bigint | NO | NULL |  |  |
| reason | varchar(255) | YES | NULL |  |  |
| received_at | timestamp | NO | CURRENT_TIMESTAMP |  |  |
| resolution | varchar(20) | YES | NULL |  |  |
| resolved_by | varchar(36) | YES | NULL | MUL | nhan_vien.id |
| resolved_at | datetime | YES | NULL |  |  |
| target_class_id | varchar(36) | YES | NULL | MUL | lop_hoc.id |
| resolved_invoice_id | varchar(36) | YES | NULL | MUL | hoa_don.id |
| resolution_note | varchar(255) | YES | NULL |  |  |
| adjustment_refund | decimal(15,2) | NO | 0.00 |  |  |
| adjustment_refund_reference | varchar(100) | YES | NULL | UNI |  |

## ca_lam_viec

BASE TABLE; 6 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| employee_id | varchar(36) | NO | NULL | MUL | nhan_vien.id |
| work_day | date | NO | NULL | MUL |  |
| starts | time | NO | NULL |  |  |
| ends | time | NO | NULL |  |  |
| note | varchar(150) | YES | NULL |  |  |

## ca_lam_viec_hang_tuan

BASE TABLE; 7 cột; 16 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| employee_id | varchar(36) | NO | NULL | MUL | nhan_vien.id |
| weekday | tinyint | NO | NULL |  |  |
| effective_from | date | NO | NULL |  |  |
| starts | time | NO | NULL |  |  |
| ends | time | NO | NULL |  |  |
| note | varchar(150) | YES | NULL |  |  |

## cash_handover

BASE TABLE; 14 cột; 2 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| order_code | bigint | NO | NULL | PRI | don_thanh_toan.order_code |
| reported_at | datetime | NO | CURRENT_TIMESTAMP |  |  |
| received_by | varchar(36) | YES | NULL | MUL | nhan_vien.id |
| received_at | datetime | YES | NULL |  |  |
| handed_to | varchar(36) | YES | NULL | MUL | nhan_vien.id |
| handed_at | datetime | YES | NULL |  |  |
| declared_amount | decimal(15,2) | NO | NULL |  |  |
| actual_handed_amount | decimal(15,2) | YES | NULL |  |  |
| legacy_actual_unrecorded | tinyint(1) | NO | 0 |  |  |
| discrepancy_reason | varchar(1000) | YES | NULL |  |  |
| legacy_batch_id | bigint | YES | NULL |  |  |
| legacy_cashbook_entry_id | bigint | YES | NULL |  |  |
| cashbook_recorded_by | varchar(36) | YES | NULL |  |  |
| cashbook_recorded_at | datetime | YES | NULL |  |  |

## cau_hinh_bao_luu

BASE TABLE; 5 cột; 1 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | tinyint | NO | NULL | PRI |  |
| max_elapsed_percent | tinyint | NO | 50 |  |  |
| validity_months | smallint | NO | 6 |  |  |
| max_holds_per_enrollment | tinyint | NO | 1 |  |  |
| updated_at | datetime | NO | CURRENT_TIMESTAMP |  |  |

## chung_chi

BASE TABLE; 13 cột; 4 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| certificate_number | bigint | NO | NULL | UNI |  |
| verification_token | varchar(36) | NO | NULL | UNI |  |
| student_id | varchar(36) | NO | NULL | MUL | hoc_vien.id |
| course_id | varchar(36) | NO | NULL | MUL | khoa_hoc.id |
| student_name | varchar(150) | NO | NULL |  |  |
| course_name | varchar(150) | NO | NULL |  |  |
| final_score | decimal(5,2) | NO | NULL |  |  |
| attendance_percent | decimal(5,2) | NO | NULL |  |  |
| issued_at | datetime | NO | CURRENT_TIMESTAMP |  |  |
| issued_by | varchar(36) | NO | NULL | MUL | nhan_vien.id |
| pdf | mediumblob | YES | NULL |  |  |
| grading_model | varchar(12) | NO | LEGACY |  |  |

## class_business_time

VIEW; 2 cột; 5 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| class_id | varchar(36) | NO | NULL |  |  |
| business_now | datetime | YES | NULL |  |  |

## dang_ky_hoc

BASE TABLE; 12 cột; 13 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| student_id | varchar(36) | NO | NULL | MUL | hoc_vien.id |
| class_id | varchar(36) | YES | NULL | MUL | lop_hoc.id |
| registered_at | datetime | NO | CURRENT_TIMESTAMP |  |  |
| applied_tuition | decimal(15,2) | NO | NULL |  |  |
| status | varchar(30) | NO | CONFIRMED |  |  |
| course_priced | tinyint(1) | NO | 0 |  |  |
| preferred_shift | varchar(10) | YES | NULL |  |  |
| course_id | varchar(36) | YES | NULL | MUL | khoa_hoc.id |
| preferred_sessions | tinyint | YES | NULL |  |  |
| preferred_days | varchar(13) | YES | NULL |  |  |
| preference_note | varchar(500) | YES | NULL |  |  |

## dang_ky_thi_thu

BASE TABLE; 5 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| exam_id | varchar(36) | NO | NULL | PRI | dot_thi_thu.id |
| student_id | varchar(36) | NO | NULL | PRI | hoc_vien.id |
| registered_at | datetime | NO | CURRENT_TIMESTAMP |  |  |
| components | json | YES | NULL |  |  |
| score | decimal(5,2) | YES | NULL |  |  |

## diem_danh

BASE TABLE; 3 cột; 266 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| lesson_id | varchar(36) | NO | NULL | PRI | lich_hoc.id |
| enrollment_id | varchar(36) | NO | NULL | PRI | dang_ky_hoc.id |
| attendance_status | varchar(10) | NO | NULL |  |  |

## diem_thi

BASE TABLE; 7 cột; 6 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| exam_id | varchar(36) | NO | NULL | PRI | lich_thi.id |
| enrollment_id | varchar(36) | NO | NULL | PRI | dang_ky_hoc.id |
| score | decimal(5,2) | NO | NULL |  |  |
| listening | decimal(5,2) | YES | NULL |  |  |
| reading_score | decimal(5,2) | YES | NULL |  |  |
| writing | decimal(3,1) | YES | NULL |  |  |
| speaking | decimal(3,1) | YES | NULL |  |  |

## don_thanh_toan

BASE TABLE; 24 cột; 16 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| order_code | bigint | NO | NULL | PRI |  |
| display_number | bigint unsigned | NO | NULL | UNI |  |
| student_id | varchar(36) | NO | NULL | MUL | hoc_vien.id |
| class_id | varchar(36) | YES | NULL | MUL | lop_hoc.id |
| amount | int | NO | NULL |  |  |
| link_id | varchar(64) | YES | NULL |  |  |
| checkout_url | varchar(512) | YES | NULL |  |  |
| invoice_id | varchar(36) | YES | NULL | MUL | hoa_don.id |
| status | varchar(30) | NO | PENDING | MUL |  |
| created_at | timestamp | NO | CURRENT_TIMESTAMP |  |  |
| provider | varchar(10) | NO | PAYOS | MUL |  |
| receiving_account | varchar(50) | YES | NULL |  |  |
| tuition_amount | int | NO | NULL |  |  |
| discount_amount | int | NO | 0 |  |  |
| coupon_id | varchar(36) | YES | NULL | MUL | ma_giam_gia.id |
| coupon_code | varchar(30) | YES | NULL |  |  |
| preferred_shift | varchar(10) | YES | NULL |  |  |
| preferred_days | varchar(13) | YES | NULL |  |  |
| created_by_staff_id | varchar(36) | YES | NULL | MUL | nhan_vien.id |
| course_id | varchar(36) | YES | NULL | MUL | khoa_hoc.id |
| auto_place | tinyint(1) | NO | 0 |  |  |
| checkout_expires_at | datetime(6) | YES | NULL |  |  |
| transfer_reported_at | datetime(6) | YES | NULL |  |  |
| retention_credit_applied | int | NO | 0 |  |  |

## dot_thi_thu

BASE TABLE; 12 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| course_id | varchar(36) | NO | NULL | MUL | khoa_hoc.id |
| teacher_id | varchar(36) | NO | NULL | MUL | nhan_vien.id |
| room_id | varchar(36) | NO | NULL | MUL | phong_hoc.id |
| title | varchar(150) | NO | NULL |  |  |
| capacity | int | NO | NULL |  |  |
| grading_model | enum('GENERAL_10','TOEIC_LR','IELTS') | NO | NULL |  |  |
| opens_at | datetime | NO | NULL |  |  |
| closes_at | datetime | NO | NULL |  |  |
| starts_at | datetime | NO | NULL |  |  |
| ends_at | datetime | NO | NULL |  |  |
| published_at | datetime | YES | NULL |  |  |

## gia_tri_bao_luu

BASE TABLE; 10 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| source_enrollment_id | varchar(36) | NO | NULL | UNI | dang_ky_hoc.id |
| source_request_id | varchar(36) | NO | NULL | UNI | yeu_cau_hoc_vien.id |
| student_id | varchar(36) | NO | NULL | MUL | hoc_vien.id |
| original_paid | decimal(15,2) | NO | NULL |  |  |
| original_value | decimal(15,2) | NO | NULL |  |  |
| remaining_value | decimal(15,2) | NO | NULL |  |  |
| expires_at | datetime | NO | NULL |  |  |
| status | varchar(16) | NO | AVAILABLE |  |  |
| created_at | datetime | NO | CURRENT_TIMESTAMP |  |  |

## giao_dich

BASE TABLE; 8 cột; 13 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| invoice_id | varchar(36) | NO | NULL | MUL | hoa_don.id |
| collected_by | varchar(36) | YES | NULL | MUL | nhan_vien.id |
| amount | decimal(15,2) | NO | NULL |  |  |
| paid_at | datetime | NO | CURRENT_TIMESTAMP |  |  |
| method | varchar(20) | NO | NULL |  |  |
| reference_code | varchar(100) | NO | NULL | UNI |  |
| status | varchar(20) | NO | NULL |  |  |

## hoa_don

BASE TABLE; 13 cột; 13 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| student_id | varchar(36) | NO | NULL | MUL | hoc_vien.id |
| enrollment_id | varchar(36) | NO | NULL | UNI | dang_ky_hoc.id |
| tuition_amount | decimal(15,2) | NO | NULL |  |  |
| legacy_detail_id | varchar(36) | YES | NULL | UNI |  |
| created_at | datetime | NO | CURRENT_TIMESTAMP |  |  |
| discount | decimal(15,2) | NO | 0.00 |  |  |
| total_due | decimal(15,2) | NO | NULL |  |  |
| total_paid | decimal(15,2) | NO | 0.00 |  |  |
| status | varchar(20) | NO | UNPAID |  |  |
| invoice_number | bigint | NO | NULL | UNI |  |
| voucher_id | varchar(36) | YES | NULL | MUL | ma_giam_gia.id |
| retention_credit_applied | decimal(15,2) | NO | 0.00 |  |  |

## hoan_tien

BASE TABLE; 8 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| request_id | varchar(36) | NO | NULL | UNI | yeu_cau_hoc_vien.id |
| invoice_id | varchar(36) | NO | NULL | MUL | hoa_don.id |
| amount | decimal(15,2) | NO | NULL |  |  |
| employee_id | varchar(36) | NO | NULL | MUL | nhan_vien.id |
| note | varchar(1000) | NO | NULL |  |  |
| created_at | datetime | NO | CURRENT_TIMESTAMP |  |  |
| method | varchar(20) | NO | BANK_TRANSFER |  |  |

## hoc_vien

BASE TABLE; 8 cột; 10 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| user_id | varchar(36) | NO | NULL | UNI | nguoi_dung.id |
| student_code | varchar(30) | NO | NULL | UNI |  |
| entrance_score | decimal(5,2) | YES | NULL |  |  |
| enrollment_date | date | YES | NULL |  |  |
| status | varchar(20) | NO | ACTIVE |  |  |
| entrance_grading_model | varchar(12) | NO | GENERAL_10 |  |  |
| reporting_excluded | tinyint(1) | NO | 0 |  |  |

## ket_qua_cuoi_khoa

BASE TABLE; 12 cột; 4 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| enrollment_id | varchar(36) | NO | NULL | PRI | dang_ky_hoc.id |
| course_id | varchar(36) | NO | NULL | MUL | khoa_hoc.id |
| duration_hours | int | NO | NULL |  |  |
| final_score | decimal(5,2) | NO | NULL |  |  |
| attended_lessons | int | NO | NULL |  |  |
| total_lessons | int | NO | NULL |  |  |
| attendance_percent | decimal(5,2) | NO | NULL |  |  |
| pass_score | decimal(5,2) | NO | NULL |  |  |
| minimum_attendance | decimal(5,2) | NO | NULL |  |  |
| decision | varchar(20) | NO | NULL |  |  |
| finalized_by | varchar(36) | NO | NULL | MUL | nhan_vien.id |
| finalized_at | datetime | NO | CURRENT_TIMESTAMP |  |  |

## khoa_hoc

BASE TABLE; 12 cột; 12 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| name | varchar(150) | NO | NULL | UNI |  |
| description | text | YES | NULL |  |  |
| status | varchar(20) | NO | ACTIVE |  |  |
| tuition | decimal(15,2) | YES | NULL |  |  |
| course_code | varchar(30) | YES | NULL | UNI |  |
| duration_hours | int | YES | NULL |  |  |
| entry_score | decimal(5,2) | YES | NULL |  |  |
| pass_score | decimal(5,2) | YES | NULL |  |  |
| catalog_listed | tinyint(1) | NO | 1 |  |  |
| grading_model | varchar(12) | NO | GENERAL_10 |  |  |
| learning_target | varchar(200) | YES | NULL |  |  |

## legacy_coupon_scope_archive

BASE TABLE; 5 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| coupon_id | varchar(36) | NO | NULL | MUL |  |
| source_kind | varchar(12) | NO | NULL |  |  |
| course_id | varchar(36) | YES | NULL |  |  |
| all_courses | tinyint(1) | YES | NULL |  |  |
| archived_at | datetime | NO | CURRENT_TIMESTAMP |  |  |

## lich_hoc

BASE TABLE; 8 cột; 79 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| class_id | varchar(36) | NO | NULL | MUL | lop_hoc.id |
| room_id | varchar(36) | NO | NULL | MUL | phong_hoc.id |
| lesson_date | date | NO | NULL |  |  |
| start_time | time | NO | NULL |  |  |
| end_time | time | NO | NULL |  |  |
| status | varchar(20) | NO | SCHEDULED |  |  |
| booked_by | varchar(36) | YES | NULL | MUL | nhan_vien.id |

## lich_su_xep_lop

BASE TABLE; 7 cột; 3 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | bigint | NO | NULL | PRI |  |
| enrollment_id | varchar(36) | NO | NULL | MUL | dang_ky_hoc.id |
| from_class_id | varchar(36) | YES | NULL | MUL | lop_hoc.id |
| to_class_id | varchar(36) | YES | NULL | MUL | lop_hoc.id |
| employee_id | varchar(36) | NO | NULL | MUL | nhan_vien.id |
| action | varchar(12) | NO | NULL |  |  |
| performed_at | datetime(6) | NO | CURRENT_TIMESTAMP(6) |  |  |

## lich_thi

BASE TABLE; 10 cột; 6 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| class_id | varchar(36) | NO | NULL | MUL | lop_hoc.id |
| title | varchar(150) | NO | NULL |  |  |
| starts_at | datetime | NO | NULL |  |  |
| ends_at | datetime | NO | NULL |  |  |
| room | varchar(100) | NO | NULL |  |  |
| exam_format | varchar(10) | NO | ONSITE |  |  |
| invigilator_id | varchar(36) | YES | NULL | MUL | nhan_vien.id |
| grade_weight | decimal(6,2) | NO | 1.00 |  |  |
| exam_kind | enum('MIDTERM','FINAL','QUIZ','LEGACY_MOCK') | YES | NULL |  |  |

## lop_hoc

BASE TABLE; 24 cột; 5 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| course_id | varchar(36) | NO | NULL | MUL | khoa_hoc.id |
| class_name | varchar(150) | YES | NULL |  |  |
| class_sequence | int | YES | NULL |  |  |
| tuition | decimal(15,2) | YES | NULL |  |  |
| duration_hours | int | YES | NULL |  |  |
| offering_status | varchar(20) | YES | NULL |  |  |
| teacher_id | varchar(36) | NO | NULL | MUL | nhan_vien.id |
| class_code | varchar(30) | NO | NULL | UNI |  |
| start_date | date | NO | NULL |  |  |
| end_date | date | NO | NULL |  |  |
| max_students | int | NO | NULL |  |  |
| status | varchar(20) | NO | OPEN |  |  |
| completion_pass_score | decimal(5,2) | NO | 5.00 |  |  |
| completion_attendance | decimal(5,2) | NO | 80.00 |  |  |
| finalized_at | datetime | YES | NULL |  |  |
| finalized_by | varchar(36) | YES | NULL | MUL | nhan_vien.id |
| grading_model | varchar(12) | NO | LEGACY |  |  |
| submitted_at | datetime | YES | NULL |  |  |
| reviewed_at | datetime | YES | NULL |  |  |
| reviewed_by | varchar(36) | YES | NULL | MUL | nhan_vien.id |
| learning_target | varchar(200) | YES | NULL |  |  |
| midterm_weight | decimal(5,2) | NO | 30.00 |  |  |
| final_only | tinyint(1) | NO | 0 |  |  |

## lop_hoc_code_sequence

BASE TABLE; 2 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| code_prefix | varchar(20) | NO | NULL | PRI |  |
| next_number | bigint | NO | 0 |  |  |

## luot_dung_ma

BASE TABLE; 5 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| coupon_id | varchar(36) | NO | NULL | PRI | ma_giam_gia.id |
| student_id | varchar(36) | NO | NULL | PRI | hoc_vien.id |
| order_code | bigint | NO | NULL | UNI | don_thanh_toan.order_code |
| invoice_id | varchar(36) | NO | NULL | UNI | hoa_don.id |
| used_at | datetime | NO | CURRENT_TIMESTAMP |  |  |

## ma_giam_gia

BASE TABLE; 10 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| code | varchar(30) | NO | NULL | UNI |  |
| name | varchar(100) | NO | NULL |  |  |
| amount | int | NO | NULL |  |  |
| starts_at | datetime | NO | NULL |  |  |
| expires_at | datetime | NO | NULL |  |  |
| max_uses | int | YES | 1 |  |  |
| status | varchar(10) | NO | NULL |  |  |
| discount_type | enum('FIXED_AMOUNT','PERCENTAGE') | NO | FIXED_AMOUNT |  |  |
| max_discount | int | YES | NULL |  |  |

## ma_giam_gia_code_sequence

BASE TABLE; 2 cột; 1 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| sequence_id | tinyint unsigned | NO | NULL | PRI |  |
| last_code_number | bigint unsigned | NO | NULL |  |  |

## ma_nhan_vien_tu_tang

BASE TABLE; 1 cột; 11 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | bigint | NO | NULL | PRI |  |

## nguoi_dung

BASE TABLE; 7 cột; 22 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| full_name | varchar(150) | NO | NULL |  |  |
| birth_date | date | YES | NULL |  |  |
| gender | varchar(20) | YES | NULL |  |  |
| identity_number | varchar(20) | YES | NULL | UNI |  |
| phone | varchar(20) | YES | NULL | MUL |  |
| email | varchar(254) | YES | NULL | MUL |  |

## nhan_vien

BASE TABLE; 10 cột; 12 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| user_id | varchar(36) | NO | NULL | UNI | nguoi_dung.id |
| employee_code | varchar(30) | NO | NULL | UNI |  |
| position | varchar(100) | YES | NULL |  |  |
| specialization | varchar(255) | YES | NULL |  |  |
| biography | text | YES | NULL |  |  |
| hire_date | date | YES | NULL |  |  |
| deleted | tinyint(1) | NO | 0 |  |  |
| status | varchar(20) | NO | ACTIVE |  |  |
| qualifications | varchar(255) | YES | NULL |  |  |

## password_reset

BASE TABLE; 5 cột; 8 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| account_id | varchar(36) | NO | NULL | PRI | tai_khoan.id |
| token_hash | char(64) | NO | NULL | UNI |  |
| created_at | datetime(6) | NO | CURRENT_TIMESTAMP(6) |  |  |
| expires_at | datetime(6) | NO | NULL |  |  |
| used_at | datetime | YES | NULL |  |  |

## phong_hoc

BASE TABLE; 4 cột; 10 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| name | varchar(100) | NO | NULL | UNI |  |
| capacity | int | NO | NULL |  |  |
| status | varchar(20) | NO | AVAILABLE |  |  |

## report_bien_nhan

VIEW; 13 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| reference | varchar(100) | NO | NULL |  |  |
| order_code | bigint | NO | NULL |  |  |
| amount | bigint | NO | NULL |  |  |
| reason | varchar(255) | YES | NULL |  |  |
| received_at | timestamp | NO | CURRENT_TIMESTAMP |  |  |
| resolution | varchar(20) | YES | NULL |  |  |
| resolved_by | varchar(36) | YES | NULL |  |  |
| resolved_at | datetime | YES | NULL |  |  |
| target_class_id | varchar(36) | YES | NULL |  |  |
| resolved_invoice_id | varchar(36) | YES | NULL |  |  |
| resolution_note | varchar(255) | YES | NULL |  |  |
| adjustment_refund | decimal(15,2) | NO | 0.00 |  |  |
| adjustment_refund_reference | varchar(100) | YES | NULL |  |  |

## report_giao_dich

VIEW; 8 cột; 5 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL |  |  |
| invoice_id | varchar(36) | NO | NULL |  |  |
| collected_by | varchar(36) | YES | NULL |  |  |
| amount | decimal(15,2) | NO | NULL |  |  |
| paid_at | datetime | NO | CURRENT_TIMESTAMP |  |  |
| method | varchar(20) | NO | NULL |  |  |
| reference_code | varchar(100) | NO | NULL |  |  |
| status | varchar(20) | NO | NULL |  |  |

## report_hoan_tien

VIEW; 8 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL |  |  |
| request_id | varchar(36) | NO | NULL |  |  |
| invoice_id | varchar(36) | NO | NULL |  |  |
| amount | decimal(15,2) | NO | NULL |  |  |
| employee_id | varchar(36) | NO | NULL |  |  |
| note | varchar(1000) | NO | NULL |  |  |
| created_at | datetime | NO | CURRENT_TIMESTAMP |  |  |
| method | varchar(20) | NO | BANK_TRANSFER |  |  |

## report_sepay

VIEW; 11 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| reference | varchar(100) | NO | NULL |  |  |
| transaction_id | bigint | NO | NULL |  |  |
| fingerprint | char(64) | NO | NULL |  |  |
| receiving_account | varchar(50) | NO | NULL |  |  |
| transfer_type | varchar(10) | NO | NULL |  |  |
| amount | bigint | NO | NULL |  |  |
| payment_code | varchar(50) | YES | NULL |  |  |
| content | varchar(2000) | YES | NULL |  |  |
| bank_reference | varchar(100) | YES | NULL |  |  |
| status | varchar(20) | NO | RECEIVED |  |  |
| received_at | datetime | NO | CURRENT_TIMESTAMP |  |  |

## sepay_su_kien

BASE TABLE; 12 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| reference | varchar(100) | NO | NULL | PRI |  |
| transaction_id | bigint | NO | NULL |  |  |
| fingerprint | char(64) | NO | NULL |  |  |
| receiving_account | varchar(50) | NO | NULL |  |  |
| transfer_type | varchar(10) | NO | NULL |  |  |
| amount | bigint | NO | NULL |  |  |
| payment_code | varchar(50) | YES | NULL |  |  |
| content | varchar(2000) | YES | NULL |  |  |
| bank_reference | varchar(100) | YES | NULL |  |  |
| status | varchar(20) | NO | RECEIVED | MUL |  |
| received_at | datetime | NO | CURRENT_TIMESTAMP |  |  |
| reporting_excluded | tinyint(1) | NO | 0 |  |  |

## su_dung_bao_luu

BASE TABLE; 7 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| retention_id | varchar(36) | NO | NULL | MUL | gia_tri_bao_luu.id |
| request_id | varchar(36) | NO | NULL | UNI | yeu_cau_hoc_vien.id |
| target_enrollment_id | varchar(36) | NO | NULL | UNI | dang_ky_hoc.id |
| target_invoice_id | varchar(36) | NO | NULL | MUL | hoa_don.id |
| amount | decimal(15,2) | NO | NULL |  |  |
| created_at | datetime | NO | CURRENT_TIMESTAMP |  |  |

## tai_khoan

BASE TABLE; 10 cột; 22 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| user_id | varchar(36) | NO | NULL | UNI | nguoi_dung.id |
| username | varchar(100) | NO | NULL | UNI |  |
| password_hash | varchar(255) | NO | NULL |  |  |
| status | varchar(20) | NO | ACTIVE |  |  |
| last_login | datetime | YES | NULL |  |  |
| auth_version | bigint | NO | 0 |  |  |
| failed_login_count | int | NO | 0 |  |  |
| lock_reason | varchar(20) | YES | NULL |  |  |
| is_first_login | tinyint(1) | NO | 0 |  |  |

## tai_khoan_vai_tro

BASE TABLE; 3 cột; 28 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| account_id | varchar(36) | NO | NULL | PRI | tai_khoan.id |
| role_id | varchar(36) | NO | NULL | PRI | vai_tro.id |
| assigned_at | datetime | NO | CURRENT_TIMESTAMP |  |  |

## thong_bao

BASE TABLE; 8 cột; 23 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | bigint | NO | NULL | PRI |  |
| recipient_user_id | varchar(36) | NO | NULL | MUL | nguoi_dung.id |
| event_key | varchar(64) | NO | NULL |  |  |
| type | varchar(32) | NO | ACTIVITY |  |  |
| message | varchar(500) | NO | NULL |  |  |
| href | varchar(80) | YES | NULL |  |  |
| created_at | datetime | NO | CURRENT_TIMESTAMP |  |  |
| read_at | datetime | YES | NULL |  |  |

## vai_tro

BASE TABLE; 3 cột; 5 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| name | varchar(100) | NO | NULL | UNI |  |
| description | varchar(500) | YES | NULL |  |  |

## yeu_cau_hoc_vien

BASE TABLE; 18 cột; 0 dòng.

| Thuộc tính | Kiểu | NULL | Mặc định | Khóa | FK |
|---|---|---|---|---|---|
| id | varchar(36) | NO | NULL | PRI |  |
| enrollment_id | varchar(36) | NO | NULL | MUL | dang_ky_hoc.id |
| kind | varchar(10) | NO | NULL |  |  |
| reason | varchar(1000) | NO | NULL |  |  |
| status | varchar(20) | NO | PENDING | MUL |  |
| created_at | datetime | NO | CURRENT_TIMESTAMP |  |  |
| reviewed_by | varchar(36) | YES | NULL | MUL | nhan_vien.id |
| reviewed_at | datetime | YES | NULL |  |  |
| review_note | varchar(1000) | YES | NULL |  |  |
| paid_amount | decimal(15,2) | YES | NULL |  |  |
| remaining_value | decimal(15,2) | YES | NULL |  |  |
| total_lessons | int | YES | NULL |  |  |
| elapsed_lessons | int | YES | NULL |  |  |
| pending_enrollment | varchar(36) | YES | NULL | UNI |  |
| source_class_id | varchar(36) | YES | NULL | MUL | lop_hoc.id |
| target_class_id | varchar(36) | YES | NULL | MUL | lop_hoc.id |
| retention_id | varchar(36) | YES | NULL | MUL | gia_tri_bao_luu.id |
| target_course_id | varchar(36) | YES | NULL | MUL | khoa_hoc.id |
