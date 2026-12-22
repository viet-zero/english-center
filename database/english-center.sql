-- RED ENGLISH - SINGLE FRESH-INSTALL SCHEMA (MySQL 8.0.16+)
-- Select an EMPTY database before importing this file.
-- Contains all current tables, views, constraints, five roles and retention defaults.
-- Includes the account changes formerly numbered M58, M59 and M60.
-- Contains no accounts, password hashes, production rows or sample financial transactions.
-- No DROP/DELETE/UPDATE and no fixed database name. Not an in-place upgrade script.
-- Do not use --force. Existing databases must not be overwritten with this installer.
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
SET @RED_ENGLISH_OLD_FK_CHECKS = @@FOREIGN_KEY_CHECKS;
SET FOREIGN_KEY_CHECKS = 0;

-- Table: bien_nhan_thanh_toan
CREATE TABLE `bien_nhan_thanh_toan` (
  `reference` varchar(100) NOT NULL,
  `order_code` bigint NOT NULL,
  `amount` bigint NOT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `received_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `resolution` varchar(20) DEFAULT NULL,
  `resolved_by` varchar(36) DEFAULT NULL,
  `resolved_at` datetime DEFAULT NULL,
  `target_class_id` varchar(36) DEFAULT NULL,
  `resolved_invoice_id` varchar(36) DEFAULT NULL,
  `resolution_note` varchar(255) DEFAULT NULL,
  `adjustment_refund` decimal(15,2) NOT NULL DEFAULT '0.00',
  `adjustment_refund_reference` varchar(100) DEFAULT NULL,
  PRIMARY KEY (`reference`),
  UNIQUE KEY `uq_review_adjustment_refund_reference` (`adjustment_refund_reference`),
  KEY `order_code` (`order_code`),
  KEY `resolved_by` (`resolved_by`),
  KEY `target_class_id` (`target_class_id`),
  KEY `resolved_invoice_id` (`resolved_invoice_id`),
  CONSTRAINT `bien_nhan_thanh_toan_ibfk_1` FOREIGN KEY (`order_code`) REFERENCES `don_thanh_toan` (`order_code`),
  CONSTRAINT `bien_nhan_thanh_toan_ibfk_2` FOREIGN KEY (`resolved_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `bien_nhan_thanh_toan_ibfk_3` FOREIGN KEY (`target_class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `bien_nhan_thanh_toan_ibfk_4` FOREIGN KEY (`resolved_invoice_id`) REFERENCES `hoa_don` (`id`),
  CONSTRAINT `bien_nhan_thanh_toan_chk_1` CHECK ((`adjustment_refund` >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: ca_lam_viec
CREATE TABLE `ca_lam_viec` (
  `id` varchar(36) NOT NULL,
  `employee_id` varchar(36) NOT NULL,
  `work_day` date NOT NULL,
  `starts` time NOT NULL,
  `ends` time NOT NULL,
  `note` varchar(150) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `employee_id` (`employee_id`,`work_day`,`starts`),
  KEY `work_day` (`work_day`),
  CONSTRAINT `ca_lam_viec_ibfk_1` FOREIGN KEY (`employee_id`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `ca_lam_viec_chk_1` CHECK ((`ends` > `starts`))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: ca_lam_viec_hang_tuan
CREATE TABLE `ca_lam_viec_hang_tuan` (
  `id` varchar(36) NOT NULL,
  `employee_id` varchar(36) NOT NULL,
  `weekday` tinyint NOT NULL,
  `effective_from` date NOT NULL,
  `starts` time NOT NULL,
  `ends` time NOT NULL,
  `note` varchar(150) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_weekly_shift_employee` (`employee_id`,`weekday`,`effective_from`),
  CONSTRAINT `fk_weekly_shift_employee` FOREIGN KEY (`employee_id`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `ca_lam_viec_hang_tuan_chk_1` CHECK ((`weekday` between 0 and 6)),
  CONSTRAINT `ca_lam_viec_hang_tuan_chk_2` CHECK ((`ends` > `starts`))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: cash_handover
CREATE TABLE `cash_handover` (
  `order_code` bigint NOT NULL,
  `reported_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `received_by` varchar(36) DEFAULT NULL,
  `received_at` datetime DEFAULT NULL,
  `handed_to` varchar(36) DEFAULT NULL,
  `handed_at` datetime DEFAULT NULL,
  `declared_amount` decimal(15,2) NOT NULL,
  `actual_handed_amount` decimal(15,2) DEFAULT NULL,
  `legacy_actual_unrecorded` tinyint(1) NOT NULL DEFAULT '0',
  `discrepancy_reason` varchar(1000) DEFAULT NULL,
  `legacy_batch_id` bigint DEFAULT NULL,
  `legacy_cashbook_entry_id` bigint DEFAULT NULL,
  `cashbook_recorded_by` varchar(36) DEFAULT NULL,
  `cashbook_recorded_at` datetime DEFAULT NULL,
  PRIMARY KEY (`order_code`),
  KEY `received_by` (`received_by`),
  KEY `handed_to` (`handed_to`),
  CONSTRAINT `cash_handover_ibfk_1` FOREIGN KEY (`order_code`) REFERENCES `don_thanh_toan` (`order_code`),
  CONSTRAINT `cash_handover_ibfk_2` FOREIGN KEY (`received_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `cash_handover_ibfk_3` FOREIGN KEY (`handed_to`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `cash_handover_chk_1` CHECK ((((`received_by` is null) and (`received_at` is null)) or ((`received_by` is not null) and (`received_at` is not null)))),
  CONSTRAINT `cash_handover_chk_2` CHECK ((((`handed_to` is null) and (`handed_at` is null)) or ((`handed_to` is not null) and (`handed_at` is not null) and (`received_by` is not null)))),
  CONSTRAINT `chk_cash_handover_actual` CHECK (((`actual_handed_amount` is null) or (`actual_handed_amount` >= 0))),
  CONSTRAINT `chk_cash_handover_declared` CHECK ((`declared_amount` >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: cau_hinh_bao_luu
CREATE TABLE `cau_hinh_bao_luu` (
  `id` tinyint NOT NULL,
  `max_elapsed_percent` tinyint NOT NULL DEFAULT '50',
  `validity_months` smallint NOT NULL DEFAULT '6',
  `max_holds_per_enrollment` tinyint NOT NULL DEFAULT '1',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  CONSTRAINT `chk_retention_policy_id` CHECK ((`id` = 1)),
  CONSTRAINT `chk_retention_policy_values` CHECK (((`max_elapsed_percent` between 1 and 50) and (`validity_months` between 1 and 36) and (`max_holds_per_enrollment` = 1)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: chung_chi
CREATE TABLE `chung_chi` (
  `id` varchar(36) NOT NULL,
  `certificate_number` bigint NOT NULL AUTO_INCREMENT,
  `verification_token` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `course_id` varchar(36) NOT NULL,
  `student_name` varchar(150) NOT NULL,
  `course_name` varchar(150) NOT NULL,
  `final_score` decimal(5,2) NOT NULL,
  `attendance_percent` decimal(5,2) NOT NULL,
  `issued_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `issued_by` varchar(36) NOT NULL,
  `pdf` mediumblob,
  `grading_model` varchar(12) NOT NULL DEFAULT 'LEGACY',
  PRIMARY KEY (`id`),
  UNIQUE KEY `certificate_number` (`certificate_number`),
  UNIQUE KEY `verification_token` (`verification_token`),
  UNIQUE KEY `student_id` (`student_id`,`course_id`),
  KEY `course_id` (`course_id`),
  KEY `issued_by` (`issued_by`),
  CONSTRAINT `chung_chi_ibfk_1` FOREIGN KEY (`student_id`) REFERENCES `hoc_vien` (`id`),
  CONSTRAINT `chung_chi_ibfk_2` FOREIGN KEY (`course_id`) REFERENCES `khoa_hoc` (`id`),
  CONSTRAINT `chung_chi_ibfk_3` FOREIGN KEY (`issued_by`) REFERENCES `nhan_vien` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: dang_ky_hoc
CREATE TABLE `dang_ky_hoc` (
  `id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `class_id` varchar(36) DEFAULT NULL,
  `registered_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `applied_tuition` decimal(15,2) NOT NULL,
  `status` varchar(30) NOT NULL DEFAULT 'CONFIRMED',
  `course_priced` tinyint(1) NOT NULL DEFAULT '0',
  `preferred_shift` varchar(10) DEFAULT NULL,
  `course_id` varchar(36) DEFAULT NULL,
  `preferred_sessions` tinyint DEFAULT NULL,
  `preferred_days` varchar(13) DEFAULT NULL,
  `preference_note` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `student_id` (`student_id`,`class_id`),
  KEY `idx_class_status` (`class_id`,`status`),
  KEY `fk_enrollment_course` (`course_id`),
  CONSTRAINT `dang_ky_hoc_ibfk_1` FOREIGN KEY (`student_id`) REFERENCES `hoc_vien` (`id`),
  CONSTRAINT `dang_ky_hoc_ibfk_2` FOREIGN KEY (`class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `fk_enrollment_course` FOREIGN KEY (`course_id`) REFERENCES `khoa_hoc` (`id`),
  CONSTRAINT `chk_enrollment_class_or_course` CHECK (((`class_id` is not null) or (`course_id` is not null))),
  CONSTRAINT `chk_enrollment_status` CHECK ((`status` in (_utf8mb4'PENDING_PAYMENT',_utf8mb4'PAID_PENDING_ASSIGNMENT',_utf8mb4'CONFIRMED',_utf8mb4'CANCELLED',_utf8mb4'COMPLETED',_utf8mb4'ON_HOLD',_utf8mb4'FAILED'))),
  CONSTRAINT `dang_ky_hoc_chk_1` CHECK ((`applied_tuition` >= 0)),
  CONSTRAINT `dang_ky_hoc_chk_2` CHECK ((`preferred_shift` in (_utf8mb4'MORNING',_utf8mb4'AFTERNOON',_utf8mb4'EVENING'))),
  CONSTRAINT `dang_ky_hoc_chk_3` CHECK ((`preferred_sessions` between 1 and 7))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: dang_ky_thi_thu
CREATE TABLE `dang_ky_thi_thu` (
  `exam_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `registered_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `components` json DEFAULT NULL,
  `score` decimal(5,2) DEFAULT NULL,
  PRIMARY KEY (`exam_id`,`student_id`),
  KEY `student_id` (`student_id`),
  CONSTRAINT `dang_ky_thi_thu_ibfk_1` FOREIGN KEY (`exam_id`) REFERENCES `dot_thi_thu` (`id`),
  CONSTRAINT `dang_ky_thi_thu_ibfk_2` FOREIGN KEY (`student_id`) REFERENCES `hoc_vien` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: diem_danh
CREATE TABLE `diem_danh` (
  `lesson_id` varchar(36) NOT NULL,
  `enrollment_id` varchar(36) NOT NULL,
  `attendance_status` varchar(10) NOT NULL,
  PRIMARY KEY (`lesson_id`,`enrollment_id`),
  KEY `enrollment_id` (`enrollment_id`),
  CONSTRAINT `diem_danh_ibfk_1` FOREIGN KEY (`lesson_id`) REFERENCES `lich_hoc` (`id`),
  CONSTRAINT `diem_danh_ibfk_2` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc` (`id`),
  CONSTRAINT `diem_danh_chk_1` CHECK ((`attendance_status` in (_cp850'PRESENT',_cp850'ABSENT',_cp850'LATE',_cp850'EXCUSED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: diem_thi
CREATE TABLE `diem_thi` (
  `exam_id` varchar(36) NOT NULL,
  `enrollment_id` varchar(36) NOT NULL,
  `score` decimal(5,2) NOT NULL,
  `listening` decimal(5,2) DEFAULT NULL,
  `reading_score` decimal(5,2) DEFAULT NULL,
  `writing` decimal(3,1) DEFAULT NULL,
  `speaking` decimal(3,1) DEFAULT NULL,
  PRIMARY KEY (`exam_id`,`enrollment_id`),
  KEY `enrollment_id` (`enrollment_id`),
  CONSTRAINT `diem_thi_ibfk_1` FOREIGN KEY (`exam_id`) REFERENCES `lich_thi` (`id`),
  CONSTRAINT `diem_thi_ibfk_2` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc` (`id`),
  CONSTRAINT `diem_thi_chk_1` CHECK ((`score` between 0 and 990))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: don_thanh_toan
CREATE TABLE `don_thanh_toan` (
  `order_code` bigint NOT NULL,
  `display_number` bigint unsigned NOT NULL AUTO_INCREMENT,
  `student_id` varchar(36) NOT NULL,
  `class_id` varchar(36) DEFAULT NULL,
  `amount` int NOT NULL,
  `link_id` varchar(64) DEFAULT NULL,
  `checkout_url` varchar(512) DEFAULT NULL,
  `invoice_id` varchar(36) DEFAULT NULL,
  `status` varchar(30) NOT NULL DEFAULT 'PENDING',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `provider` varchar(10) NOT NULL DEFAULT 'PAYOS',
  `receiving_account` varchar(50) DEFAULT NULL,
  `tuition_amount` int NOT NULL,
  `discount_amount` int NOT NULL DEFAULT '0',
  `coupon_id` varchar(36) DEFAULT NULL,
  `coupon_code` varchar(30) DEFAULT NULL,
  `preferred_shift` varchar(10) DEFAULT NULL,
  `preferred_days` varchar(13) DEFAULT NULL,
  `created_by_staff_id` varchar(36) DEFAULT NULL,
  `course_id` varchar(36) DEFAULT NULL,
  `auto_place` tinyint(1) NOT NULL DEFAULT '0',
  `checkout_expires_at` datetime(6) DEFAULT NULL,
  `transfer_reported_at` datetime(6) DEFAULT NULL,
  `retention_credit_applied` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`order_code`),
  UNIQUE KEY `uq_payment_display_number` (`display_number`),
  KEY `class_id` (`class_id`),
  KEY `invoice_id` (`invoice_id`),
  KEY `student_id` (`student_id`,`created_at`),
  KEY `coupon_id` (`coupon_id`),
  KEY `fk_cash_order_creator` (`created_by_staff_id`),
  KEY `idx_cash_order_creator` (`provider`,`status`,`created_at`),
  KEY `fk_payment_order_course` (`course_id`),
  KEY `idx_checkout_expiry` (`status`,`checkout_expires_at`),
  CONSTRAINT `don_thanh_toan_ibfk_1` FOREIGN KEY (`student_id`) REFERENCES `hoc_vien` (`id`),
  CONSTRAINT `don_thanh_toan_ibfk_2` FOREIGN KEY (`class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `don_thanh_toan_ibfk_3` FOREIGN KEY (`invoice_id`) REFERENCES `hoa_don` (`id`),
  CONSTRAINT `don_thanh_toan_ibfk_4` FOREIGN KEY (`coupon_id`) REFERENCES `ma_giam_gia` (`id`),
  CONSTRAINT `fk_cash_order_creator` FOREIGN KEY (`created_by_staff_id`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `fk_payment_order_course` FOREIGN KEY (`course_id`) REFERENCES `khoa_hoc` (`id`),
  CONSTRAINT `chk_payment_order_class_or_counter_course` CHECK (((`class_id` is not null) or ((`course_id` is not null) and (`provider` in (_utf8mb4'COUNTER',_utf8mb4'SEPAY'))))),
  CONSTRAINT `don_thanh_toan_chk_1` CHECK (((`amount` >= 0) and (`discount_amount` >= 0) and (`retention_credit_applied` >= 0) and (`tuition_amount` >= (`discount_amount` + `retention_credit_applied`)) and (`amount` = ((`tuition_amount` - `discount_amount`) - `retention_credit_applied`)))),
  CONSTRAINT `don_thanh_toan_chk_2` CHECK ((`preferred_shift` in (_utf8mb4'MORNING',_utf8mb4'AFTERNOON',_utf8mb4'EVENING')))
) ENGINE=InnoDB AUTO_INCREMENT=8 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: dot_thi_thu
CREATE TABLE `dot_thi_thu` (
  `id` varchar(36) NOT NULL,
  `course_id` varchar(36) NOT NULL,
  `teacher_id` varchar(36) NOT NULL,
  `room_id` varchar(36) NOT NULL,
  `title` varchar(150) NOT NULL,
  `capacity` int NOT NULL,
  `grading_model` enum('GENERAL_10','TOEIC_LR','IELTS') NOT NULL,
  `opens_at` datetime NOT NULL,
  `closes_at` datetime NOT NULL,
  `starts_at` datetime NOT NULL,
  `ends_at` datetime NOT NULL,
  `published_at` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `course_id` (`course_id`,`starts_at`),
  KEY `room_id` (`room_id`,`starts_at`),
  KEY `teacher_id` (`teacher_id`,`starts_at`),
  CONSTRAINT `dot_thi_thu_ibfk_1` FOREIGN KEY (`course_id`) REFERENCES `khoa_hoc` (`id`),
  CONSTRAINT `dot_thi_thu_ibfk_2` FOREIGN KEY (`teacher_id`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `dot_thi_thu_ibfk_3` FOREIGN KEY (`room_id`) REFERENCES `phong_hoc` (`id`),
  CONSTRAINT `dot_thi_thu_chk_1` CHECK ((`capacity` > 0)),
  CONSTRAINT `dot_thi_thu_chk_2` CHECK (((`opens_at` < `closes_at`) and (`closes_at` <= `starts_at`) and (`starts_at` < `ends_at`)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: gia_tri_bao_luu
CREATE TABLE `gia_tri_bao_luu` (
  `id` varchar(36) NOT NULL,
  `source_enrollment_id` varchar(36) NOT NULL,
  `source_request_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `original_paid` decimal(15,2) NOT NULL,
  `original_value` decimal(15,2) NOT NULL,
  `remaining_value` decimal(15,2) NOT NULL,
  `expires_at` datetime NOT NULL,
  `status` varchar(16) NOT NULL DEFAULT 'AVAILABLE',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_retention_source_enrollment` (`source_enrollment_id`),
  UNIQUE KEY `uq_retention_source_request` (`source_request_id`),
  KEY `idx_retention_student_status` (`student_id`,`status`,`expires_at`),
  CONSTRAINT `fk_retention_enrollment` FOREIGN KEY (`source_enrollment_id`) REFERENCES `dang_ky_hoc` (`id`),
  CONSTRAINT `fk_retention_request` FOREIGN KEY (`source_request_id`) REFERENCES `yeu_cau_hoc_vien` (`id`),
  CONSTRAINT `fk_retention_student` FOREIGN KEY (`student_id`) REFERENCES `hoc_vien` (`id`),
  CONSTRAINT `chk_retention_amounts` CHECK (((`original_paid` >= 0) and (`original_value` >= 0) and (`remaining_value` >= 0) and (`remaining_value` <= `original_value`))),
  CONSTRAINT `chk_retention_status` CHECK ((`status` in (_utf8mb4'AVAILABLE',_utf8mb4'PARTIAL',_utf8mb4'EXHAUSTED',_utf8mb4'EXPIRED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: giao_dich
CREATE TABLE `giao_dich` (
  `id` varchar(36) NOT NULL,
  `invoice_id` varchar(36) NOT NULL,
  `collected_by` varchar(36) DEFAULT NULL,
  `amount` decimal(15,2) NOT NULL,
  `paid_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `method` varchar(20) NOT NULL,
  `reference_code` varchar(100) NOT NULL,
  `status` varchar(20) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `reference_code` (`reference_code`),
  KEY `collected_by` (`collected_by`),
  KEY `idx_invoice_status` (`invoice_id`,`status`),
  CONSTRAINT `giao_dich_ibfk_1` FOREIGN KEY (`invoice_id`) REFERENCES `hoa_don` (`id`),
  CONSTRAINT `giao_dich_ibfk_2` FOREIGN KEY (`collected_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `giao_dich_chk_1` CHECK ((`amount` > 0)),
  CONSTRAINT `giao_dich_chk_2` CHECK ((`method` in (_utf8mb4'CASH',_utf8mb4'BANK_TRANSFER'))),
  CONSTRAINT `giao_dich_chk_3` CHECK ((`status` in (_utf8mb4'SUCCESS',_utf8mb4'FAILED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: hoa_don
CREATE TABLE `hoa_don` (
  `id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `enrollment_id` varchar(36) NOT NULL,
  `tuition_amount` decimal(15,2) NOT NULL,
  `legacy_detail_id` varchar(36) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `discount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `total_due` decimal(15,2) NOT NULL,
  `total_paid` decimal(15,2) NOT NULL DEFAULT '0.00',
  `status` varchar(20) NOT NULL DEFAULT 'UNPAID',
  `invoice_number` bigint NOT NULL AUTO_INCREMENT,
  `voucher_id` varchar(36) DEFAULT NULL,
  `retention_credit_applied` decimal(15,2) NOT NULL DEFAULT '0.00',
  PRIMARY KEY (`id`),
  UNIQUE KEY `invoice_number` (`invoice_number`),
  UNIQUE KEY `uq_invoice_enrollment` (`enrollment_id`),
  UNIQUE KEY `uq_invoice_legacy_detail` (`legacy_detail_id`),
  KEY `student_id` (`student_id`),
  KEY `voucher_id` (`voucher_id`),
  CONSTRAINT `fk_invoice_enrollment` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc` (`id`),
  CONSTRAINT `hoa_don_ibfk_1` FOREIGN KEY (`student_id`) REFERENCES `hoc_vien` (`id`),
  CONSTRAINT `hoa_don_ibfk_2` FOREIGN KEY (`voucher_id`) REFERENCES `ma_giam_gia` (`id`),
  CONSTRAINT `chk_invoice_tuition_balance` CHECK ((`tuition_amount` = ((`total_due` + `discount`) + `retention_credit_applied`))),
  CONSTRAINT `hoa_don_chk_1` CHECK (((`discount` >= 0) and (`retention_credit_applied` >= 0))),
  CONSTRAINT `hoa_don_chk_2` CHECK ((`total_due` >= 0)),
  CONSTRAINT `hoa_don_chk_3` CHECK (((`total_paid` >= 0) and (`total_paid` <= `total_due`))),
  CONSTRAINT `hoa_don_chk_4` CHECK ((((`status` = _utf8mb4'UNPAID') and (`total_paid` = 0) and (`total_due` > 0)) or ((`status` = _utf8mb4'PARTIAL') and (`total_paid` > 0) and (`total_paid` < `total_due`)) or ((`status` = _utf8mb4'PAID') and (`total_paid` = `total_due`))))
) ENGINE=InnoDB AUTO_INCREMENT=67 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: hoan_tien
CREATE TABLE `hoan_tien` (
  `id` varchar(36) NOT NULL,
  `request_id` varchar(36) NOT NULL,
  `invoice_id` varchar(36) NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `employee_id` varchar(36) NOT NULL,
  `note` varchar(1000) NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `method` varchar(20) NOT NULL DEFAULT 'BANK_TRANSFER',
  PRIMARY KEY (`id`),
  UNIQUE KEY `request_id` (`request_id`),
  KEY `invoice_id` (`invoice_id`),
  KEY `employee_id` (`employee_id`),
  CONSTRAINT `hoan_tien_ibfk_1` FOREIGN KEY (`request_id`) REFERENCES `yeu_cau_hoc_vien` (`id`),
  CONSTRAINT `hoan_tien_ibfk_2` FOREIGN KEY (`invoice_id`) REFERENCES `hoa_don` (`id`),
  CONSTRAINT `hoan_tien_ibfk_3` FOREIGN KEY (`employee_id`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `hoan_tien_chk_1` CHECK ((`amount` >= 0)),
  CONSTRAINT `hoan_tien_chk_2` CHECK ((`method` in (_utf8mb4'CASH',_utf8mb4'BANK_TRANSFER')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: hoc_vien
CREATE TABLE `hoc_vien` (
  `id` varchar(36) NOT NULL,
  `user_id` varchar(36) NOT NULL,
  `student_code` varchar(30) NOT NULL,
  `entrance_score` decimal(5,2) DEFAULT NULL,
  `enrollment_date` date DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `entrance_grading_model` varchar(12) NOT NULL DEFAULT 'GENERAL_10',
  `reporting_excluded` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `user_id` (`user_id`),
  UNIQUE KEY `student_code` (`student_code`),
  CONSTRAINT `hoc_vien_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `nguoi_dung` (`id`),
  CONSTRAINT `hoc_vien_chk_1` CHECK (((`entrance_score` is null) or (`entrance_score` >= 0))),
  CONSTRAINT `hoc_vien_chk_2` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'ON_HOLD',_utf8mb4'GRADUATED',_utf8mb4'INACTIVE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: ket_qua_cuoi_khoa
CREATE TABLE `ket_qua_cuoi_khoa` (
  `enrollment_id` varchar(36) NOT NULL,
  `course_id` varchar(36) NOT NULL,
  `duration_hours` int NOT NULL,
  `final_score` decimal(5,2) NOT NULL,
  `attended_lessons` int NOT NULL,
  `total_lessons` int NOT NULL,
  `attendance_percent` decimal(5,2) NOT NULL,
  `pass_score` decimal(5,2) NOT NULL,
  `minimum_attendance` decimal(5,2) NOT NULL,
  `decision` varchar(20) NOT NULL,
  `finalized_by` varchar(36) NOT NULL,
  `finalized_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`enrollment_id`),
  KEY `course_id` (`course_id`),
  KEY `finalized_by` (`finalized_by`),
  CONSTRAINT `ket_qua_cuoi_khoa_ibfk_1` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc` (`id`),
  CONSTRAINT `ket_qua_cuoi_khoa_ibfk_2` FOREIGN KEY (`course_id`) REFERENCES `khoa_hoc` (`id`),
  CONSTRAINT `ket_qua_cuoi_khoa_ibfk_4` FOREIGN KEY (`finalized_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `ket_qua_cuoi_khoa_chk_1` CHECK ((`decision` in (_utf8mb4'PASS',_utf8mb4'FAIL',_utf8mb4'FINANCIAL_HOLD')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: khoa_hoc
CREATE TABLE `khoa_hoc` (
  `id` varchar(36) NOT NULL,
  `name` varchar(150) NOT NULL,
  `description` text,
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `tuition` decimal(15,2) DEFAULT NULL,
  `course_code` varchar(30) DEFAULT NULL,
  `duration_hours` int DEFAULT NULL,
  `entry_score` decimal(5,2) DEFAULT NULL,
  `pass_score` decimal(5,2) DEFAULT NULL,
  `catalog_listed` tinyint(1) NOT NULL DEFAULT '1',
  `grading_model` varchar(12) NOT NULL DEFAULT 'GENERAL_10',
  `learning_target` varchar(200) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `name` (`name`),
  UNIQUE KEY `uq_course_code` (`course_code`),
  CONSTRAINT `chk_course_entry_range` CHECK (((`entry_score` is null) or (`entry_score` between 0 and 990))),
  CONSTRAINT `khoa_hoc_chk_1` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'INACTIVE'))),
  CONSTRAINT `khoa_hoc_chk_2` CHECK ((`tuition` >= 0)),
  CONSTRAINT `khoa_hoc_chk_3` CHECK ((`duration_hours` > 0)),
  CONSTRAINT `khoa_hoc_chk_5` CHECK ((((`grading_model` = _utf8mb4'GENERAL_10') and (`pass_score` between 0 and 10)) or ((`grading_model` = _utf8mb4'TOEIC_LR') and (`pass_score` between 10 and 990) and ((`pass_score` % 5) = 0)) or ((`grading_model` = _utf8mb4'IELTS') and (`pass_score` between 0 and 9) and (((`pass_score` * 2) % 1) = 0))))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: legacy_coupon_scope_archive
CREATE TABLE `legacy_coupon_scope_archive` (
  `coupon_id` varchar(36) NOT NULL,
  `source_kind` varchar(12) NOT NULL,
  `course_id` varchar(36) DEFAULT NULL,
  `all_courses` tinyint(1) DEFAULT NULL,
  `archived_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY `uq_legacy_coupon_scope` (`coupon_id`,`source_kind`,`course_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: lich_hoc
CREATE TABLE `lich_hoc` (
  `id` varchar(36) NOT NULL,
  `class_id` varchar(36) NOT NULL,
  `room_id` varchar(36) NOT NULL,
  `lesson_date` date NOT NULL,
  `start_time` time NOT NULL,
  `end_time` time NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'SCHEDULED',
  `booked_by` varchar(36) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_room_schedule` (`room_id`,`lesson_date`,`start_time`,`end_time`),
  KEY `idx_class_schedule` (`class_id`,`lesson_date`),
  KEY `booked_by` (`booked_by`),
  CONSTRAINT `lich_hoc_ibfk_1` FOREIGN KEY (`class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `lich_hoc_ibfk_2` FOREIGN KEY (`room_id`) REFERENCES `phong_hoc` (`id`),
  CONSTRAINT `lich_hoc_ibfk_3` FOREIGN KEY (`booked_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `lich_hoc_chk_1` CHECK ((`end_time` > `start_time`)),
  CONSTRAINT `lich_hoc_chk_2` CHECK ((`status` in (_utf8mb4'SCHEDULED',_utf8mb4'COMPLETED',_utf8mb4'CANCELLED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: lich_su_xep_lop
CREATE TABLE `lich_su_xep_lop` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `enrollment_id` varchar(36) NOT NULL,
  `from_class_id` varchar(36) DEFAULT NULL,
  `to_class_id` varchar(36) DEFAULT NULL,
  `employee_id` varchar(36) NOT NULL,
  `action` varchar(12) NOT NULL,
  `performed_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_placement_history` (`enrollment_id`,`performed_at`),
  KEY `from_class_id` (`from_class_id`),
  KEY `to_class_id` (`to_class_id`),
  KEY `employee_id` (`employee_id`),
  CONSTRAINT `lich_su_xep_lop_ibfk_1` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc` (`id`),
  CONSTRAINT `lich_su_xep_lop_ibfk_2` FOREIGN KEY (`from_class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `lich_su_xep_lop_ibfk_3` FOREIGN KEY (`to_class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `lich_su_xep_lop_ibfk_4` FOREIGN KEY (`employee_id`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `lich_su_xep_lop_chk_1` CHECK ((`action` in (_cp850'ASSIGN',_cp850'TRANSFER',_cp850'UNASSIGN')))
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: lich_thi
CREATE TABLE `lich_thi` (
  `id` varchar(36) NOT NULL,
  `class_id` varchar(36) NOT NULL,
  `title` varchar(150) NOT NULL,
  `starts_at` datetime NOT NULL,
  `ends_at` datetime NOT NULL,
  `room` varchar(100) NOT NULL,
  `exam_format` varchar(10) NOT NULL DEFAULT 'ONSITE',
  `invigilator_id` varchar(36) DEFAULT NULL,
  `grade_weight` decimal(6,2) NOT NULL DEFAULT '1.00',
  `exam_kind` enum('MIDTERM','FINAL','QUIZ','LEGACY_MOCK') DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `class_id` (`class_id`,`starts_at`),
  KEY `invigilator_id` (`invigilator_id`),
  CONSTRAINT `fk_exam_invigilator` FOREIGN KEY (`invigilator_id`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `lich_thi_ibfk_1` FOREIGN KEY (`class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `lich_thi_chk_1` CHECK ((`ends_at` > `starts_at`)),
  CONSTRAINT `lich_thi_chk_2` CHECK ((`exam_format` in (_utf8mb4'ONSITE',_utf8mb4'ONLINE'))),
  CONSTRAINT `lich_thi_chk_3` CHECK ((`grade_weight` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: lop_hoc
CREATE TABLE `lop_hoc` (
  `id` varchar(36) NOT NULL,
  `course_id` varchar(36) NOT NULL,
  `class_name` varchar(150) DEFAULT NULL,
  `class_sequence` int DEFAULT NULL,
  `tuition` decimal(15,2) DEFAULT NULL,
  `duration_hours` int DEFAULT NULL,
  `offering_status` varchar(20) DEFAULT NULL,
  `teacher_id` varchar(36) NOT NULL,
  `class_code` varchar(30) NOT NULL,
  `start_date` date NOT NULL,
  `end_date` date NOT NULL,
  `max_students` int NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'OPEN',
  `completion_pass_score` decimal(5,2) NOT NULL DEFAULT '5.00',
  `completion_attendance` decimal(5,2) NOT NULL DEFAULT '80.00',
  `finalized_at` datetime DEFAULT NULL,
  `finalized_by` varchar(36) DEFAULT NULL,
  `grading_model` varchar(12) NOT NULL DEFAULT 'LEGACY',
  `submitted_at` datetime DEFAULT NULL,
  `reviewed_at` datetime DEFAULT NULL,
  `reviewed_by` varchar(36) DEFAULT NULL,
  `learning_target` varchar(200) DEFAULT NULL,
  `midterm_weight` decimal(5,2) NOT NULL DEFAULT '30.00',
  `final_only` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `class_code` (`class_code`),
  KEY `teacher_id` (`teacher_id`),
  KEY `finalized_by` (`finalized_by`),
  KEY `reviewed_by` (`reviewed_by`),
  KEY `idx_class_course` (`course_id`),
  CONSTRAINT `fk_class_course` FOREIGN KEY (`course_id`) REFERENCES `khoa_hoc` (`id`),
  CONSTRAINT `lop_hoc_ibfk_2` FOREIGN KEY (`teacher_id`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `lop_hoc_ibfk_3` FOREIGN KEY (`finalized_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `lop_hoc_ibfk_4` FOREIGN KEY (`reviewed_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `lop_hoc_chk_1` CHECK ((`end_date` >= `start_date`)),
  CONSTRAINT `lop_hoc_chk_2` CHECK ((`max_students` > 0)),
  CONSTRAINT `lop_hoc_chk_3` CHECK ((`status` in (_utf8mb4'OPEN',_utf8mb4'IN_PROGRESS',_utf8mb4'CLOSED',_utf8mb4'CANCELLED'))),
  CONSTRAINT `lop_hoc_chk_5` CHECK ((`completion_attendance` between 0 and 100)),
  CONSTRAINT `lop_hoc_chk_6` CHECK ((((`grading_model` in (_utf8mb4'LEGACY',_utf8mb4'GENERAL_10')) and (`completion_pass_score` between 0 and 10)) or ((`grading_model` = _utf8mb4'IELTS') and (`completion_pass_score` between 0 and 9) and (((`completion_pass_score` * 2) % 1) = 0)) or ((`grading_model` = _utf8mb4'TOEIC_LR') and (`completion_pass_score` between 10 and 990) and ((`completion_pass_score` % 5) = 0)))),
  CONSTRAINT `lop_hoc_chk_7` CHECK ((`midterm_weight` between 0 and 100))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: lop_hoc_code_sequence
CREATE TABLE `lop_hoc_code_sequence` (
  `code_prefix` varchar(20) NOT NULL,
  `next_number` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`code_prefix`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: luot_dung_ma
CREATE TABLE `luot_dung_ma` (
  `coupon_id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `order_code` bigint NOT NULL,
  `invoice_id` varchar(36) NOT NULL,
  `used_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`coupon_id`,`student_id`),
  UNIQUE KEY `order_code` (`order_code`),
  UNIQUE KEY `invoice_id` (`invoice_id`),
  KEY `student_id` (`student_id`),
  CONSTRAINT `luot_dung_ma_ibfk_1` FOREIGN KEY (`coupon_id`) REFERENCES `ma_giam_gia` (`id`),
  CONSTRAINT `luot_dung_ma_ibfk_2` FOREIGN KEY (`student_id`) REFERENCES `hoc_vien` (`id`),
  CONSTRAINT `luot_dung_ma_ibfk_3` FOREIGN KEY (`order_code`) REFERENCES `don_thanh_toan` (`order_code`),
  CONSTRAINT `luot_dung_ma_ibfk_4` FOREIGN KEY (`invoice_id`) REFERENCES `hoa_don` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: ma_giam_gia
CREATE TABLE `ma_giam_gia` (
  `id` varchar(36) NOT NULL,
  `code` varchar(30) NOT NULL,
  `name` varchar(100) NOT NULL,
  `amount` int NOT NULL,
  `starts_at` datetime NOT NULL,
  `expires_at` datetime NOT NULL,
  `max_uses` int DEFAULT '1',
  `status` varchar(10) NOT NULL,
  `discount_type` enum('FIXED_AMOUNT','PERCENTAGE') NOT NULL DEFAULT 'FIXED_AMOUNT',
  `max_discount` int DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`),
  CONSTRAINT `chk_coupon_discount_terms` CHECK ((((`discount_type` = _utf8mb4'FIXED_AMOUNT') and (`max_discount` is null)) or ((`discount_type` = _utf8mb4'PERCENTAGE') and (`amount` between 1 and 100) and ((`max_discount` is null) or (`max_discount` > 0))))),
  CONSTRAINT `ma_giam_gia_chk_1` CHECK ((`amount` > 0)),
  CONSTRAINT `ma_giam_gia_chk_2` CHECK ((`max_uses` > 0)),
  CONSTRAINT `ma_giam_gia_chk_3` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'INACTIVE'))),
  CONSTRAINT `ma_giam_gia_chk_4` CHECK ((`expires_at` > `starts_at`))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: ma_giam_gia_code_sequence
CREATE TABLE `ma_giam_gia_code_sequence` (
  `sequence_id` tinyint unsigned NOT NULL,
  `last_code_number` bigint unsigned NOT NULL,
  PRIMARY KEY (`sequence_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: ma_nhan_vien_tu_tang
CREATE TABLE `ma_nhan_vien_tu_tang` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=100007 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: nguoi_dung
CREATE TABLE `nguoi_dung` (
  `id` varchar(36) NOT NULL,
  `full_name` varchar(150) NOT NULL,
  `birth_date` date DEFAULT NULL,
  `gender` varchar(20) DEFAULT NULL,
  `identity_number` varchar(20) DEFAULT NULL,
  `phone` varchar(20) DEFAULT NULL,
  `email` varchar(254) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `identity_number` (`identity_number`),
  KEY `idx_nguoi_dung_phone_contact` (`phone`),
  KEY `idx_nguoi_dung_email_contact` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: nhan_vien
CREATE TABLE `nhan_vien` (
  `id` varchar(36) NOT NULL,
  `user_id` varchar(36) NOT NULL,
  `employee_code` varchar(30) NOT NULL,
  `position` varchar(100) DEFAULT NULL,
  `specialization` varchar(255) DEFAULT NULL,
  `biography` text,
  `hire_date` date DEFAULT NULL,
  `deleted` tinyint(1) NOT NULL DEFAULT '0',
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `qualifications` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `user_id` (`user_id`),
  UNIQUE KEY `employee_code` (`employee_code`),
  CONSTRAINT `nhan_vien_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `nguoi_dung` (`id`),
  CONSTRAINT `nhan_vien_chk_1` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'INACTIVE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: password_reset
CREATE TABLE `password_reset` (
  `account_id` varchar(36) NOT NULL,
  `token_hash` char(64) NOT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `expires_at` datetime(6) NOT NULL,
  `used_at` datetime DEFAULT NULL,
  PRIMARY KEY (`account_id`),
  UNIQUE KEY `token_hash` (`token_hash`),
  CONSTRAINT `password_reset_ibfk_1` FOREIGN KEY (`account_id`) REFERENCES `tai_khoan` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: phong_hoc
CREATE TABLE `phong_hoc` (
  `id` varchar(36) NOT NULL,
  `name` varchar(100) NOT NULL,
  `capacity` int NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'AVAILABLE',
  PRIMARY KEY (`id`),
  UNIQUE KEY `name` (`name`),
  CONSTRAINT `phong_hoc_chk_1` CHECK ((`capacity` > 0)),
  CONSTRAINT `phong_hoc_chk_2` CHECK ((`status` in (_cp850'AVAILABLE',_cp850'MAINTENANCE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: sepay_su_kien
CREATE TABLE `sepay_su_kien` (
  `reference` varchar(100) NOT NULL,
  `transaction_id` bigint NOT NULL,
  `fingerprint` char(64) NOT NULL,
  `receiving_account` varchar(50) NOT NULL,
  `transfer_type` varchar(10) NOT NULL,
  `amount` bigint NOT NULL,
  `payment_code` varchar(50) DEFAULT NULL,
  `content` varchar(2000) DEFAULT NULL,
  `bank_reference` varchar(100) DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'RECEIVED',
  `received_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `reporting_excluded` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`reference`),
  KEY `status` (`status`,`received_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: su_dung_bao_luu
CREATE TABLE `su_dung_bao_luu` (
  `id` varchar(36) NOT NULL,
  `retention_id` varchar(36) NOT NULL,
  `request_id` varchar(36) NOT NULL,
  `target_enrollment_id` varchar(36) NOT NULL,
  `target_invoice_id` varchar(36) NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_retention_use_request` (`request_id`),
  UNIQUE KEY `uq_retention_use_enrollment` (`target_enrollment_id`),
  KEY `idx_retention_use_account` (`retention_id`,`created_at`),
  KEY `fk_retention_use_invoice` (`target_invoice_id`),
  CONSTRAINT `fk_retention_use_account` FOREIGN KEY (`retention_id`) REFERENCES `gia_tri_bao_luu` (`id`),
  CONSTRAINT `fk_retention_use_enrollment` FOREIGN KEY (`target_enrollment_id`) REFERENCES `dang_ky_hoc` (`id`),
  CONSTRAINT `fk_retention_use_invoice` FOREIGN KEY (`target_invoice_id`) REFERENCES `hoa_don` (`id`),
  CONSTRAINT `fk_retention_use_request` FOREIGN KEY (`request_id`) REFERENCES `yeu_cau_hoc_vien` (`id`),
  CONSTRAINT `chk_retention_use_amount` CHECK ((`amount` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: tai_khoan
CREATE TABLE `tai_khoan` (
  `id` varchar(36) NOT NULL,
  `user_id` varchar(36) NOT NULL,
  `username` varchar(100) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `last_login` datetime DEFAULT NULL,
  `auth_version` bigint NOT NULL DEFAULT '0',
  `failed_login_count` int NOT NULL DEFAULT '0',
  `lock_reason` varchar(20) DEFAULT NULL,
  `is_first_login` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `user_id` (`user_id`),
  UNIQUE KEY `username` (`username`),
  CONSTRAINT `tai_khoan_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `nguoi_dung` (`id`),
  CONSTRAINT `tai_khoan_chk_1` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'LOCKED'))),
  CONSTRAINT `tai_khoan_chk_2` CHECK ((`failed_login_count` between 0 and 5)),
  CONSTRAINT `tai_khoan_chk_3` CHECK ((`lock_reason` in (_utf8mb4'ADMIN',_utf8mb4'FAILED_ATTEMPTS')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: tai_khoan_vai_tro
CREATE TABLE `tai_khoan_vai_tro` (
  `account_id` varchar(36) NOT NULL,
  `role_id` varchar(36) NOT NULL,
  `assigned_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`account_id`,`role_id`),
  KEY `role_id` (`role_id`),
  CONSTRAINT `tai_khoan_vai_tro_ibfk_1` FOREIGN KEY (`account_id`) REFERENCES `tai_khoan` (`id`),
  CONSTRAINT `tai_khoan_vai_tro_ibfk_2` FOREIGN KEY (`role_id`) REFERENCES `vai_tro` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: thong_bao
CREATE TABLE `thong_bao` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `recipient_user_id` varchar(36) NOT NULL,
  `event_key` varchar(64) NOT NULL,
  `type` varchar(32) NOT NULL DEFAULT 'ACTIVITY',
  `message` varchar(500) NOT NULL,
  `href` varchar(80) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `read_at` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_app_notification_event` (`recipient_user_id`,`event_key`),
  KEY `idx_app_notification_inbox` (`recipient_user_id`,`created_at`,`id`),
  KEY `idx_app_notification_unread` (`recipient_user_id`,`read_at`),
  CONSTRAINT `fk_app_notification_user` FOREIGN KEY (`recipient_user_id`) REFERENCES `nguoi_dung` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=16 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: vai_tro
CREATE TABLE `vai_tro` (
  `id` varchar(36) NOT NULL,
  `name` varchar(100) NOT NULL,
  `description` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: yeu_cau_hoc_vien
CREATE TABLE `yeu_cau_hoc_vien` (
  `id` varchar(36) NOT NULL,
  `enrollment_id` varchar(36) NOT NULL,
  `kind` varchar(10) NOT NULL,
  `reason` varchar(1000) NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'PENDING',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `reviewed_by` varchar(36) DEFAULT NULL,
  `reviewed_at` datetime DEFAULT NULL,
  `review_note` varchar(1000) DEFAULT NULL,
  `paid_amount` decimal(15,2) DEFAULT NULL,
  `remaining_value` decimal(15,2) DEFAULT NULL,
  `total_lessons` int DEFAULT NULL,
  `elapsed_lessons` int DEFAULT NULL,
  `pending_enrollment` varchar(36) GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'PENDING') then `enrollment_id` else NULL end)) STORED,
  `source_class_id` varchar(36) DEFAULT NULL,
  `target_class_id` varchar(36) DEFAULT NULL,
  `retention_id` varchar(36) DEFAULT NULL,
  `target_course_id` varchar(36) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `pending_enrollment` (`pending_enrollment`),
  KEY `enrollment_id` (`enrollment_id`),
  KEY `reviewed_by` (`reviewed_by`),
  KEY `status` (`status`,`created_at`),
  KEY `fk_student_request_source` (`source_class_id`),
  KEY `fk_student_request_target` (`target_class_id`),
  KEY `idx_student_request_retention` (`retention_id`),
  KEY `idx_student_request_target_course` (`target_course_id`),
  CONSTRAINT `fk_student_request_course` FOREIGN KEY (`target_course_id`) REFERENCES `khoa_hoc` (`id`),
  CONSTRAINT `fk_student_request_retention` FOREIGN KEY (`retention_id`) REFERENCES `gia_tri_bao_luu` (`id`),
  CONSTRAINT `fk_student_request_source` FOREIGN KEY (`source_class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `fk_student_request_target` FOREIGN KEY (`target_class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `yeu_cau_hoc_vien_ibfk_1` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc` (`id`),
  CONSTRAINT `yeu_cau_hoc_vien_ibfk_2` FOREIGN KEY (`reviewed_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `chk_student_request_kind` CHECK ((`kind` in (_utf8mb4'CANCEL',_utf8mb4'HOLD',_utf8mb4'TRANSFER',_utf8mb4'RESUME'))),
  CONSTRAINT `yeu_cau_hoc_vien_chk_2` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'APPROVED',_utf8mb4'REJECTED',_utf8mb4'REFUNDED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Table: account_username_sequence
CREATE TABLE `account_username_sequence` (
    prefix VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    last_number BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (prefix),
    CONSTRAINT chk_username_sequence_nonnegative CHECK (last_number >= 0)
) ENGINE=InnoDB;

SET FOREIGN_KEY_CHECKS = @RED_ENGLISH_OLD_FK_CHECKS;

-- View: class_business_time
CREATE SQL SECURITY INVOKER VIEW `class_business_time` AS select c.id AS class_id,(UTC_TIMESTAMP()+INTERVAL 7 HOUR) AS business_now FROM lop_hoc c;

-- View: report_bien_nhan
CREATE SQL SECURITY INVOKER VIEW `report_bien_nhan` AS select `r`.`reference` AS `reference`,`r`.`order_code` AS `order_code`,`r`.`amount` AS `amount`,`r`.`reason` AS `reason`,`r`.`received_at` AS `received_at`,`r`.`resolution` AS `resolution`,`r`.`resolved_by` AS `resolved_by`,`r`.`resolved_at` AS `resolved_at`,`r`.`target_class_id` AS `target_class_id`,`r`.`resolved_invoice_id` AS `resolved_invoice_id`,`r`.`resolution_note` AS `resolution_note`,`r`.`adjustment_refund` AS `adjustment_refund`,`r`.`adjustment_refund_reference` AS `adjustment_refund_reference` FROM bien_nhan_thanh_toan r LEFT JOIN don_thanh_toan o ON o.order_code=r.order_code LEFT JOIN hoc_vien owner ON owner.id=o.student_id WHERE COALESCE(owner.reporting_excluded,FALSE)=FALSE;

-- View: report_giao_dich
CREATE SQL SECURITY INVOKER VIEW `report_giao_dich` AS select `g`.`id` AS `id`,`g`.`invoice_id` AS `invoice_id`,`g`.`collected_by` AS `collected_by`,`g`.`amount` AS `amount`,`g`.`paid_at` AS `paid_at`,`g`.`method` AS `method`,`g`.`reference_code` AS `reference_code`,`g`.`status` AS `status` FROM giao_dich g JOIN hoa_don h ON h.id=g.invoice_id JOIN hoc_vien owner ON owner.id=h.student_id WHERE owner.reporting_excluded=FALSE;

-- View: report_hoan_tien
CREATE SQL SECURITY INVOKER VIEW `report_hoan_tien` AS select `f`.`id` AS `id`,`f`.`request_id` AS `request_id`,`f`.`invoice_id` AS `invoice_id`,`f`.`amount` AS `amount`,`f`.`employee_id` AS `employee_id`,`f`.`note` AS `note`,`f`.`created_at` AS `created_at`,`f`.`method` AS `method` FROM hoan_tien f JOIN hoa_don h ON h.id=f.invoice_id JOIN hoc_vien owner ON owner.id=h.student_id WHERE owner.reporting_excluded=FALSE;

-- View: report_sepay
CREATE SQL SECURITY INVOKER VIEW `report_sepay` AS select `s`.`reference` AS `reference`,`s`.`transaction_id` AS `transaction_id`,`s`.`fingerprint` AS `fingerprint`,`s`.`receiving_account` AS `receiving_account`,`s`.`transfer_type` AS `transfer_type`,`s`.`amount` AS `amount`,`s`.`payment_code` AS `payment_code`,`s`.`content` AS `content`,`s`.`bank_reference` AS `bank_reference`,`s`.`status` AS `status`,`s`.`received_at` AS `received_at` FROM sepay_su_kien s WHERE s.reporting_excluded=FALSE;

-- Minimal non-secret bootstrap data. Create the first administrator separately.
INSERT INTO vai_tro(id,name,description) VALUES
 ('ADMIN','Administrator',NULL),('TRAINING_STAFF','Training staff',NULL),
 ('ACCOUNTANT','Accountant',NULL),('TEACHER','Teacher',NULL),('STUDENT','Student',NULL);
INSERT INTO cau_hinh_bao_luu(id,max_elapsed_percent,validity_months,max_holds_per_enrollment)
 VALUES (1,50,6,1);
