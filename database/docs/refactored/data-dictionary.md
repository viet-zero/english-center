# Từ điển dữ liệu Red English (schema sau M57)

Schema: `red_english_refactor_20261212114623260` · 47 bảng vật lý · 5 VIEW · tạo lúc 2026-12-12 11:48:34 +08:00
Số dòng là COUNT(*) trực tiếp trên từng đối tượng trong schema đã migrate. Backend usage được dò tĩnh trong Java; nó thể hiện tham chiếu mã nguồn, không thay thế kiểm thử runtime.

## `lop_hoc_code_sequence`

- Nhóm: Bảng kỹ thuật cấp mã. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Bộ đếm tạo mã lớp.
- Khóa chính: `code_prefix`.
- Khóa ngoại: ``: `` → `.`.
- Index: UNIQUE `PRIMARY`(`code_prefix`).
- Tệp migration có tham chiếu tên bảng: 40-class-code-sequence.
- DDL tĩnh nhận diện được: 40-class-code-sequence (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\CourseService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `code_prefix` | `varchar(20)` | NO | `Ôêà` | PRI |  |  |
| `next_number` | `bigint` | NO | `0` |  |  |  |

## `ma_giam_gia_code_sequence`

- Nhóm: Bảng kỹ thuật cấp mã. Loại: BASE TABLE. Dòng: 1.
- Chức năng: Bộ đếm tạo mã giảm giá.
- Khóa chính: `sequence_id`.
- Khóa ngoại: ``: `` → `.`.
- Index: UNIQUE `PRIMARY`(`sequence_id`).
- Tệp migration có tham chiếu tên bảng: 41-generated-discount-codes.
- DDL tĩnh nhận diện được: 41-generated-discount-codes (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\CouponService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `sequence_id` | `tinyint unsigned` | NO | `Ôêà` | PRI |  |  |
| `last_code_number` | `bigint unsigned` | NO | `Ôêà` |  |  |  |

## `ma_nhan_vien_tu_tang`

- Nhóm: Bảng kỹ thuật cấp mã. Loại: BASE TABLE. Dòng: 3.
- Chức năng: Bộ đếm cấp mã nhân viên dễ đọc, an toàn khi có giao dịch đồng thời.
- Khóa chính: `id`.
- Khóa ngoại: ``: `` → `.`.
- Index: UNIQUE `PRIMARY`(`id`).
- Tệp migration có tham chiếu tên bảng: không tìm thấy.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\CreateUserService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `bigint` | NO | `Ôêà` | PRI | auto_increment |  |

## `dang_ky_hoc`

- Nhóm: Đào tạo. Loại: BASE TABLE. Dòng: 5.
- Chức năng: Đăng ký khóa học của học viên; lớp có thể được gán sau.
- Khóa chính: `id`.
- Khóa ngoại: `dang_ky_hoc_ibfk_1`: `student_id` → `hoc_vien.id`; `dang_ky_hoc_ibfk_2`: `class_id` → `lop_hoc.id`; `fk_enrollment_course`: `course_id` → `khoa_hoc.id`.
- Index: INDEX `fk_enrollment_course`(`course_id`); INDEX `idx_class_status`(`class_id,status`); UNIQUE `PRIMARY`(`id`); UNIQUE `student_id`(`student_id,class_id`).
- Tệp migration có tham chiếu tên bảng: 38-placement-audit, 54-course-retention-credit, 56-demo-business-time, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 38-placement-audit (ALTER TABLE), 57-simplify-course-finance-workflows (RENAME TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\ExamManagementController.java, src\main\java\vn\edu\center\controller\ManagementCatalogController.java, src\main\java\vn\edu\center\controller\MockExamController.java, src\main\java\vn\edu\center\controller\TimetableController.java, src\main\java\vn\edu\center\entity\Enrollment.java, src\main\java\vn\edu\center\repository\CourseRepository.java, src\main\java\vn\edu\center\repository\EnrollmentRepository.java, src\main\java\vn\edu\center\repository\InvoiceRepository.java, src\main\java\vn\edu\center\service\AcademicService.java, src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\BusinessTimeService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\EnrollmentService.java, src\main\java\vn\edu\center\service\NotificationService.java, src\main\java\vn\edu\center\service\RoomSchedulingService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java, src\main\java\vn\edu\center\service\StudentRequestService.java, src\main\java\vn\edu\center\service\WorkQueueService.java.
- CHECK: chk_enrollment_class_or_course: ((`class_id` is not null) or (`course_id` is not null)); chk_enrollment_status: (`status` in (_utf8mb4\'PENDING_PAYMENT\',_utf8mb4\'PAID_PENDING_ASSIGNMENT\',_utf8mb4\'CONFIRMED\',_utf8mb4\'CANCELLED\',_utf8mb4\'COMPLETED\',_utf8mb4\'ON_HOLD\',_utf8mb4\'FAILED\')); dang_ky_hoc_chk_1: (`applied_tuition` >= 0); dang_ky_hoc_chk_2: (`preferred_shift` in (_utf8mb4\'MORNING\',_utf8mb4\'AFTERNOON\',_utf8mb4\'EVENING\')); dang_ky_hoc_chk_3: (`preferred_sessions` between 1 and 7)

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `student_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `class_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `registered_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `applied_tuition` | `decimal(15,2)` | NO | `Ôêà` |  |  |  |
| `status` | `varchar(30)` | NO | `CONFIRMED` |  |  |  |
| `course_priced` | `tinyint(1)` | NO | `0` |  |  |  |
| `preferred_shift` | `varchar(10)` | YES | `Ôêà` |  |  |  |
| `course_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `preferred_sessions` | `tinyint` | YES | `Ôêà` |  |  |  |
| `preferred_days` | `varchar(13)` | YES | `Ôêà` |  |  |  |
| `preference_note` | `varchar(500)` | YES | `Ôêà` |  |  |  |

## `dang_ky_thi_thu`

- Nhóm: Đào tạo. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Bảng lưu thông tin dang ky thi thu theo schema thực tế.
- Khóa chính: `exam_id,student_id`.
- Khóa ngoại: `dang_ky_thi_thu_ibfk_1`: `exam_id` → `dot_thi_thu.id`; `dang_ky_thi_thu_ibfk_2`: `student_id` → `hoc_vien.id`.
- Index: UNIQUE `PRIMARY`(`exam_id,student_id`); INDEX `student_id`(`student_id`).
- Tệp migration có tham chiếu tên bảng: 43-course-mock-exams.
- DDL tĩnh nhận diện được: 43-course-mock-exams (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\MockExamController.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `exam_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `student_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `registered_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `components` | `json` | YES | `Ôêà` |  |  |  |
| `score` | `decimal(5,2)` | YES | `Ôêà` |  |  |  |

## `diem_danh`

- Nhóm: Đào tạo. Loại: BASE TABLE. Dòng: 2.
- Chức năng: Điểm danh học viên theo buổi học.
- Khóa chính: `lesson_id,enrollment_id`.
- Khóa ngoại: `diem_danh_ibfk_1`: `lesson_id` → `lich_hoc.id`; `diem_danh_ibfk_2`: `enrollment_id` → `dang_ky_hoc.id`.
- Index: INDEX `enrollment_id`(`enrollment_id`); UNIQUE `PRIMARY`(`lesson_id,enrollment_id`).
- Tệp migration có tham chiếu tên bảng: không tìm thấy.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\repository\InvoiceRepository.java, src\main\java\vn\edu\center\service\AcademicService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java, src\main\java\vn\edu\center\service\WorkQueueService.java.
- CHECK: diem_danh_chk_1: (`attendance_status` in (_cp850\'PRESENT\',_cp850\'ABSENT\',_cp850\'LATE\',_cp850\'EXCUSED\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `lesson_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `enrollment_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `attendance_status` | `varchar(10)` | NO | `Ôêà` |  |  |  |

## `dot_thi_thu`

- Nhóm: Đào tạo. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Bảng lưu thông tin dot thi thu theo schema thực tế.
- Khóa chính: `id`.
- Khóa ngoại: `dot_thi_thu_ibfk_1`: `course_id` → `khoa_hoc.id`; `dot_thi_thu_ibfk_2`: `teacher_id` → `nhan_vien.id`; `dot_thi_thu_ibfk_3`: `room_id` → `phong_hoc.id`.
- Index: INDEX `course_id`(`course_id,starts_at`); UNIQUE `PRIMARY`(`id`); INDEX `room_id`(`room_id,starts_at`); INDEX `teacher_id`(`teacher_id,starts_at`).
- Tệp migration có tham chiếu tên bảng: 43-course-mock-exams.
- DDL tĩnh nhận diện được: 43-course-mock-exams (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\MockExamController.java, src\main\java\vn\edu\center\service\AcademicService.java.
- CHECK: dot_thi_thu_chk_1: (`capacity` > 0); dot_thi_thu_chk_2: ((`opens_at` < `closes_at`) and (`closes_at` <= `starts_at`) and (`starts_at` < `ends_at`))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `course_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `teacher_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `room_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `title` | `varchar(150)` | NO | `Ôêà` |  |  |  |
| `capacity` | `int` | NO | `Ôêà` |  |  |  |
| `grading_model` | `enum('GENERAL_10','TOEIC_LR','IELTS')` | NO | `Ôêà` |  |  |  |
| `opens_at` | `datetime` | NO | `Ôêà` |  |  |  |
| `closes_at` | `datetime` | NO | `Ôêà` |  |  |  |
| `starts_at` | `datetime` | NO | `Ôêà` |  |  |  |
| `ends_at` | `datetime` | NO | `Ôêà` |  |  |  |
| `published_at` | `datetime` | YES | `Ôêà` |  |  |  |

## `hoc_vien`

- Nhóm: Đào tạo. Loại: BASE TABLE. Dòng: 2.
- Chức năng: Hồ sơ học viên liên kết với người dùng.
- Khóa chính: `id`.
- Khóa ngoại: `hoc_vien_ibfk_1`: `user_id` → `nguoi_dung.id`.
- Index: UNIQUE `PRIMARY`(`id`); UNIQUE `student_code`(`student_code`); UNIQUE `user_id`(`user_id`).
- Tệp migration có tham chiếu tên bảng: 43-course-mock-exams, 54-course-retention-credit, 55-entrance-score-scales, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 55-entrance-score-scales (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\AuthController.java, src\main\java\vn\edu\center\controller\CashHandoverController.java, src\main\java\vn\edu\center\controller\MockExamController.java, src\main\java\vn\edu\center\controller\TimetableController.java, src\main\java\vn\edu\center\entity\Student.java, src\main\java\vn\edu\center\repository\EnrollmentRepository.java, src\main\java\vn\edu\center\repository\InvoiceRepository.java, src\main\java\vn\edu\center\service\AcademicService.java, src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\AccountManagementService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\CouponService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\EnrollmentService.java, src\main\java\vn\edu\center\service\NotificationService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java, src\main\java\vn\edu\center\service\StudentRequestService.java, src\main\java\vn\edu\center\service\WorkQueueService.java.
- CHECK: hoc_vien_chk_1: ((`entrance_score` is null) or (`entrance_score` >= 0)); hoc_vien_chk_2: (`status` in (_utf8mb4\'ACTIVE\',_utf8mb4\'ON_HOLD\',_utf8mb4\'GRADUATED\',_utf8mb4\'INACTIVE\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `user_id` | `varchar(36)` | NO | `Ôêà` | UNI |  |  |
| `student_code` | `varchar(30)` | NO | `Ôêà` | UNI |  |  |
| `entrance_score` | `decimal(5,2)` | YES | `Ôêà` |  |  |  |
| `enrollment_date` | `date` | YES | `Ôêà` |  |  |  |
| `status` | `varchar(20)` | NO | `ACTIVE` |  |  |  |
| `entrance_grading_model` | `varchar(12)` | NO | `GENERAL_10` |  |  |  |

## `khoa_hoc`

- Nhóm: Đào tạo. Loại: BASE TABLE. Dòng: 10.
- Chức năng: Danh mục khóa học, học phí và quy tắc đánh giá.
- Khóa chính: `id`.
- Khóa ngoại: ``: `` → `.`.
- Index: UNIQUE `name`(`name`); UNIQUE `PRIMARY`(`id`); UNIQUE `uq_course_code`(`course_code`).
- Tệp migration có tham chiếu tên bảng: 43-course-mock-exams, 45-course-grading-defaults, 54-course-retention-credit, 55-entrance-score-scales, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 45-course-grading-defaults (ALTER TABLE), 55-entrance-score-scales (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\CashHandoverController.java, src\main\java\vn\edu\center\controller\ExamManagementController.java, src\main\java\vn\edu\center\controller\ManagementCatalogController.java, src\main\java\vn\edu\center\controller\MockExamController.java, src\main\java\vn\edu\center\controller\TimetableController.java, src\main\java\vn\edu\center\entity\Course.java, src\main\java\vn\edu\center\repository\CourseRepository.java, src\main\java\vn\edu\center\repository\InvoiceRepository.java, src\main\java\vn\edu\center\service\AcademicService.java, src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\BusinessTimeService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\CouponService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\EnrollmentService.java, src\main\java\vn\edu\center\service\RoomSchedulingService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java, src\main\java\vn\edu\center\service\StudentRequestService.java.
- CHECK: chk_course_entry_range: ((`entry_score` is null) or (`entry_score` between 0 and 990)); khoa_hoc_chk_1: (`status` in (_utf8mb4\'ACTIVE\',_utf8mb4\'INACTIVE\')); khoa_hoc_chk_2: (`tuition` >= 0); khoa_hoc_chk_3: (`duration_hours` > 0); khoa_hoc_chk_5: (((`grading_model` = _utf8mb4\'GENERAL_10\') and (`pass_score` between 0 and 10)) or ((`grading_model` = _utf8mb4\'TOEIC_LR\') and (`pass_score` between 10 and 990) and ((`pass_score` % 5) = 0)) or ((`grading_model` = _utf8mb4\'IELTS\') and (`pass_score` between 0 and 9) and (((`pass_score` * 2) % 1) = 0)))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `name` | `varchar(150)` | NO | `Ôêà` | UNI |  |  |
| `description` | `text` | YES | `Ôêà` |  |  |  |
| `status` | `varchar(20)` | NO | `ACTIVE` |  |  |  |
| `tuition` | `decimal(15,2)` | YES | `Ôêà` |  |  |  |
| `course_code` | `varchar(30)` | YES | `Ôêà` | UNI |  |  |
| `duration_hours` | `int` | YES | `Ôêà` |  |  |  |
| `entry_score` | `decimal(5,2)` | YES | `Ôêà` |  |  |  |
| `pass_score` | `decimal(5,2)` | YES | `Ôêà` |  |  |  |
| `catalog_listed` | `tinyint(1)` | NO | `1` |  |  |  |
| `grading_model` | `varchar(12)` | NO | `GENERAL_10` |  |  |  |
| `learning_target` | `varchar(200)` | YES | `Ôêà` |  |  |  |

## `lich_hoc`

- Nhóm: Đào tạo. Loại: BASE TABLE. Dòng: 13.
- Chức năng: Các buổi học và lịch phòng của từng lớp.
- Khóa chính: `id`.
- Khóa ngoại: `lich_hoc_ibfk_1`: `class_id` → `lop_hoc.id`; `lich_hoc_ibfk_2`: `room_id` → `phong_hoc.id`; `lich_hoc_ibfk_3`: `booked_by` → `nhan_vien.id`.
- Index: INDEX `booked_by`(`booked_by`); INDEX `idx_class_schedule`(`class_id,lesson_date`); INDEX `idx_room_schedule`(`room_id,lesson_date,start_time,end_time`); UNIQUE `PRIMARY`(`id`).
- Tệp migration có tham chiếu tên bảng: không tìm thấy.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\ExamManagementController.java, src\main\java\vn\edu\center\controller\ManagementCatalogController.java, src\main\java\vn\edu\center\controller\MockExamController.java, src\main\java\vn\edu\center\controller\TimetableController.java, src\main\java\vn\edu\center\repository\CourseRepository.java, src\main\java\vn\edu\center\repository\EnrollmentRepository.java, src\main\java\vn\edu\center\service\AcademicService.java, src\main\java\vn\edu\center\service\BusinessTimeService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\EnrollmentService.java, src\main\java\vn\edu\center\service\RoomSchedulingService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java, src\main\java\vn\edu\center\service\StudentRequestService.java, src\main\java\vn\edu\center\service\WorkQueueService.java.
- CHECK: lich_hoc_chk_1: (`end_time` > `start_time`); lich_hoc_chk_2: (`status` in (_utf8mb4\'SCHEDULED\',_utf8mb4\'COMPLETED\',_utf8mb4\'CANCELLED\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `class_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `room_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `lesson_date` | `date` | NO | `Ôêà` |  |  |  |
| `start_time` | `time` | NO | `Ôêà` |  |  |  |
| `end_time` | `time` | NO | `Ôêà` |  |  |  |
| `status` | `varchar(20)` | NO | `SCHEDULED` |  |  |  |
| `booked_by` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |

## `lich_su_xep_lop`

- Nhóm: Đào tạo. Loại: BASE TABLE. Dòng: 3.
- Chức năng: Lịch sử gán, đổi hoặc hủy xếp lớp.
- Khóa chính: `id`.
- Khóa ngoại: `lich_su_xep_lop_ibfk_1`: `enrollment_id` → `dang_ky_hoc.id`; `lich_su_xep_lop_ibfk_2`: `from_class_id` → `lop_hoc.id`; `lich_su_xep_lop_ibfk_3`: `to_class_id` → `lop_hoc.id`; `lich_su_xep_lop_ibfk_4`: `employee_id` → `nhan_vien.id`.
- Index: INDEX `employee_id`(`employee_id`); INDEX `from_class_id`(`from_class_id`); INDEX `idx_placement_history`(`enrollment_id,performed_at`); UNIQUE `PRIMARY`(`id`); INDEX `to_class_id`(`to_class_id`).
- Tệp migration có tham chiếu tên bảng: 38-placement-audit.
- DDL tĩnh nhận diện được: 38-placement-audit (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\AcademicService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java.
- CHECK: lich_su_xep_lop_chk_1: (`action` in (_cp850\'ASSIGN\',_cp850\'TRANSFER\',_cp850\'UNASSIGN\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `bigint` | NO | `Ôêà` | PRI | auto_increment |  |
| `enrollment_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `from_class_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `to_class_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `employee_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `action` | `varchar(12)` | NO | `Ôêà` |  |  |  |
| `performed_at` | `datetime(6)` | NO | `CURRENT_TIMESTAMP(6)` |  | DEFAULT_GENERATED |  |

## `lop_hoc`

- Nhóm: Đào tạo. Loại: BASE TABLE. Dòng: 3.
- Chức năng: Lớp học thuộc trực tiếp một khóa học.
- Khóa chính: `id`.
- Khóa ngoại: `fk_class_course`: `course_id` → `khoa_hoc.id`; `lop_hoc_ibfk_2`: `teacher_id` → `nhan_vien.id`; `lop_hoc_ibfk_3`: `finalized_by` → `nhan_vien.id`; `lop_hoc_ibfk_4`: `reviewed_by` → `nhan_vien.id`.
- Index: UNIQUE `class_code`(`class_code`); INDEX `finalized_by`(`finalized_by`); INDEX `idx_class_course`(`course_id`); UNIQUE `PRIMARY`(`id`); INDEX `reviewed_by`(`reviewed_by`); INDEX `teacher_id`(`teacher_id`).
- Tệp migration có tham chiếu tên bảng: 38-placement-audit, 42-class-assessments, 44-grade-review, 45-course-grading-defaults, 46-class-weights, 48-final-only, 56-demo-business-time, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 42-class-assessments (ALTER TABLE), 44-grade-review (ALTER TABLE), 45-course-grading-defaults (ALTER TABLE), 46-class-weights (ALTER TABLE), 48-final-only (ALTER TABLE), 57-simplify-course-finance-workflows (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\CashHandoverController.java, src\main\java\vn\edu\center\controller\ExamManagementController.java, src\main\java\vn\edu\center\controller\ManagementCatalogController.java, src\main\java\vn\edu\center\controller\MockExamController.java, src\main\java\vn\edu\center\controller\TimetableController.java, src\main\java\vn\edu\center\entity\Classroom.java, src\main\java\vn\edu\center\repository\CourseRepository.java, src\main\java\vn\edu\center\repository\InvoiceRepository.java, src\main\java\vn\edu\center\service\AcademicService.java, src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\BusinessTimeService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\CourseService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\EnrollmentService.java, src\main\java\vn\edu\center\service\NotificationService.java, src\main\java\vn\edu\center\service\RoomSchedulingService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java, src\main\java\vn\edu\center\service\StudentRequestService.java, src\main\java\vn\edu\center\service\WorkQueueService.java.
- CHECK: lop_hoc_chk_1: (`end_date` >= `start_date`); lop_hoc_chk_2: (`max_students` > 0); lop_hoc_chk_3: (`status` in (_utf8mb4\'OPEN\',_utf8mb4\'IN_PROGRESS\',_utf8mb4\'CLOSED\',_utf8mb4\'CANCELLED\')); lop_hoc_chk_5: (`completion_attendance` between 0 and 100); lop_hoc_chk_6: (((`grading_model` in (_utf8mb4\'LEGACY\',_utf8mb4\'GENERAL_10\')) and (`completion_pass_score` between 0 and 10)) or ((`grading_model` = _utf8mb4\'IELTS\') and (`completion_pass_score` between 0 and 9) and (((`completion_pass_score` * 2) % 1) = 0)) or ((`grading_model` = _utf8mb4\'TOEIC_LR\') and (`completion_pass_score` between 10 and 990) and ((`completion_pass_score` % 5) = 0))); lop_hoc_chk_7: (`midterm_weight` between 0 and 100)

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `course_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `class_name` | `varchar(150)` | YES | `Ôêà` |  |  |  |
| `class_sequence` | `int` | YES | `Ôêà` |  |  |  |
| `tuition` | `decimal(15,2)` | YES | `Ôêà` |  |  |  |
| `duration_hours` | `int` | YES | `Ôêà` |  |  |  |
| `offering_status` | `varchar(20)` | YES | `Ôêà` |  |  |  |
| `teacher_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `class_code` | `varchar(30)` | NO | `Ôêà` | UNI |  |  |
| `start_date` | `date` | NO | `Ôêà` |  |  |  |
| `end_date` | `date` | NO | `Ôêà` |  |  |  |
| `max_students` | `int` | NO | `Ôêà` |  |  |  |
| `status` | `varchar(20)` | NO | `OPEN` |  |  |  |
| `completion_pass_score` | `decimal(5,2)` | NO | `5.00` |  |  |  |
| `completion_attendance` | `decimal(5,2)` | NO | `80.00` |  |  |  |
| `finalized_at` | `datetime` | YES | `Ôêà` |  |  |  |
| `finalized_by` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `grading_model` | `varchar(12)` | NO | `LEGACY` |  |  |  |
| `submitted_at` | `datetime` | YES | `Ôêà` |  |  |  |
| `reviewed_at` | `datetime` | YES | `Ôêà` |  |  |  |
| `reviewed_by` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `learning_target` | `varchar(200)` | YES | `Ôêà` |  |  |  |
| `midterm_weight` | `decimal(5,2)` | NO | `30.00` |  |  |  |
| `final_only` | `tinyint(1)` | NO | `0` |  |  |  |

## `phong_hoc`

- Nhóm: Đào tạo. Loại: BASE TABLE. Dòng: 8.
- Chức năng: Phòng học và sức chứa.
- Khóa chính: `id`.
- Khóa ngoại: ``: `` → `.`.
- Index: UNIQUE `name`(`name`); UNIQUE `PRIMARY`(`id`).
- Tệp migration có tham chiếu tên bảng: 43-course-mock-exams.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\ExamManagementController.java, src\main\java\vn\edu\center\controller\ManagementCatalogController.java, src\main\java\vn\edu\center\controller\MockExamController.java, src\main\java\vn\edu\center\controller\TimetableController.java, src\main\java\vn\edu\center\repository\CourseRepository.java, src\main\java\vn\edu\center\service\AcademicService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\CourseService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\RoomSchedulingService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java.
- CHECK: phong_hoc_chk_1: (`capacity` > 0); phong_hoc_chk_2: (`status` in (_cp850\'AVAILABLE\',_cp850\'MAINTENANCE\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `name` | `varchar(100)` | NO | `Ôêà` | UNI |  |  |
| `capacity` | `int` | NO | `Ôêà` |  |  |  |
| `status` | `varchar(20)` | NO | `AVAILABLE` |  |  |  |

## `class_business_time`

- Nhóm: Demo và cách ly dữ liệu. Loại: VIEW. Dòng: 3.
- Chức năng: Mốc thời gian nghiệp vụ của lớp phục vụ chế độ trình diễn.
- Khóa chính: `—`.
- Khóa ngoại: ``: `` → `.`.
- Index: INDEX ``(``).
- Tệp migration có tham chiếu tên bảng: 56-demo-business-time.
- DDL tĩnh nhận diện được: 56-demo-business-time (CREATE/REPLACE VIEW).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\AcademicService.java, src\main\java\vn\edu\center\service\BusinessTimeService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\EnrollmentService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java, src\main\java\vn\edu\center\service\StudentRequestService.java, src\main\java\vn\edu\center\service\WorkQueueService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `class_id` | `varchar(36)` | NO | `Ôêà` |  |  |  |
| `business_now` | `datetime` | YES | `Ôêà` |  |  |  |
| `dataset_id` | `varchar(36)` | YES | `Ôêà` |  |  |  |
| `stage` | `varchar(24)` | YES | `BEFORE` |  |  |  |
| `revision` | `bigint` | YES | `0` |  |  |  |

## `completion_test_mode`

- Nhóm: Demo và cách ly dữ liệu. Loại: BASE TABLE. Dòng: 1.
- Chức năng: Cấu hình bật/tắt chế độ hoàn thành lớp cho dữ liệu demo.
- Khóa chính: `id`.
- Khóa ngoại: `fk_completion_test_mode_employee`: `updated_by` → `nhan_vien.id`.
- Index: INDEX `fk_completion_test_mode_employee`(`updated_by`); UNIQUE `PRIMARY`(`id`).
- Tệp migration có tham chiếu tên bảng: 51-completion-test-mode.
- DDL tĩnh nhận diện được: 51-completion-test-mode (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\CompletionTestModeService.java.
- CHECK: chk_completion_test_mode_singleton: (`id` = 1)

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `tinyint unsigned` | NO | `Ôêà` | PRI |  |  |
| `enabled` | `tinyint(1)` | NO | `0` |  |  |  |
| `updated_at` | `timestamp` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED on update CURRENT_TIMESTAMP |  |
| `updated_by` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |

## `demo_class_clock`

- Nhóm: Demo và cách ly dữ liệu. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Thời gian học mô phỏng riêng cho lớp demo.
- Khóa chính: `class_id`.
- Khóa ngoại: `demo_class_clock_ibfk_1`: `class_id` → `lop_hoc.id`; `demo_class_clock_ibfk_2`: `dataset_id` → `demo_dataset.id`; `demo_class_clock_ibfk_3`: `updated_by` → `nhan_vien.id`.
- Index: INDEX `dataset_id`(`dataset_id`); UNIQUE `PRIMARY`(`class_id`); INDEX `updated_by`(`updated_by`).
- Tệp migration có tham chiếu tên bảng: 56-demo-business-time.
- DDL tĩnh nhận diện được: 56-demo-business-time (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\BusinessTimeService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java.
- CHECK: demo_class_clock_chk_1: (`stage` in (_cp850\'BEFORE\',_cp850\'START\',_cp850\'LEARNING\',_cp850\'MIDPOINT\',_cp850\'SCHEDULE_END\',_cp850\'EXAMS_END\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `class_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `dataset_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `business_now` | `datetime` | NO | `Ôêà` |  |  |  |
| `stage` | `varchar(24)` | NO | `BEFORE` |  |  |  |
| `revision` | `bigint` | NO | `0` |  |  |  |
| `updated_by` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `updated_at` | `datetime(6)` | NO | `CURRENT_TIMESTAMP(6)` |  | DEFAULT_GENERATED |  |

## `demo_dataset`

- Nhóm: Demo và cách ly dữ liệu. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Bộ dữ liệu trình diễn tách khỏi dữ liệu thông thường.
- Khóa chính: `id`.
- Khóa ngoại: `demo_dataset_ibfk_1`: `created_by` → `nhan_vien.id`.
- Index: INDEX `created_by`(`created_by`); UNIQUE `PRIMARY`(`id`).
- Tệp migration có tham chiếu tên bảng: 56-demo-business-time.
- DDL tĩnh nhận diện được: 56-demo-business-time (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\DemoPreparationService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `name` | `varchar(150)` | NO | `Ôêà` |  |  |  |
| `created_by` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `created_at` | `datetime(6)` | NO | `CURRENT_TIMESTAMP(6)` |  | DEFAULT_GENERATED |  |

## `demo_email_outbox`

- Nhóm: Demo và cách ly dữ liệu. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Hàng đợi email demo.
- Khóa chính: `id`.
- Khóa ngoại: `demo_email_outbox_ibfk_1`: `account_id` → `tai_khoan.id`.
- Index: INDEX `account_id`(`account_id`); INDEX `created_at`(`created_at`); UNIQUE `PRIMARY`(`id`).
- Tệp migration có tham chiếu tên bảng: không tìm thấy.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\PasswordResetService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `account_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `recipient` | `varchar(254)` | NO | `Ôêà` |  |  |  |
| `subject` | `varchar(150)` | NO | `Ôêà` |  |  |  |
| `reset_url` | `varchar(1000)` | NO | `Ôêà` |  |  |  |
| `created_at` | `datetime(6)` | NO | `CURRENT_TIMESTAMP(6)` | MUL | DEFAULT_GENERATED |  |
| `expires_at` | `datetime(6)` | NO | `Ôêà` |  |  |  |
| `token_hash` | `char(64)` | NO | `Ôêà` |  |  |  |

## `demo_member`

- Nhóm: Demo và cách ly dữ liệu. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Liên kết bản ghi demo với bộ dữ liệu demo để cách ly doanh thu.
- Khóa chính: `entity_type,entity_id`.
- Khóa ngoại: `demo_member_ibfk_1`: `dataset_id` → `demo_dataset.id`.
- Index: INDEX `dataset_id`(`dataset_id`); UNIQUE `PRIMARY`(`entity_type,entity_id`).
- Tệp migration có tham chiếu tên bảng: 56-demo-business-time, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 56-demo-business-time (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\BusinessTimeService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\NotificationService.java.
- CHECK: demo_member_chk_1: (`entity_type` in (_cp850\'ACCOUNT\',_cp850\'STUDENT\',_cp850\'EMPLOYEE\',_cp850\'COURSE\',_cp850\'CLASS\',_cp850\'ROOM\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `entity_type` | `varchar(16)` | NO | `Ôêà` | PRI |  |  |
| `entity_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `dataset_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |

## `demo_payment_audit`

- Nhóm: Demo và cách ly dữ liệu. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Nhật ký thanh toán mô phỏng.
- Khóa chính: `order_code`.
- Khóa ngoại: `demo_payment_audit_ibfk_1`: `order_code` → `don_thanh_toan.order_code`; `demo_payment_audit_ibfk_2`: `performed_by` → `nhan_vien.id`.
- Index: INDEX `performed_by`(`performed_by`); UNIQUE `PRIMARY`(`order_code`); UNIQUE `reference`(`reference`).
- Tệp migration có tham chiếu tên bảng: 56-demo-business-time.
- DDL tĩnh nhận diện được: 56-demo-business-time (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\DemonstrationController.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `order_code` | `bigint` | NO | `Ôêà` | PRI |  |  |
| `performed_by` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `reference` | `varchar(100)` | NO | `Ôêà` | UNI |  |  |
| `performed_at` | `datetime(6)` | NO | `CURRENT_TIMESTAMP(6)` |  | DEFAULT_GENERATED |  |

## `demo_stage_audit`

- Nhóm: Demo và cách ly dữ liệu. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Bảng lưu thông tin demo stage audit theo schema thực tế.
- Khóa chính: `id`.
- Khóa ngoại: `demo_stage_audit_ibfk_1`: `class_id` → `lop_hoc.id`; `demo_stage_audit_ibfk_2`: `dataset_id` → `demo_dataset.id`; `demo_stage_audit_ibfk_3`: `performed_by` → `nhan_vien.id`.
- Index: INDEX `class_id`(`class_id`); INDEX `dataset_id`(`dataset_id`); INDEX `performed_by`(`performed_by`); UNIQUE `PRIMARY`(`id`).
- Tệp migration có tham chiếu tên bảng: 56-demo-business-time.
- DDL tĩnh nhận diện được: 56-demo-business-time (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\BusinessTimeService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `bigint` | NO | `Ôêà` | PRI | auto_increment |  |
| `class_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `dataset_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `previous_now` | `datetime` | NO | `Ôêà` |  |  |  |
| `business_now` | `datetime` | NO | `Ôêà` |  |  |  |
| `stage` | `varchar(24)` | NO | `Ôêà` |  |  |  |
| `performed_by` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `performed_at` | `datetime(6)` | NO | `CURRENT_TIMESTAMP(6)` |  | DEFAULT_GENERATED |  |

## `cau_hinh_bao_luu`

- Nhóm: Học vụ và bảo lưu. Loại: BASE TABLE. Dòng: 1.
- Chức năng: Quy định thời hạn và điều kiện bảo lưu.
- Khóa chính: `id`.
- Khóa ngoại: ``: `` → `.`.
- Index: UNIQUE `PRIMARY`(`id`).
- Tệp migration có tham chiếu tên bảng: 54-course-retention-credit.
- DDL tĩnh nhận diện được: 54-course-retention-credit (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\StudentRequestService.java.
- CHECK: chk_retention_policy_id: (`id` = 1); chk_retention_policy_values: ((`max_elapsed_percent` between 1 and 50) and (`validity_months` between 1 and 36) and (`max_holds_per_enrollment` = 1))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `tinyint` | NO | `Ôêà` | PRI |  |  |
| `max_elapsed_percent` | `tinyint` | NO | `50` |  |  |  |
| `validity_months` | `smallint` | NO | `6` |  |  |  |
| `max_holds_per_enrollment` | `tinyint` | NO | `1` |  |  |  |
| `updated_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED on update CURRENT_TIMESTAMP |  |

## `gia_tri_bao_luu`

- Nhóm: Học vụ và bảo lưu. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Giá trị học phí còn hiệu lực được bảo lưu.
- Khóa chính: `id`.
- Khóa ngoại: `fk_retention_enrollment`: `source_enrollment_id` → `dang_ky_hoc.id`; `fk_retention_request`: `source_request_id` → `yeu_cau_hoc_vien.id`; `fk_retention_student`: `student_id` → `hoc_vien.id`.
- Index: INDEX `idx_retention_student_status`(`student_id,status,expires_at`); UNIQUE `PRIMARY`(`id`); UNIQUE `uq_retention_source_enrollment`(`source_enrollment_id`); UNIQUE `uq_retention_source_request`(`source_request_id`).
- Tệp migration có tham chiếu tên bảng: 54-course-retention-credit.
- DDL tĩnh nhận diện được: 54-course-retention-credit (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\InvoiceService.java, src\main\java\vn\edu\center\service\StudentRequestService.java.
- CHECK: chk_retention_amounts: ((`original_paid` >= 0) and (`original_value` >= 0) and (`remaining_value` >= 0) and (`remaining_value` <= `original_value`)); chk_retention_status: (`status` in (_cp850\'AVAILABLE\',_cp850\'PARTIAL\',_cp850\'EXHAUSTED\',_cp850\'EXPIRED\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `source_enrollment_id` | `varchar(36)` | NO | `Ôêà` | UNI |  |  |
| `source_request_id` | `varchar(36)` | NO | `Ôêà` | UNI |  |  |
| `student_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `original_paid` | `decimal(15,2)` | NO | `Ôêà` |  |  |  |
| `original_value` | `decimal(15,2)` | NO | `Ôêà` |  |  |  |
| `remaining_value` | `decimal(15,2)` | NO | `Ôêà` |  |  |  |
| `expires_at` | `datetime` | NO | `Ôêà` |  |  |  |
| `status` | `varchar(16)` | NO | `AVAILABLE` |  |  |  |
| `created_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |

## `su_dung_bao_luu`

- Nhóm: Học vụ và bảo lưu. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Lịch sử đối trừ giá trị bảo lưu vào đăng ký mới.
- Khóa chính: `id`.
- Khóa ngoại: `fk_retention_use_account`: `retention_id` → `gia_tri_bao_luu.id`; `fk_retention_use_enrollment`: `target_enrollment_id` → `dang_ky_hoc.id`; `fk_retention_use_invoice`: `target_invoice_id` → `hoa_don.id`; `fk_retention_use_request`: `request_id` → `yeu_cau_hoc_vien.id`.
- Index: INDEX `fk_retention_use_invoice`(`target_invoice_id`); INDEX `idx_retention_use_account`(`retention_id,created_at`); UNIQUE `PRIMARY`(`id`); UNIQUE `uq_retention_use_enrollment`(`target_enrollment_id`); UNIQUE `uq_retention_use_request`(`request_id`).
- Tệp migration có tham chiếu tên bảng: 54-course-retention-credit.
- DDL tĩnh nhận diện được: 54-course-retention-credit (CREATE TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\StudentRequestService.java.
- CHECK: chk_retention_use_amount: (`amount` > 0)

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `retention_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `request_id` | `varchar(36)` | NO | `Ôêà` | UNI |  |  |
| `target_enrollment_id` | `varchar(36)` | NO | `Ôêà` | UNI |  |  |
| `target_invoice_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `amount` | `decimal(15,2)` | NO | `Ôêà` |  |  |  |
| `created_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |

## `yeu_cau_hoc_vien`

- Nhóm: Học vụ và bảo lưu. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Yêu cầu hủy, bảo lưu, đổi lớp, học lại và hoàn tiền.
- Khóa chính: `id`.
- Khóa ngoại: `fk_student_request_course`: `target_course_id` → `khoa_hoc.id`; `fk_student_request_retention`: `retention_id` → `gia_tri_bao_luu.id`; `fk_student_request_source`: `source_class_id` → `lop_hoc.id`; `fk_student_request_target`: `target_class_id` → `lop_hoc.id`; `yeu_cau_hoc_vien_ibfk_1`: `enrollment_id` → `dang_ky_hoc.id`; `yeu_cau_hoc_vien_ibfk_2`: `reviewed_by` → `nhan_vien.id`.
- Index: INDEX `enrollment_id`(`enrollment_id`); INDEX `fk_student_request_source`(`source_class_id`); INDEX `fk_student_request_target`(`target_class_id`); INDEX `idx_student_request_retention`(`retention_id`); INDEX `idx_student_request_target_course`(`target_course_id`); UNIQUE `pending_enrollment`(`pending_enrollment`); UNIQUE `PRIMARY`(`id`); INDEX `reviewed_by`(`reviewed_by`); INDEX `status`(`status,created_at`).
- Tệp migration có tham chiếu tên bảng: 54-course-retention-credit.
- DDL tĩnh nhận diện được: 54-course-retention-credit (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\NotificationService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java, src\main\java\vn\edu\center\service\StudentRequestService.java, src\main\java\vn\edu\center\service\WorkQueueService.java.
- CHECK: chk_student_request_kind: (`kind` in (_utf8mb4\'CANCEL\',_utf8mb4\'HOLD\',_utf8mb4\'TRANSFER\',_utf8mb4\'RESUME\')); yeu_cau_hoc_vien_chk_2: (`status` in (_utf8mb4\'PENDING\',_utf8mb4\'APPROVED\',_utf8mb4\'REJECTED\',_utf8mb4\'REFUNDED\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `enrollment_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `kind` | `varchar(10)` | NO | `Ôêà` |  |  |  |
| `reason` | `varchar(1000)` | NO | `Ôêà` |  |  |  |
| `status` | `varchar(20)` | NO | `PENDING` | MUL |  |  |
| `created_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `reviewed_by` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `reviewed_at` | `datetime` | YES | `Ôêà` |  |  |  |
| `review_note` | `varchar(1000)` | YES | `Ôêà` |  |  |  |
| `paid_amount` | `decimal(15,2)` | YES | `Ôêà` |  |  |  |
| `remaining_value` | `decimal(15,2)` | YES | `Ôêà` |  |  |  |
| `total_lessons` | `int` | YES | `Ôêà` |  |  |  |
| `elapsed_lessons` | `int` | YES | `Ôêà` |  |  |  |
| `pending_enrollment` | `varchar(36)` | YES | `Ôêà` | UNI | STORED GENERATED |  |
| `source_class_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `target_class_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `retention_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `target_course_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |

## `legacy_coupon_scope_archive`

- Nhóm: Lưu trữ lịch sử. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Lịch sử phạm vi khóa học cũ của mã giảm giá trước khi chuyển sang áp dụng toàn khóa.
- Khóa chính: `—`.
- Khóa ngoại: ``: `` → `.`.
- Index: UNIQUE `uq_legacy_coupon_scope`(`coupon_id,source_kind,course_id`).
- Tệp migration có tham chiếu tên bảng: 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 57-simplify-course-finance-workflows (CREATE TABLE).
- Backend: không thấy tham chiếu tĩnh trong Java đang chạy; kiểm tra thêm SQL động/migration trước khi kết luận không dùng.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `coupon_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `source_kind` | `varchar(12)` | NO | `Ôêà` |  |  |  |
| `course_id` | `varchar(36)` | YES | `Ôêà` |  |  |  |
| `all_courses` | `tinyint(1)` | YES | `Ôêà` |  |  |  |
| `archived_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |

## `ca_lam_viec`

- Nhóm: Nhân sự. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Bảng lưu thông tin ca lam viec theo schema thực tế.
- Khóa chính: `id`.
- Khóa ngoại: `ca_lam_viec_ibfk_1`: `employee_id` → `nhan_vien.id`.
- Index: UNIQUE `employee_id`(`employee_id,work_day,starts`); UNIQUE `PRIMARY`(`id`); INDEX `work_day`(`work_day`).
- Tệp migration có tham chiếu tên bảng: không tìm thấy.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\TimetableController.java.
- CHECK: ca_lam_viec_chk_1: (`ends` > `starts`)

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `employee_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `work_day` | `date` | NO | `Ôêà` | MUL |  |  |
| `starts` | `time` | NO | `Ôêà` |  |  |  |
| `ends` | `time` | NO | `Ôêà` |  |  |  |
| `note` | `varchar(150)` | YES | `Ôêà` |  |  |  |

## `ca_lam_viec_hang_tuan`

- Nhóm: Nhân sự. Loại: BASE TABLE. Dòng: 15.
- Chức năng: Bảng lưu thông tin ca lam viec hang tuan theo schema thực tế.
- Khóa chính: `id`.
- Khóa ngoại: `fk_weekly_shift_employee`: `employee_id` → `nhan_vien.id`.
- Index: INDEX `idx_weekly_shift_employee`(`employee_id,weekday,effective_from`); UNIQUE `PRIMARY`(`id`).
- Tệp migration có tham chiếu tên bảng: không tìm thấy.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\TimetableController.java.
- CHECK: ca_lam_viec_hang_tuan_chk_1: (`weekday` between 0 and 6); ca_lam_viec_hang_tuan_chk_2: (`ends` > `starts`)

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `employee_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `weekday` | `tinyint` | NO | `Ôêà` |  |  |  |
| `effective_from` | `date` | NO | `Ôêà` |  |  |  |
| `starts` | `time` | NO | `Ôêà` |  |  |  |
| `ends` | `time` | NO | `Ôêà` |  |  |  |
| `note` | `varchar(150)` | YES | `Ôêà` |  |  |  |

## `nhan_vien`

- Nhóm: Nhân sự. Loại: BASE TABLE. Dòng: 2.
- Chức năng: Hồ sơ nhân sự liên kết với người dùng.
- Khóa chính: `id`.
- Khóa ngoại: `nhan_vien_ibfk_1`: `user_id` → `nguoi_dung.id`.
- Index: UNIQUE `employee_code`(`employee_code`); UNIQUE `PRIMARY`(`id`); UNIQUE `user_id`(`user_id`).
- Tệp migration có tham chiếu tên bảng: 38-placement-audit, 43-course-mock-exams, 44-grade-review, 47-cash-handover, 50-cash-handover-batches, 51-completion-test-mode, 56-demo-business-time, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\AuthController.java, src\main\java\vn\edu\center\controller\CashHandoverController.java, src\main\java\vn\edu\center\controller\ExamManagementController.java, src\main\java\vn\edu\center\controller\ManagementCatalogController.java, src\main\java\vn\edu\center\controller\MockExamController.java, src\main\java\vn\edu\center\controller\TimetableController.java, src\main\java\vn\edu\center\entity\Employee.java, src\main\java\vn\edu\center\repository\CourseRepository.java, src\main\java\vn\edu\center\repository\EmployeeRepository.java, src\main\java\vn\edu\center\repository\PaymentRepository.java, src\main\java\vn\edu\center\service\AcademicService.java, src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\AccountManagementService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\EnrollmentService.java, src\main\java\vn\edu\center\service\NotificationService.java, src\main\java\vn\edu\center\service\RoomSchedulingService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java.
- CHECK: nhan_vien_chk_1: (`status` in (_utf8mb4\'ACTIVE\',_utf8mb4\'INACTIVE\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `user_id` | `varchar(36)` | NO | `Ôêà` | UNI |  |  |
| `employee_code` | `varchar(30)` | NO | `Ôêà` | UNI |  |  |
| `position` | `varchar(100)` | YES | `Ôêà` |  |  |  |
| `specialization` | `varchar(255)` | YES | `Ôêà` |  |  |  |
| `biography` | `text` | YES | `Ôêà` |  |  |  |
| `hire_date` | `date` | YES | `Ôêà` |  |  |  |
| `deleted` | `tinyint(1)` | NO | `0` |  |  |  |
| `status` | `varchar(20)` | NO | `ACTIVE` |  |  |  |
| `qualifications` | `varchar(255)` | YES | `Ôêà` |  |  |  |

## `bien_nhan_thanh_toan`

- Nhóm: Tài chính. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Thông tin đối chiếu khoản chuyển tiền với hóa đơn.
- Khóa chính: `reference`.
- Khóa ngoại: `bien_nhan_thanh_toan_ibfk_1`: `order_code` → `don_thanh_toan.order_code`; `bien_nhan_thanh_toan_ibfk_2`: `resolved_by` → `nhan_vien.id`; `bien_nhan_thanh_toan_ibfk_3`: `target_class_id` → `lop_hoc.id`; `bien_nhan_thanh_toan_ibfk_4`: `resolved_invoice_id` → `hoa_don.id`.
- Index: INDEX `order_code`(`order_code`); UNIQUE `PRIMARY`(`reference`); INDEX `resolved_by`(`resolved_by`); INDEX `resolved_invoice_id`(`resolved_invoice_id`); INDEX `target_class_id`(`target_class_id`); UNIQUE `uq_review_adjustment_refund_reference`(`adjustment_refund_reference`).
- Tệp migration có tham chiếu tên bảng: 56-demo-business-time, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 57-simplify-course-finance-workflows (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\EnrollmentService.java, src\main\java\vn\edu\center\service\WorkQueueService.java.
- CHECK: bien_nhan_thanh_toan_chk_1: (`adjustment_refund` >= 0)

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `reference` | `varchar(100)` | NO | `Ôêà` | PRI |  |  |
| `order_code` | `bigint` | NO | `Ôêà` | MUL |  |  |
| `amount` | `bigint` | NO | `Ôêà` |  |  |  |
| `reason` | `varchar(255)` | YES | `Ôêà` |  |  |  |
| `received_at` | `timestamp` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `resolution` | `varchar(20)` | YES | `Ôêà` |  |  |  |
| `resolved_by` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `resolved_at` | `datetime` | YES | `Ôêà` |  |  |  |
| `target_class_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `resolved_invoice_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `resolution_note` | `varchar(255)` | YES | `Ôêà` |  |  |  |
| `adjustment_refund` | `decimal(15,2)` | NO | `0.00` |  |  |  |
| `adjustment_refund_reference` | `varchar(100)` | YES | `Ôêà` | UNI |  |  |

## `cash_handover`

- Nhóm: Tài chính. Loại: BASE TABLE. Dòng: 2.
- Chức năng: Bàn giao và xác nhận tiền mặt theo từng lệnh thanh toán.
- Khóa chính: `order_code`.
- Khóa ngoại: `cash_handover_ibfk_1`: `order_code` → `don_thanh_toan.order_code`; `cash_handover_ibfk_2`: `received_by` → `nhan_vien.id`; `cash_handover_ibfk_3`: `handed_to` → `nhan_vien.id`.
- Index: INDEX `handed_to`(`handed_to`); UNIQUE `PRIMARY`(`order_code`); INDEX `received_by`(`received_by`).
- Tệp migration có tham chiếu tên bảng: 47-cash-handover, 50-cash-handover-batches, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 47-cash-handover (CREATE TABLE), 50-cash-handover-batches (CREATE TABLE), 57-simplify-course-finance-workflows (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\CashHandoverController.java, src\main\java\vn\edu\center\service\EnrollmentService.java, src\main\java\vn\edu\center\service\PaymentService.java.
- CHECK: cash_handover_chk_1: (((`received_by` is null) and (`received_at` is null)) or ((`received_by` is not null) and (`received_at` is not null))); cash_handover_chk_2: (((`handed_to` is null) and (`handed_at` is null)) or ((`handed_to` is not null) and (`handed_at` is not null) and (`received_by` is not null))); chk_cash_handover_actual: ((`actual_handed_amount` is null) or (`actual_handed_amount` >= 0)); chk_cash_handover_declared: (`declared_amount` >= 0)

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `order_code` | `bigint` | NO | `Ôêà` | PRI |  |  |
| `reported_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `received_by` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `received_at` | `datetime` | YES | `Ôêà` |  |  |  |
| `handed_to` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `handed_at` | `datetime` | YES | `Ôêà` |  |  |  |
| `declared_amount` | `decimal(15,2)` | NO | `Ôêà` |  |  |  |
| `actual_handed_amount` | `decimal(15,2)` | YES | `Ôêà` |  |  |  |
| `legacy_actual_unrecorded` | `tinyint(1)` | NO | `0` |  |  |  |
| `discrepancy_reason` | `varchar(1000)` | YES | `Ôêà` |  |  |  |
| `legacy_batch_id` | `bigint` | YES | `Ôêà` |  |  |  |
| `legacy_cashbook_entry_id` | `bigint` | YES | `Ôêà` |  |  |  |
| `cashbook_recorded_by` | `varchar(36)` | YES | `Ôêà` |  |  |  |
| `cashbook_recorded_at` | `datetime` | YES | `Ôêà` |  |  |  |

## `don_thanh_toan`

- Nhóm: Tài chính. Loại: BASE TABLE. Dòng: 7.
- Chức năng: Lệnh thanh toán QR hoặc tiền mặt, trạng thái hết hạn và mã hiển thị.
- Khóa chính: `order_code`.
- Khóa ngoại: `don_thanh_toan_ibfk_1`: `student_id` → `hoc_vien.id`; `don_thanh_toan_ibfk_2`: `class_id` → `lop_hoc.id`; `don_thanh_toan_ibfk_3`: `invoice_id` → `hoa_don.id`; `don_thanh_toan_ibfk_4`: `coupon_id` → `ma_giam_gia.id`; `fk_cash_order_creator`: `created_by_staff_id` → `nhan_vien.id`; `fk_payment_order_course`: `course_id` → `khoa_hoc.id`.
- Index: INDEX `class_id`(`class_id`); INDEX `coupon_id`(`coupon_id`); INDEX `fk_cash_order_creator`(`created_by_staff_id`); INDEX `fk_payment_order_course`(`course_id`); INDEX `idx_cash_order_creator`(`provider,status,created_at`); INDEX `idx_checkout_expiry`(`status,checkout_expires_at`); INDEX `invoice_id`(`invoice_id`); UNIQUE `PRIMARY`(`order_code`); INDEX `student_id`(`student_id,created_at`); UNIQUE `uq_payment_display_number`(`display_number`).
- Tệp migration có tham chiếu tên bảng: 39-course-level-enrollment-schedule, 47-cash-handover, 49-deferred-course-order, 49-short-order-codes, 50-cash-handover-batches, 54-course-retention-credit, 56-demo-business-time, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 39-course-level-enrollment-schedule (ALTER TABLE), 49-short-order-codes (CREATE TABLE), 54-course-retention-credit (ALTER TABLE), 57-simplify-course-finance-workflows (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\CashHandoverController.java, src\main\java\vn\edu\center\controller\DemonstrationController.java, src\main\java\vn\edu\center\repository\InvoiceRepository.java, src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\EnrollmentService.java, src\main\java\vn\edu\center\service\NotificationService.java, src\main\java\vn\edu\center\service\PaymentService.java, src\main\java\vn\edu\center\service\RoomSchedulingService.java, src\main\java\vn\edu\center\service\SePayWebhookService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java, src\main\java\vn\edu\center\service\StudentRequestService.java, src\main\java\vn\edu\center\service\WorkQueueService.java.
- CHECK: chk_payment_order_class_or_counter_course: ((`class_id` is not null) or ((`course_id` is not null) and (`provider` in (_utf8mb4\'COUNTER\',_utf8mb4\'SEPAY\')))); don_thanh_toan_chk_1: ((`amount` >= 0) and (`discount_amount` >= 0) and (`retention_credit_applied` >= 0) and (`tuition_amount` >= (`discount_amount` + `retention_credit_applied`)) and (`amount` = ((`tuition_amount` - `discount_amount`) - `retention_credit_applied`))); don_thanh_toan_chk_2: (`preferred_shift` in (_utf8mb4\'MORNING\',_utf8mb4\'AFTERNOON\',_utf8mb4\'EVENING\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `order_code` | `bigint` | NO | `Ôêà` | PRI |  |  |
| `display_number` | `bigint unsigned` | NO | `Ôêà` | UNI | auto_increment |  |
| `student_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `class_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `amount` | `int` | NO | `Ôêà` |  |  |  |
| `link_id` | `varchar(64)` | YES | `Ôêà` |  |  |  |
| `checkout_url` | `varchar(512)` | YES | `Ôêà` |  |  |  |
| `invoice_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `status` | `varchar(30)` | NO | `PENDING` | MUL |  |  |
| `created_at` | `timestamp` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `provider` | `varchar(10)` | NO | `PAYOS` | MUL |  |  |
| `receiving_account` | `varchar(50)` | YES | `Ôêà` |  |  |  |
| `tuition_amount` | `int` | NO | `Ôêà` |  |  |  |
| `discount_amount` | `int` | NO | `0` |  |  |  |
| `coupon_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `coupon_code` | `varchar(30)` | YES | `Ôêà` |  |  |  |
| `preferred_shift` | `varchar(10)` | YES | `Ôêà` |  |  |  |
| `preferred_days` | `varchar(13)` | YES | `Ôêà` |  |  |  |
| `created_by_staff_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `course_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `auto_place` | `tinyint(1)` | NO | `0` |  |  |  |
| `checkout_expires_at` | `datetime(6)` | YES | `Ôêà` |  |  |  |
| `transfer_reported_at` | `datetime(6)` | YES | `Ôêà` |  |  |  |
| `retention_credit_applied` | `int` | NO | `0` |  |  |  |

## `giao_dich`

- Nhóm: Tài chính. Loại: BASE TABLE. Dòng: 5.
- Chức năng: Sổ ghi nhận các khoản tiền thực thu hoặc hoàn.
- Khóa chính: `id`.
- Khóa ngoại: `giao_dich_ibfk_1`: `invoice_id` → `hoa_don.id`; `giao_dich_ibfk_2`: `collected_by` → `nhan_vien.id`.
- Index: INDEX `collected_by`(`collected_by`); INDEX `idx_invoice_status`(`invoice_id,status`); UNIQUE `PRIMARY`(`id`); UNIQUE `reference_code`(`reference_code`).
- Tệp migration có tham chiếu tên bảng: 50-cash-handover-batches, 56-demo-business-time, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 57-simplify-course-finance-workflows (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\CashHandoverController.java, src\main\java\vn\edu\center\entity\Payment.java, src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\EnrollmentService.java, src\main\java\vn\edu\center\service\StudentRequestService.java.
- CHECK: giao_dich_chk_1: (`amount` > 0); giao_dich_chk_2: (`method` in (_utf8mb4\'CASH\',_utf8mb4\'BANK_TRANSFER\')); giao_dich_chk_3: (`status` in (_utf8mb4\'SUCCESS\',_utf8mb4\'FAILED\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `invoice_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `collected_by` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `amount` | `decimal(15,2)` | NO | `Ôêà` |  |  |  |
| `paid_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `method` | `varchar(20)` | NO | `Ôêà` |  |  |  |
| `reference_code` | `varchar(100)` | NO | `Ôêà` | UNI |  |  |
| `status` | `varchar(20)` | NO | `Ôêà` |  |  |  |

## `hoa_don`

- Nhóm: Tài chính. Loại: BASE TABLE. Dòng: 5.
- Chức năng: Một hóa đơn cho một đăng ký, gồm học phí, giảm giá, đối trừ và số đã thanh toán.
- Khóa chính: `id`.
- Khóa ngoại: `fk_invoice_enrollment`: `enrollment_id` → `dang_ky_hoc.id`; `hoa_don_ibfk_1`: `student_id` → `hoc_vien.id`; `hoa_don_ibfk_2`: `voucher_id` → `ma_giam_gia.id`.
- Index: UNIQUE `invoice_number`(`invoice_number`); UNIQUE `PRIMARY`(`id`); INDEX `student_id`(`student_id`); UNIQUE `uq_invoice_enrollment`(`enrollment_id`); UNIQUE `uq_invoice_legacy_detail`(`legacy_detail_id`); INDEX `voucher_id`(`voucher_id`).
- Tệp migration có tham chiếu tên bảng: 50-cash-handover-batches, 54-course-retention-credit, 56-demo-business-time, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 54-course-retention-credit (ALTER TABLE), 57-simplify-course-finance-workflows (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\CashHandoverController.java, src\main\java\vn\edu\center\entity\Invoice.java, src\main\java\vn\edu\center\repository\InvoiceRepository.java, src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\EnrollmentService.java, src\main\java\vn\edu\center\service\InvoiceService.java, src\main\java\vn\edu\center\service\PaymentService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java, src\main\java\vn\edu\center\service\StudentRequestService.java, src\main\java\vn\edu\center\service\WorkQueueService.java.
- CHECK: chk_invoice_tuition_balance: (`tuition_amount` = ((`total_due` + `discount`) + `retention_credit_applied`)); hoa_don_chk_1: ((`discount` >= 0) and (`retention_credit_applied` >= 0)); hoa_don_chk_2: (`total_due` >= 0); hoa_don_chk_3: ((`total_paid` >= 0) and (`total_paid` <= `total_due`)); hoa_don_chk_4: (((`status` = _utf8mb4\'UNPAID\') and (`total_paid` = 0) and (`total_due` > 0)) or ((`status` = _utf8mb4\'PARTIAL\') and (`total_paid` > 0) and (`total_paid` < `total_due`)) or ((`status` = _utf8mb4\'PAID\') and (`total_paid` = `total_due`)))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `student_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `enrollment_id` | `varchar(36)` | NO | `Ôêà` | UNI |  |  |
| `tuition_amount` | `decimal(15,2)` | NO | `Ôêà` |  |  |  |
| `legacy_detail_id` | `varchar(36)` | YES | `Ôêà` | UNI |  |  |
| `created_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `discount` | `decimal(15,2)` | NO | `0.00` |  |  |  |
| `total_due` | `decimal(15,2)` | NO | `Ôêà` |  |  |  |
| `total_paid` | `decimal(15,2)` | NO | `0.00` |  |  |  |
| `status` | `varchar(20)` | NO | `UNPAID` |  |  |  |
| `invoice_number` | `bigint` | NO | `Ôêà` | UNI | auto_increment |  |
| `voucher_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `retention_credit_applied` | `decimal(15,2)` | NO | `0.00` |  |  |  |

## `hoan_tien`

- Nhóm: Tài chính. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Yêu cầu và kết quả hoàn học phí đã được phê duyệt.
- Khóa chính: `id`.
- Khóa ngoại: `hoan_tien_ibfk_1`: `request_id` → `yeu_cau_hoc_vien.id`; `hoan_tien_ibfk_2`: `invoice_id` → `hoa_don.id`; `hoan_tien_ibfk_3`: `employee_id` → `nhan_vien.id`.
- Index: INDEX `employee_id`(`employee_id`); INDEX `invoice_id`(`invoice_id`); UNIQUE `PRIMARY`(`id`); UNIQUE `request_id`(`request_id`).
- Tệp migration có tham chiếu tên bảng: 56-demo-business-time, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 57-simplify-course-finance-workflows (RENAME TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\InvoiceService.java, src\main\java\vn\edu\center\service\StudentRequestService.java.
- CHECK: hoan_tien_chk_1: (`amount` >= 0); hoan_tien_chk_2: (`method` in (_utf8mb4\'CASH\',_utf8mb4\'BANK_TRANSFER\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `request_id` | `varchar(36)` | NO | `Ôêà` | UNI |  |  |
| `invoice_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `amount` | `decimal(15,2)` | NO | `Ôêà` |  |  |  |
| `employee_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `note` | `varchar(1000)` | NO | `Ôêà` |  |  |  |
| `created_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `method` | `varchar(20)` | NO | `BANK_TRANSFER` |  |  |  |

## `luot_dung_ma`

- Nhóm: Tài chính. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Sổ sử dụng mã giảm giá theo học viên và hóa đơn.
- Khóa chính: `coupon_id,student_id`.
- Khóa ngoại: `luot_dung_ma_ibfk_1`: `coupon_id` → `ma_giam_gia.id`; `luot_dung_ma_ibfk_2`: `student_id` → `hoc_vien.id`; `luot_dung_ma_ibfk_3`: `order_code` → `don_thanh_toan.order_code`; `luot_dung_ma_ibfk_4`: `invoice_id` → `hoa_don.id`.
- Index: UNIQUE `invoice_id`(`invoice_id`); UNIQUE `order_code`(`order_code`); UNIQUE `PRIMARY`(`coupon_id,student_id`); INDEX `student_id`(`student_id`).
- Tệp migration có tham chiếu tên bảng: không tìm thấy.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\CouponService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `coupon_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `student_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `order_code` | `bigint` | NO | `Ôêà` | UNI |  |  |
| `invoice_id` | `varchar(36)` | NO | `Ôêà` | UNI |  |  |
| `used_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |

## `ma_giam_gia`

- Nhóm: Tài chính. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Mã giảm giá áp dụng chung cho mọi khóa học.
- Khóa chính: `id`.
- Khóa ngoại: ``: `` → `.`.
- Index: UNIQUE `code`(`code`); UNIQUE `PRIMARY`(`id`).
- Tệp migration có tham chiếu tên bảng: 41-generated-discount-codes, 52-coupon-display-name, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 52-coupon-display-name (ALTER TABLE), 57-simplify-course-finance-workflows (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\CouponService.java, src\main\java\vn\edu\center\service\InvoiceService.java.
- CHECK: chk_coupon_discount_terms: (((`discount_type` = _utf8mb4\'FIXED_AMOUNT\') and (`max_discount` is null)) or ((`discount_type` = _utf8mb4\'PERCENTAGE\') and (`amount` between 1 and 100) and ((`max_discount` is null) or (`max_discount` > 0)))); ma_giam_gia_chk_1: (`amount` > 0); ma_giam_gia_chk_2: (`max_uses` > 0); ma_giam_gia_chk_3: (`status` in (_utf8mb4\'ACTIVE\',_utf8mb4\'INACTIVE\')); ma_giam_gia_chk_4: (`expires_at` > `starts_at`)

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `code` | `varchar(30)` | NO | `Ôêà` | UNI |  |  |
| `name` | `varchar(100)` | NO | `Ôêà` |  |  |  |
| `amount` | `int` | NO | `Ôêà` |  |  |  |
| `starts_at` | `datetime` | NO | `Ôêà` |  |  |  |
| `expires_at` | `datetime` | NO | `Ôêà` |  |  |  |
| `max_uses` | `int` | YES | `1` |  |  |  |
| `status` | `varchar(10)` | NO | `Ôêà` |  |  |  |
| `discount_type` | `enum('FIXED_AMOUNT','PERCENTAGE')` | NO | `FIXED_AMOUNT` |  |  |  |
| `max_discount` | `int` | YES | `Ôêà` |  |  |  |

## `report_bien_nhan`

- Nhóm: Tài chính. Loại: VIEW. Dòng: 0.
- Chức năng: VIEW
- Khóa chính: `—`.
- Khóa ngoại: ``: `` → `.`.
- Index: INDEX ``(``).
- Tệp migration có tham chiếu tên bảng: 56-demo-business-time, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 56-demo-business-time (CREATE/REPLACE VIEW), 57-simplify-course-finance-workflows (CREATE/REPLACE VIEW).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\DemoScopeService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `reference` | `varchar(100)` | NO | `Ôêà` |  |  |  |
| `order_code` | `bigint` | NO | `Ôêà` |  |  |  |
| `amount` | `bigint` | NO | `Ôêà` |  |  |  |
| `reason` | `varchar(255)` | YES | `Ôêà` |  |  |  |
| `received_at` | `timestamp` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `resolution` | `varchar(20)` | YES | `Ôêà` |  |  |  |
| `resolved_by` | `varchar(36)` | YES | `Ôêà` |  |  |  |
| `resolved_at` | `datetime` | YES | `Ôêà` |  |  |  |
| `target_class_id` | `varchar(36)` | YES | `Ôêà` |  |  |  |
| `resolved_invoice_id` | `varchar(36)` | YES | `Ôêà` |  |  |  |
| `resolution_note` | `varchar(255)` | YES | `Ôêà` |  |  |  |
| `adjustment_refund` | `decimal(15,2)` | NO | `0.00` |  |  |  |
| `adjustment_refund_reference` | `varchar(100)` | YES | `Ôêà` |  |  |  |

## `report_giao_dich`

- Nhóm: Tài chính. Loại: VIEW. Dòng: 5.
- Chức năng: VIEW
- Khóa chính: `—`.
- Khóa ngoại: ``: `` → `.`.
- Index: INDEX ``(``).
- Tệp migration có tham chiếu tên bảng: 56-demo-business-time, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 56-demo-business-time (CREATE/REPLACE VIEW), 57-simplify-course-finance-workflows (CREATE/REPLACE VIEW).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\DemoScopeService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` |  |  |  |
| `invoice_id` | `varchar(36)` | NO | `Ôêà` |  |  |  |
| `collected_by` | `varchar(36)` | YES | `Ôêà` |  |  |  |
| `amount` | `decimal(15,2)` | NO | `Ôêà` |  |  |  |
| `paid_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `method` | `varchar(20)` | NO | `Ôêà` |  |  |  |
| `reference_code` | `varchar(100)` | NO | `Ôêà` |  |  |  |
| `status` | `varchar(20)` | NO | `Ôêà` |  |  |  |

## `report_hoan_tien`

- Nhóm: Tài chính. Loại: VIEW. Dòng: 0.
- Chức năng: VIEW
- Khóa chính: `—`.
- Khóa ngoại: ``: `` → `.`.
- Index: INDEX ``(``).
- Tệp migration có tham chiếu tên bảng: 56-demo-business-time, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 56-demo-business-time (CREATE/REPLACE VIEW), 57-simplify-course-finance-workflows (CREATE/REPLACE VIEW).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\DemoScopeService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` |  |  |  |
| `request_id` | `varchar(36)` | NO | `Ôêà` |  |  |  |
| `invoice_id` | `varchar(36)` | NO | `Ôêà` |  |  |  |
| `amount` | `decimal(15,2)` | NO | `Ôêà` |  |  |  |
| `employee_id` | `varchar(36)` | NO | `Ôêà` |  |  |  |
| `note` | `varchar(1000)` | NO | `Ôêà` |  |  |  |
| `created_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `method` | `varchar(20)` | NO | `BANK_TRANSFER` |  |  |  |

## `report_sepay`

- Nhóm: Tài chính. Loại: VIEW. Dòng: 0.
- Chức năng: VIEW
- Khóa chính: `—`.
- Khóa ngoại: ``: `` → `.`.
- Index: INDEX ``(``).
- Tệp migration có tham chiếu tên bảng: 56-demo-business-time.
- DDL tĩnh nhận diện được: 56-demo-business-time (CREATE/REPLACE VIEW).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\DemoScopeService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `reference` | `varchar(100)` | NO | `Ôêà` |  |  |  |
| `transaction_id` | `bigint` | NO | `Ôêà` |  |  |  |
| `fingerprint` | `char(64)` | NO | `Ôêà` |  |  |  |
| `receiving_account` | `varchar(50)` | NO | `Ôêà` |  |  |  |
| `transfer_type` | `varchar(10)` | NO | `Ôêà` |  |  |  |
| `amount` | `bigint` | NO | `Ôêà` |  |  |  |
| `payment_code` | `varchar(50)` | YES | `Ôêà` |  |  |  |
| `content` | `varchar(2000)` | YES | `Ôêà` |  |  |  |
| `bank_reference` | `varchar(100)` | YES | `Ôêà` |  |  |  |
| `status` | `varchar(20)` | NO | `RECEIVED` |  |  |  |
| `received_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |

## `sepay_su_kien`

- Nhóm: Tài chính. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Sự kiện webhook SePay để chống xử lý trùng.
- Khóa chính: `reference`.
- Khóa ngoại: ``: `` → `.`.
- Index: UNIQUE `PRIMARY`(`reference`); INDEX `status`(`status,received_at`).
- Tệp migration có tham chiếu tên bảng: 56-demo-business-time.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\SePayWebhookService.java, src\main\java\vn\edu\center\service\WorkQueueService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `reference` | `varchar(100)` | NO | `Ôêà` | PRI |  |  |
| `transaction_id` | `bigint` | NO | `Ôêà` |  |  |  |
| `fingerprint` | `char(64)` | NO | `Ôêà` |  |  |  |
| `receiving_account` | `varchar(50)` | NO | `Ôêà` |  |  |  |
| `transfer_type` | `varchar(10)` | NO | `Ôêà` |  |  |  |
| `amount` | `bigint` | NO | `Ôêà` |  |  |  |
| `payment_code` | `varchar(50)` | YES | `Ôêà` |  |  |  |
| `content` | `varchar(2000)` | YES | `Ôêà` |  |  |  |
| `bank_reference` | `varchar(100)` | YES | `Ôêà` |  |  |  |
| `status` | `varchar(20)` | NO | `RECEIVED` | MUL |  |  |
| `received_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |

## `nguoi_dung`

- Nhóm: Tài khoản và phân quyền. Loại: BASE TABLE. Dòng: 4.
- Chức năng: Danh tính và thông tin liên hệ dùng chung.
- Khóa chính: `id`.
- Khóa ngoại: ``: `` → `.`.
- Index: INDEX `email`(`email`) cho email liên hệ dùng chung; UNIQUE `identity_number`(`identity_number`); INDEX `idx_nguoi_dung_phone_contact`(`phone`); UNIQUE `PRIMARY`(`id`).
- Tệp migration có tham chiếu tên bảng: 53-portal-notifications.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\AuthController.java, src\main\java\vn\edu\center\controller\CashHandoverController.java, src\main\java\vn\edu\center\controller\ExamManagementController.java, src\main\java\vn\edu\center\controller\ManagementCatalogController.java, src\main\java\vn\edu\center\controller\MockExamController.java, src\main\java\vn\edu\center\controller\TimetableController.java, src\main\java\vn\edu\center\entity\User.java, src\main\java\vn\edu\center\repository\AccountRepository.java, src\main\java\vn\edu\center\repository\CourseRepository.java, src\main\java\vn\edu\center\repository\EnrollmentRepository.java, src\main\java\vn\edu\center\service\AcademicService.java, src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\AccountManagementService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\EnrollmentService.java, src\main\java\vn\edu\center\service\LoginAttemptService.java, src\main\java\vn\edu\center\service\PasswordResetService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java, src\main\java\vn\edu\center\service\StudentRequestService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `full_name` | `varchar(150)` | NO | `Ôêà` |  |  |  |
| `birth_date` | `date` | YES | `Ôêà` |  |  |  |
| `gender` | `varchar(20)` | YES | `Ôêà` |  |  |  |
| `identity_number` | `varchar(20)` | YES | `Ôêà` | UNI |  |  |
| `phone` | `varchar(20)` | YES | `Ôêà` | MUL |  |  |
| `email` | `varchar(254)` | YES | `Ôêà` | UNI |  |  |

## `password_reset`

- Nhóm: Tài khoản và phân quyền. Loại: BASE TABLE. Dòng: 3.
- Chức năng: Mã và trạng thái yêu cầu đặt lại mật khẩu.
- Khóa chính: `account_id`.
- Khóa ngoại: `password_reset_ibfk_1`: `account_id` → `tai_khoan.id`.
- Index: UNIQUE `PRIMARY`(`account_id`); UNIQUE `token_hash`(`token_hash`).
- Tệp migration có tham chiếu tên bảng: không tìm thấy.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\AccountManagementService.java, src\main\java\vn\edu\center\service\PasswordResetService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `account_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `token_hash` | `char(64)` | NO | `Ôêà` | UNI |  |  |
| `created_at` | `datetime(6)` | NO | `CURRENT_TIMESTAMP(6)` |  | DEFAULT_GENERATED |  |
| `expires_at` | `datetime(6)` | NO | `Ôêà` |  |  |  |
| `used_at` | `datetime` | YES | `Ôêà` |  |  |  |

## `tai_khoan`

- Nhóm: Tài khoản và phân quyền. Loại: BASE TABLE. Dòng: 4.
- Chức năng: Thông tin đăng nhập, mật khẩu băm và trạng thái tài khoản.
- Khóa chính: `id`.
- Khóa ngoại: `tai_khoan_ibfk_1`: `user_id` → `nguoi_dung.id`.
- Index: UNIQUE `PRIMARY`(`id`); UNIQUE `user_id`(`user_id`); UNIQUE `username`(`username`).
- Tệp migration có tham chiếu tên bảng: không tìm thấy.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\AuthController.java, src\main\java\vn\edu\center\controller\ExamManagementController.java, src\main\java\vn\edu\center\controller\MockExamController.java, src\main\java\vn\edu\center\entity\Account.java, src\main\java\vn\edu\center\repository\AccountRepository.java, src\main\java\vn\edu\center\repository\EmployeeRepository.java, src\main\java\vn\edu\center\repository\PaymentRepository.java, src\main\java\vn\edu\center\service\AccountingService.java, src\main\java\vn\edu\center\service\AccountManagementService.java, src\main\java\vn\edu\center\service\CreateUserService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\DemoScopeService.java, src\main\java\vn\edu\center\service\LoginAttemptService.java, src\main\java\vn\edu\center\service\NotificationService.java, src\main\java\vn\edu\center\service\PasswordResetService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java, src\main\java\vn\edu\center\service\StudentRequestService.java, src\main\java\vn\edu\center\service\WorkQueueService.java.
- CHECK: tai_khoan_chk_1: (`status` in (_utf8mb4\'ACTIVE\',_utf8mb4\'LOCKED\')); tai_khoan_chk_2: (`failed_login_count` between 0 and 5); tai_khoan_chk_3: (`lock_reason` in (_utf8mb4\'ADMIN\',_utf8mb4\'FAILED_ATTEMPTS\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `user_id` | `varchar(36)` | NO | `Ôêà` | UNI |  |  |
| `username` | `varchar(100)` | NO | `Ôêà` | UNI |  |  |
| `password_hash` | `varchar(255)` | NO | `Ôêà` |  |  |  |
| `status` | `varchar(20)` | NO | `ACTIVE` |  |  |  |
| `last_login` | `datetime` | YES | `Ôêà` |  |  |  |
| `auth_version` | `bigint` | NO | `0` |  |  |  |
| `failed_login_count` | `int` | NO | `0` |  |  |  |
| `lock_reason` | `varchar(20)` | YES | `Ôêà` |  |  |  |
| `is_first_login` | `tinyint(1)` | NO | `0` |  |  |  |

## `tai_khoan_vai_tro`

- Nhóm: Tài khoản và phân quyền. Loại: BASE TABLE. Dòng: 7.
- Chức năng: Gán một hoặc nhiều vai trò cho tài khoản.
- Khóa chính: `account_id,role_id`.
- Khóa ngoại: `tai_khoan_vai_tro_ibfk_1`: `account_id` → `tai_khoan.id`; `tai_khoan_vai_tro_ibfk_2`: `role_id` → `vai_tro.id`.
- Index: UNIQUE `PRIMARY`(`account_id,role_id`); INDEX `role_id`(`role_id`).
- Tệp migration có tham chiếu tên bảng: không tìm thấy.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\ExamManagementController.java, src\main\java\vn\edu\center\controller\MockExamController.java, src\main\java\vn\edu\center\repository\AccountRepository.java, src\main\java\vn\edu\center\repository\EmployeeRepository.java, src\main\java\vn\edu\center\repository\PaymentRepository.java, src\main\java\vn\edu\center\service\AccountManagementService.java, src\main\java\vn\edu\center\service\CreateUserService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\NotificationService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `account_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `role_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `assigned_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |

## `vai_tro`

- Nhóm: Tài khoản và phân quyền. Loại: BASE TABLE. Dòng: 5.
- Chức năng: Danh mục năm vai trò của hệ thống.
- Khóa chính: `id`.
- Khóa ngoại: ``: `` → `.`.
- Index: UNIQUE `name`(`name`); UNIQUE `PRIMARY`(`id`).
- Tệp migration có tham chiếu tên bảng: không tìm thấy.
- DDL tĩnh nhận diện được: không dò thấy CREATE/ALTER/RENAME/DROP theo tên; có thể được tạo từ SQL cài đặt ban đầu hoặc SQL động.
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\entity\Role.java, src\main\java\vn\edu\center\repository\AccountRepository.java, src\main\java\vn\edu\center\service\AccountManagementService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `name` | `varchar(100)` | NO | `Ôêà` | UNI |  |  |
| `description` | `varchar(500)` | YES | `Ôêà` |  |  |  |

## `chung_chi`

- Nhóm: Thi cử và chứng chỉ. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Chứng chỉ hoàn thành và mã xác thực.
- Khóa chính: `id`.
- Khóa ngoại: `chung_chi_ibfk_1`: `student_id` → `hoc_vien.id`; `chung_chi_ibfk_2`: `course_id` → `khoa_hoc.id`; `chung_chi_ibfk_3`: `issued_by` → `nhan_vien.id`.
- Index: UNIQUE `certificate_number`(`certificate_number`); INDEX `course_id`(`course_id`); INDEX `issued_by`(`issued_by`); UNIQUE `PRIMARY`(`id`); UNIQUE `student_id`(`student_id,course_id`); UNIQUE `verification_token`(`verification_token`).
- Tệp migration có tham chiếu tên bảng: 42-class-assessments.
- DDL tĩnh nhận diện được: 42-class-assessments (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\CompletionService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `certificate_number` | `bigint` | NO | `Ôêà` | UNI | auto_increment |  |
| `verification_token` | `varchar(36)` | NO | `Ôêà` | UNI |  |  |
| `student_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `course_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `student_name` | `varchar(150)` | NO | `Ôêà` |  |  |  |
| `course_name` | `varchar(150)` | NO | `Ôêà` |  |  |  |
| `final_score` | `decimal(5,2)` | NO | `Ôêà` |  |  |  |
| `attendance_percent` | `decimal(5,2)` | NO | `Ôêà` |  |  |  |
| `issued_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `issued_by` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `pdf` | `mediumblob` | YES | `Ôêà` |  |  |  |
| `grading_model` | `varchar(12)` | NO | `LEGACY` |  |  |  |

## `diem_thi`

- Nhóm: Thi cử và chứng chỉ. Loại: BASE TABLE. Dòng: 1.
- Chức năng: Kết quả thi của học viên.
- Khóa chính: `exam_id,enrollment_id`.
- Khóa ngoại: `diem_thi_ibfk_1`: `exam_id` → `lich_thi.id`; `diem_thi_ibfk_2`: `enrollment_id` → `dang_ky_hoc.id`.
- Index: INDEX `enrollment_id`(`enrollment_id`); UNIQUE `PRIMARY`(`exam_id,enrollment_id`).
- Tệp migration có tham chiếu tên bảng: 42-class-assessments.
- DDL tĩnh nhận diện được: 42-class-assessments (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\repository\InvoiceRepository.java, src\main\java\vn\edu\center\service\AcademicService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\StaffEnrollmentService.java.
- CHECK: diem_thi_chk_1: (`score` between 0 and 990)

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `exam_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `enrollment_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `score` | `decimal(5,2)` | NO | `Ôêà` |  |  |  |
| `listening` | `decimal(5,2)` | YES | `Ôêà` |  |  |  |
| `reading_score` | `decimal(5,2)` | YES | `Ôêà` |  |  |  |
| `writing` | `decimal(3,1)` | YES | `Ôêà` |  |  |  |
| `speaking` | `decimal(3,1)` | YES | `Ôêà` |  |  |  |

## `ket_qua_cuoi_khoa`

- Nhóm: Thi cử và chứng chỉ. Loại: BASE TABLE. Dòng: 0.
- Chức năng: Kết quả chốt cuối khóa, điểm và điều kiện hoàn thành.
- Khóa chính: `enrollment_id`.
- Khóa ngoại: `ket_qua_cuoi_khoa_ibfk_1`: `enrollment_id` → `dang_ky_hoc.id`; `ket_qua_cuoi_khoa_ibfk_2`: `course_id` → `khoa_hoc.id`; `ket_qua_cuoi_khoa_ibfk_4`: `finalized_by` → `nhan_vien.id`.
- Index: INDEX `course_id`(`course_id`); INDEX `finalized_by`(`finalized_by`); UNIQUE `PRIMARY`(`enrollment_id`).
- Tệp migration có tham chiếu tên bảng: 42-class-assessments, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 42-class-assessments (ALTER TABLE), 57-simplify-course-finance-workflows (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\CompletionService.java.
- CHECK: ket_qua_cuoi_khoa_chk_1: (`decision` in (_utf8mb4\'PASS\',_utf8mb4\'FAIL\',_utf8mb4\'FINANCIAL_HOLD\'))

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `enrollment_id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `course_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `duration_hours` | `int` | NO | `Ôêà` |  |  |  |
| `final_score` | `decimal(5,2)` | NO | `Ôêà` |  |  |  |
| `attended_lessons` | `int` | NO | `Ôêà` |  |  |  |
| `total_lessons` | `int` | NO | `Ôêà` |  |  |  |
| `attendance_percent` | `decimal(5,2)` | NO | `Ôêà` |  |  |  |
| `pass_score` | `decimal(5,2)` | NO | `Ôêà` |  |  |  |
| `minimum_attendance` | `decimal(5,2)` | NO | `Ôêà` |  |  |  |
| `decision` | `varchar(20)` | NO | `Ôêà` |  |  |  |
| `finalized_by` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `finalized_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |

## `lich_thi`

- Nhóm: Thi cử và chứng chỉ. Loại: BASE TABLE. Dòng: 3.
- Chức năng: Lịch kỳ thi và giám thị được phân công.
- Khóa chính: `id`.
- Khóa ngoại: `fk_exam_invigilator`: `invigilator_id` → `nhan_vien.id`; `lich_thi_ibfk_1`: `class_id` → `lop_hoc.id`.
- Index: UNIQUE `class_id`(`class_id,starts_at`); INDEX `invigilator_id`(`invigilator_id`); UNIQUE `PRIMARY`(`id`).
- Tệp migration có tham chiếu tên bảng: 42-class-assessments, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 42-class-assessments (ALTER TABLE), 57-simplify-course-finance-workflows (ALTER TABLE).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\controller\ExamManagementController.java, src\main\java\vn\edu\center\controller\MockExamController.java, src\main\java\vn\edu\center\controller\TimetableController.java, src\main\java\vn\edu\center\service\AcademicService.java, src\main\java\vn\edu\center\service\BusinessTimeService.java, src\main\java\vn\edu\center\service\CompletionService.java, src\main\java\vn\edu\center\service\DemoPreparationService.java, src\main\java\vn\edu\center\service\RoomSchedulingService.java, src\main\java\vn\edu\center\service\WorkQueueService.java.
- CHECK: lich_thi_chk_1: (`ends_at` > `starts_at`); lich_thi_chk_2: (`exam_format` in (_utf8mb4\'ONSITE\',_utf8mb4\'ONLINE\')); lich_thi_chk_3: (`grade_weight` > 0)

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `varchar(36)` | NO | `Ôêà` | PRI |  |  |
| `class_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `title` | `varchar(150)` | NO | `Ôêà` |  |  |  |
| `starts_at` | `datetime` | NO | `Ôêà` |  |  |  |
| `ends_at` | `datetime` | NO | `Ôêà` |  |  |  |
| `room` | `varchar(100)` | NO | `Ôêà` |  |  |  |
| `exam_format` | `varchar(10)` | NO | `ONSITE` |  |  |  |
| `invigilator_id` | `varchar(36)` | YES | `Ôêà` | MUL |  |  |
| `grade_weight` | `decimal(6,2)` | NO | `1.00` |  |  |  |
| `exam_kind` | `enum('MIDTERM','FINAL','QUIZ','LEGACY_MOCK')` | YES | `Ôêà` |  |  |  |

## `thong_bao`

- Nhóm: Thông báo. Loại: BASE TABLE. Dòng: 10.
- Chức năng: Hộp thư thông báo dùng chung, theo người nhận và trạng thái đã đọc.
- Khóa chính: `id`.
- Khóa ngoại: `fk_app_notification_user`: `recipient_user_id` → `nguoi_dung.id`.
- Index: INDEX `idx_app_notification_inbox`(`recipient_user_id,created_at,id`); INDEX `idx_app_notification_unread`(`recipient_user_id,read_at`); UNIQUE `PRIMARY`(`id`); UNIQUE `uq_app_notification_event`(`recipient_user_id,event_key`).
- Tệp migration có tham chiếu tên bảng: 53-portal-notifications, 57-simplify-course-finance-workflows.
- DDL tĩnh nhận diện được: 53-portal-notifications (CREATE TABLE), 57-simplify-course-finance-workflows (RENAME TABLE, DROP TABLE/VIEW).
- Backend: có tham chiếu tĩnh tại src\main\java\vn\edu\center\service\NotificationService.java.

| Cột | Kiểu | NULL | Mặc định | Khóa/index | Ràng đột/cột phát sinh | Ghi chú |
|---|---|---:|---|---|---|---|
| `id` | `bigint` | NO | `Ôêà` | PRI | auto_increment |  |
| `recipient_user_id` | `varchar(36)` | NO | `Ôêà` | MUL |  |  |
| `event_key` | `varchar(64)` | NO | `Ôêà` |  |  |  |
| `type` | `varchar(32)` | NO | `ACTIVITY` |  |  |  |
| `message` | `varchar(500)` | NO | `Ôêà` |  |  |  |
| `href` | `varchar(80)` | YES | `Ôêà` |  |  |  |
| `created_at` | `datetime` | NO | `CURRENT_TIMESTAMP` |  | DEFAULT_GENERATED |  |
| `read_at` | `datetime` | YES | `Ôêà` |  |  |  |
