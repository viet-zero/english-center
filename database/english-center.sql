-- MySQL dump 10.13  Distrib 8.0.46, for Win64 (x86_64)
--
-- Host: 127.0.0.1    Database: english_center_verify_20261207001305
-- ------------------------------------------------------
-- Server version	8.0.46

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `bai_nop`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bai_nop` (
  `content_id` varchar(36) NOT NULL,
  `enrollment_id` varchar(36) NOT NULL,
  `answer` text NOT NULL,
  `submitted_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`content_id`,`enrollment_id`),
  KEY `enrollment_id` (`enrollment_id`),
  CONSTRAINT `bai_nop_ibfk_1` FOREIGN KEY (`content_id`) REFERENCES `noi_dung_lop` (`id`),
  CONSTRAINT `bai_nop_ibfk_2` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc_phan` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `bien_nhan_thanh_toan`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ca_lam_viec`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ca_lam_viec_hang_tuan`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `canh_bao_chuyen_can`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `canh_bao_chuyen_can` (
  `enrollment_id` varchar(36) NOT NULL,
  PRIMARY KEY (`enrollment_id`),
  CONSTRAINT `canh_bao_chuyen_can_ibfk_1` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc_phan` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `chi_tiet_hoa_don`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `chi_tiet_hoa_don` (
  `id` varchar(36) NOT NULL,
  `invoice_id` varchar(36) NOT NULL,
  `enrollment_id` varchar(36) NOT NULL,
  `amount` decimal(15,2) NOT NULL,
  `discount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `retention_credit_applied` decimal(15,2) NOT NULL DEFAULT '0.00',
  `total` decimal(15,2) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `enrollment_id` (`enrollment_id`),
  UNIQUE KEY `invoice_id` (`invoice_id`),
  CONSTRAINT `chi_tiet_hoa_don_ibfk_1` FOREIGN KEY (`invoice_id`) REFERENCES `hoa_don` (`id`),
  CONSTRAINT `chi_tiet_hoa_don_ibfk_2` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc_phan` (`id`),
  CONSTRAINT `chi_tiet_hoa_don_chk_1` CHECK ((`amount` >= 0)),
  CONSTRAINT `chi_tiet_hoa_don_chk_2` CHECK (((`discount` >= 0) and (`retention_credit_applied` >= 0) and (`discount` + `retention_credit_applied` <= `amount`))),
  CONSTRAINT `chi_tiet_hoa_don_chk_3` CHECK ((`total` = (`amount` - `discount` - `retention_credit_applied`)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `chung_chi`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `chung_chi` (
  `id` varchar(36) NOT NULL,
  `certificate_number` bigint NOT NULL AUTO_INCREMENT,
  `verification_token` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `course_id` varchar(36) NOT NULL,
  `student_name` varchar(150) NOT NULL,
  `course_name` varchar(150) NOT NULL,
  `final_score` decimal(4,2) NOT NULL,
  `attendance_percent` decimal(5,2) NOT NULL,
  `issued_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `issued_by` varchar(36) NOT NULL,
  `pdf` mediumblob,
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dang_ky_hoc_phan`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dang_ky_hoc_phan` (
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
  CONSTRAINT `dang_ky_hoc_phan_ibfk_1` FOREIGN KEY (`student_id`) REFERENCES `hoc_vien` (`id`),
  CONSTRAINT `dang_ky_hoc_phan_ibfk_2` FOREIGN KEY (`class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `fk_enrollment_course` FOREIGN KEY (`course_id`) REFERENCES `khoa_hoc` (`id`),
  CONSTRAINT `chk_enrollment_class_or_course` CHECK (((`class_id` is not null) or (`course_id` is not null))),
  CONSTRAINT `chk_enrollment_status` CHECK ((`status` in (_utf8mb4'PENDING_PAYMENT',_utf8mb4'PAID_PENDING_ASSIGNMENT',_utf8mb4'CONFIRMED',_utf8mb4'CANCELLED',_utf8mb4'COMPLETED',_utf8mb4'ON_HOLD',_utf8mb4'FAILED'))),
  CONSTRAINT `dang_ky_hoc_phan_chk_1` CHECK ((`applied_tuition` >= 0)),
  CONSTRAINT `dang_ky_hoc_phan_chk_2` CHECK ((`preferred_shift` in (_utf8mb4'MORNING',_utf8mb4'AFTERNOON',_utf8mb4'EVENING'))),
  CONSTRAINT `dang_ky_hoc_phan_chk_3` CHECK ((`preferred_sessions` between 1 and 7))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `demo_email_outbox`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `demo_email_outbox` (
  `id` varchar(36) NOT NULL,
  `account_id` varchar(36) NOT NULL,
  `recipient` varchar(254) NOT NULL,
  `subject` varchar(150) NOT NULL,
  `reset_url` varchar(1000) NOT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `expires_at` datetime(6) NOT NULL,
  `token_hash` char(64) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `account_id` (`account_id`),
  KEY `created_at` (`created_at`),
  CONSTRAINT `demo_email_outbox_ibfk_1` FOREIGN KEY (`account_id`) REFERENCES `tai_khoan` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `diem_danh`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `diem_danh` (
  `lesson_id` varchar(36) NOT NULL,
  `enrollment_id` varchar(36) NOT NULL,
  `attendance_status` varchar(10) NOT NULL,
  PRIMARY KEY (`lesson_id`,`enrollment_id`),
  KEY `enrollment_id` (`enrollment_id`),
  CONSTRAINT `diem_danh_ibfk_1` FOREIGN KEY (`lesson_id`) REFERENCES `lich_hoc` (`id`),
  CONSTRAINT `diem_danh_ibfk_2` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc_phan` (`id`),
  CONSTRAINT `diem_danh_chk_1` CHECK ((`attendance_status` in (_cp850'PRESENT',_cp850'ABSENT',_cp850'LATE',_cp850'EXCUSED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `diem_thi`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `diem_thi` (
  `exam_id` varchar(36) NOT NULL,
  `enrollment_id` varchar(36) NOT NULL,
  `score` decimal(4,2) NOT NULL,
  PRIMARY KEY (`exam_id`,`enrollment_id`),
  KEY `enrollment_id` (`enrollment_id`),
  CONSTRAINT `diem_thi_ibfk_1` FOREIGN KEY (`exam_id`) REFERENCES `lich_thi` (`id`),
  CONSTRAINT `diem_thi_ibfk_2` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc_phan` (`id`),
  CONSTRAINT `diem_thi_chk_1` CHECK ((`score` between 0 and 10))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `don_thanh_toan`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `don_thanh_toan` (
  `order_code` bigint NOT NULL,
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
  `retention_credit_applied` int NOT NULL DEFAULT '0',
  `coupon_id` varchar(36) DEFAULT NULL,
  `coupon_code` varchar(30) DEFAULT NULL,
  `preferred_shift` varchar(10) DEFAULT NULL,
  `created_by_staff_id` varchar(36) DEFAULT NULL,
  `course_id` varchar(36) DEFAULT NULL,
  `auto_place` tinyint(1) NOT NULL DEFAULT '0',
  `checkout_expires_at` datetime(6) DEFAULT NULL,
  `transfer_reported_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`order_code`),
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
  CONSTRAINT `chk_payment_order_class_or_counter_course` CHECK (((`class_id` is not null) or ((`provider` = _utf8mb4'COUNTER') and (`course_id` is not null)))),
  CONSTRAINT `don_thanh_toan_chk_1` CHECK (((`amount` >= 0) and (`discount_amount` >= 0) and (`retention_credit_applied` >= 0) and (`tuition_amount` >= (`discount_amount` + `retention_credit_applied`)) and (`amount` = (`tuition_amount` - `discount_amount` - `retention_credit_applied`)))),
  CONSTRAINT `don_thanh_toan_chk_2` CHECK ((`preferred_shift` in (_utf8mb4'MORNING',_utf8mb4'AFTERNOON',_utf8mb4'EVENING')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `giam_thi_ky_thi`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `giam_thi_ky_thi` (
  `exam_id` varchar(36) NOT NULL,
  `employee_id` varchar(36) NOT NULL,
  PRIMARY KEY (`exam_id`,`employee_id`),
  KEY `employee_id` (`employee_id`),
  CONSTRAINT `giam_thi_ky_thi_ibfk_1` FOREIGN KEY (`exam_id`) REFERENCES `lich_thi` (`id`),
  CONSTRAINT `giam_thi_ky_thi_ibfk_2` FOREIGN KEY (`employee_id`) REFERENCES `nhan_vien` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `giao_dich`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `hoa_don`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `hoa_don` (
  `id` varchar(36) NOT NULL,
  `student_id` varchar(36) NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `discount` decimal(15,2) NOT NULL DEFAULT '0.00',
  `retention_credit_applied` decimal(15,2) NOT NULL DEFAULT '0.00',
  `total_due` decimal(15,2) NOT NULL,
  `total_paid` decimal(15,2) NOT NULL DEFAULT '0.00',
  `status` varchar(20) NOT NULL DEFAULT 'UNPAID',
  `invoice_number` bigint NOT NULL AUTO_INCREMENT,
  `voucher_id` varchar(36) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `invoice_number` (`invoice_number`),
  KEY `student_id` (`student_id`),
  KEY `voucher_id` (`voucher_id`),
  CONSTRAINT `hoa_don_ibfk_1` FOREIGN KEY (`student_id`) REFERENCES `hoc_vien` (`id`),
  CONSTRAINT `hoa_don_ibfk_2` FOREIGN KEY (`voucher_id`) REFERENCES `ma_giam_gia` (`id`),
  CONSTRAINT `hoa_don_chk_1` CHECK ((`discount` >= 0 and `retention_credit_applied` >= 0)),
  CONSTRAINT `hoa_don_chk_2` CHECK ((`total_due` >= 0)),
  CONSTRAINT `hoa_don_chk_3` CHECK (((`total_paid` >= 0) and (`total_paid` <= `total_due`))),
  CONSTRAINT `hoa_don_chk_4` CHECK ((((`status` = _utf8mb4'UNPAID') and (`total_paid` = 0) and (`total_due` > 0)) or ((`status` = _utf8mb4'PARTIAL') and (`total_paid` > 0) and (`total_paid` < `total_due`)) or ((`status` = _utf8mb4'PAID') and (`total_paid` = `total_due`))))
) ENGINE=InnoDB AUTO_INCREMENT=62 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `hoan_tien_demo`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `hoan_tien_demo` (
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
  CONSTRAINT `hoan_tien_demo_ibfk_1` FOREIGN KEY (`request_id`) REFERENCES `yeu_cau_hoc_vien` (`id`),
  CONSTRAINT `hoan_tien_demo_ibfk_2` FOREIGN KEY (`invoice_id`) REFERENCES `hoa_don` (`id`),
  CONSTRAINT `hoan_tien_demo_ibfk_3` FOREIGN KEY (`employee_id`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `hoan_tien_demo_chk_1` CHECK ((`amount` >= 0)),
  CONSTRAINT `hoan_tien_demo_chk_2` CHECK ((`method` in (_cp850'CASH',_cp850'BANK_TRANSFER')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `hoc_phan`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `hoc_phan` (
  `id` varchar(36) NOT NULL,
  `course_id` varchar(36) NOT NULL,
  `name` varchar(150) NOT NULL,
  `sequence_number` int NOT NULL,
  `tuition` decimal(15,2) NOT NULL,
  `duration_hours` int NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  PRIMARY KEY (`id`),
  UNIQUE KEY `course_id` (`course_id`,`sequence_number`),
  CONSTRAINT `hoc_phan_ibfk_1` FOREIGN KEY (`course_id`) REFERENCES `khoa_hoc` (`id`),
  CONSTRAINT `hoc_phan_chk_1` CHECK ((`sequence_number` > 0)),
  CONSTRAINT `hoc_phan_chk_2` CHECK ((`tuition` >= 0)),
  CONSTRAINT `hoc_phan_chk_3` CHECK ((`duration_hours` > 0)),
  CONSTRAINT `hoc_phan_chk_4` CHECK ((`status` in (_cp850'ACTIVE',_cp850'INACTIVE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `hoc_vien`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `hoc_vien` (
  `id` varchar(36) NOT NULL,
  `user_id` varchar(36) NOT NULL,
  `student_code` varchar(30) NOT NULL,
  `entrance_score` decimal(5,2) DEFAULT NULL,
  `enrollment_date` date DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  PRIMARY KEY (`id`),
  UNIQUE KEY `user_id` (`user_id`),
  UNIQUE KEY `student_code` (`student_code`),
  CONSTRAINT `hoc_vien_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `nguoi_dung` (`id`),
  CONSTRAINT `hoc_vien_chk_1` CHECK (((`entrance_score` is null) or (`entrance_score` >= 0))),
  CONSTRAINT `hoc_vien_chk_2` CHECK ((`status` in (_cp850'ACTIVE',_cp850'ON_HOLD',_cp850'GRADUATED',_cp850'INACTIVE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ket_qua_cuoi_khoa`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ket_qua_cuoi_khoa` (
  `enrollment_id` varchar(36) NOT NULL,
  `course_id` varchar(36) NOT NULL,
  `module_id` varchar(36) NOT NULL,
  `duration_hours` int NOT NULL,
  `final_score` decimal(4,2) NOT NULL,
  `attended_lessons` int NOT NULL,
  `total_lessons` int NOT NULL,
  `attendance_percent` decimal(5,2) NOT NULL,
  `pass_score` decimal(4,2) NOT NULL,
  `minimum_attendance` decimal(5,2) NOT NULL,
  `decision` varchar(20) NOT NULL,
  `finalized_by` varchar(36) NOT NULL,
  `finalized_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`enrollment_id`),
  KEY `course_id` (`course_id`),
  KEY `module_id` (`module_id`),
  KEY `finalized_by` (`finalized_by`),
  CONSTRAINT `ket_qua_cuoi_khoa_ibfk_1` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc_phan` (`id`),
  CONSTRAINT `ket_qua_cuoi_khoa_ibfk_2` FOREIGN KEY (`course_id`) REFERENCES `khoa_hoc` (`id`),
  CONSTRAINT `ket_qua_cuoi_khoa_ibfk_3` FOREIGN KEY (`module_id`) REFERENCES `hoc_phan` (`id`),
  CONSTRAINT `ket_qua_cuoi_khoa_ibfk_4` FOREIGN KEY (`finalized_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `ket_qua_cuoi_khoa_chk_1` CHECK ((`decision` in (_cp850'PASS',_cp850'FAIL',_cp850'FINANCIAL_HOLD')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `khoa_hoc`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `khoa_hoc` (
  `id` varchar(36) NOT NULL,
  `name` varchar(150) NOT NULL,
  `description` text,
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `tuition` decimal(15,2) DEFAULT NULL,
  `course_code` varchar(30) DEFAULT NULL,
  `duration_hours` int DEFAULT NULL,
  `entry_score` decimal(4,2) DEFAULT NULL,
  `pass_score` decimal(4,2) DEFAULT NULL,
  `catalog_listed` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`id`),
  UNIQUE KEY `name` (`name`),
  UNIQUE KEY `uq_course_code` (`course_code`),
  CONSTRAINT `khoa_hoc_chk_1` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'INACTIVE'))),
  CONSTRAINT `khoa_hoc_chk_2` CHECK ((`tuition` >= 0)),
  CONSTRAINT `khoa_hoc_chk_3` CHECK ((`duration_hours` > 0)),
  CONSTRAINT `khoa_hoc_chk_4` CHECK ((`entry_score` between 0 and 10)),
  CONSTRAINT `khoa_hoc_chk_5` CHECK ((`pass_score` between 0 and 10))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `lich_hoc`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `lich_thi`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `class_id` (`class_id`,`starts_at`),
  KEY `invigilator_id` (`invigilator_id`),
  CONSTRAINT `lich_thi_ibfk_1` FOREIGN KEY (`class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `lich_thi_ibfk_2` FOREIGN KEY (`invigilator_id`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `lich_thi_chk_1` CHECK ((`ends_at` > `starts_at`)),
  CONSTRAINT `lich_thi_chk_2` CHECK ((`exam_format` in (_utf8mb4'ONSITE',_utf8mb4'ONLINE'))),
  CONSTRAINT `lich_thi_chk_3` CHECK ((`grade_weight` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `lop_hoc`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `lop_hoc` (
  `id` varchar(36) NOT NULL,
  `module_id` varchar(36) NOT NULL,
  `teacher_id` varchar(36) NOT NULL,
  `class_code` varchar(30) NOT NULL,
  `start_date` date NOT NULL,
  `end_date` date NOT NULL,
  `max_students` int NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'OPEN',
  `completion_pass_score` decimal(4,2) NOT NULL DEFAULT '5.00',
  `completion_attendance` decimal(5,2) NOT NULL DEFAULT '80.00',
  `finalized_at` datetime DEFAULT NULL,
  `finalized_by` varchar(36) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `class_code` (`class_code`),
  KEY `module_id` (`module_id`),
  KEY `teacher_id` (`teacher_id`),
  KEY `finalized_by` (`finalized_by`),
  CONSTRAINT `lop_hoc_ibfk_1` FOREIGN KEY (`module_id`) REFERENCES `hoc_phan` (`id`),
  CONSTRAINT `lop_hoc_ibfk_2` FOREIGN KEY (`teacher_id`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `lop_hoc_ibfk_3` FOREIGN KEY (`finalized_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `lop_hoc_chk_1` CHECK ((`end_date` >= `start_date`)),
  CONSTRAINT `lop_hoc_chk_2` CHECK ((`max_students` > 0)),
  CONSTRAINT `lop_hoc_chk_3` CHECK ((`status` in (_utf8mb4'OPEN',_utf8mb4'IN_PROGRESS',_utf8mb4'CLOSED',_utf8mb4'CANCELLED'))),
  CONSTRAINT `lop_hoc_chk_4` CHECK ((`completion_pass_score` between 0 and 10)),
  CONSTRAINT `lop_hoc_chk_5` CHECK ((`completion_attendance` between 0 and 100))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `luot_dung_ma`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ma_giam_gia`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ma_giam_gia` (
  `id` varchar(36) NOT NULL,
  `code` varchar(30) NOT NULL,
  `name` varchar(100) NOT NULL,
  `course_id` varchar(36) DEFAULT NULL,
  `amount` int NOT NULL,
  `starts_at` datetime NOT NULL,
  `expires_at` datetime NOT NULL,
  `max_uses` int DEFAULT '1',
  `status` varchar(10) NOT NULL,
  `discount_type` enum('FIXED_AMOUNT','PERCENTAGE') NOT NULL DEFAULT 'FIXED_AMOUNT',
  `max_discount` int DEFAULT NULL,
  `all_courses` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`),
  KEY `course_id` (`course_id`),
  CONSTRAINT `ma_giam_gia_ibfk_1` FOREIGN KEY (`course_id`) REFERENCES `khoa_hoc` (`id`),
  CONSTRAINT `chk_coupon_discount_terms` CHECK ((((`discount_type` = _utf8mb4'FIXED_AMOUNT') and (`max_discount` is null)) or ((`discount_type` = _utf8mb4'PERCENTAGE') and (`amount` between 1 and 100) and ((`max_discount` is null) or (`max_discount` > 0))))),
  CONSTRAINT `ma_giam_gia_chk_1` CHECK ((`amount` > 0)),
  CONSTRAINT `ma_giam_gia_chk_2` CHECK ((`max_uses` > 0)),
  CONSTRAINT `ma_giam_gia_chk_3` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'INACTIVE'))),
  CONSTRAINT `ma_giam_gia_chk_4` CHECK ((`expires_at` > `starts_at`))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ma_giam_gia_khoa_hoc`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ma_giam_gia_khoa_hoc` (
  `coupon_id` varchar(36) NOT NULL,
  `course_id` varchar(36) NOT NULL,
  PRIMARY KEY (`coupon_id`,`course_id`),
  KEY `course_id` (`course_id`),
  CONSTRAINT `ma_giam_gia_khoa_hoc_ibfk_1` FOREIGN KEY (`coupon_id`) REFERENCES `ma_giam_gia` (`id`) ON DELETE CASCADE,
  CONSTRAINT `ma_giam_gia_khoa_hoc_ibfk_2` FOREIGN KEY (`course_id`) REFERENCES `khoa_hoc` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ma_nhan_vien_tu_tang`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ma_nhan_vien_tu_tang` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=100004 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `nguoi_dung`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
  KEY `email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `nhan_vien`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `noi_dung_lop`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `noi_dung_lop` (
  `id` varchar(36) NOT NULL,
  `class_id` varchar(36) NOT NULL,
  `kind` varchar(12) NOT NULL,
  `title` varchar(150) NOT NULL,
  `content` text NOT NULL,
  PRIMARY KEY (`id`),
  KEY `class_id` (`class_id`),
  CONSTRAINT `noi_dung_lop_ibfk_1` FOREIGN KEY (`class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `noi_dung_lop_chk_1` CHECK ((`kind` in (_utf8mb4'MATERIAL',_utf8mb4'ASSIGNMENT')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `password_reset`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `phong_hoc`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sepay_su_kien`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
  PRIMARY KEY (`reference`),
  KEY `status` (`status`,`received_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tai_khoan`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tai_khoan_vai_tro`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tai_khoan_vai_tro` (
  `account_id` varchar(36) NOT NULL,
  `role_id` varchar(36) NOT NULL,
  `assigned_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`account_id`,`role_id`),
  KEY `role_id` (`role_id`),
  CONSTRAINT `tai_khoan_vai_tro_ibfk_1` FOREIGN KEY (`account_id`) REFERENCES `tai_khoan` (`id`),
  CONSTRAINT `tai_khoan_vai_tro_ibfk_2` FOREIGN KEY (`role_id`) REFERENCES `vai_tro` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `thong_bao`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `thong_bao` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `student_id` varchar(36) NOT NULL,
  `message` varchar(255) NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `read_at` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_student_notification` (`student_id`,`id`),
  KEY `idx_student_unread` (`student_id`,`read_at`),
  CONSTRAINT `thong_bao_ibfk_1` FOREIGN KEY (`student_id`) REFERENCES `hoc_vien` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=120 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

CREATE TABLE `app_notification` (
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
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

--
-- Table structure for table `vai_tro`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `vai_tro` (
  `id` varchar(36) NOT NULL,
  `name` varchar(100) NOT NULL,
  `description` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `yeu_cau_hoc_vien`
--

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
  CONSTRAINT `fk_student_request_source` FOREIGN KEY (`source_class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `fk_student_request_target` FOREIGN KEY (`target_class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `fk_student_request_course` FOREIGN KEY (`target_course_id`) REFERENCES `khoa_hoc` (`id`),
  CONSTRAINT `yeu_cau_hoc_vien_ibfk_1` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc_phan` (`id`),
  CONSTRAINT `yeu_cau_hoc_vien_ibfk_2` FOREIGN KEY (`reviewed_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `chk_student_request_kind` CHECK ((`kind` in (_utf8mb4'CANCEL',_utf8mb4'HOLD',_utf8mb4'TRANSFER',_utf8mb4'RESUME'))),
  CONSTRAINT `yeu_cau_hoc_vien_chk_2` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'APPROVED',_utf8mb4'REJECTED',_utf8mb4'REFUNDED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

CREATE TABLE `cau_hinh_bao_luu` (
  `id` tinyint NOT NULL,
  `max_elapsed_percent` tinyint NOT NULL DEFAULT '50',
  `validity_months` smallint NOT NULL DEFAULT '6',
  `max_holds_per_enrollment` tinyint NOT NULL DEFAULT '1',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  CONSTRAINT `chk_retention_policy_id` CHECK (`id`=1),
  CONSTRAINT `chk_retention_policy_values` CHECK (`max_elapsed_percent` BETWEEN 1 AND 50 AND `validity_months` BETWEEN 1 AND 36 AND `max_holds_per_enrollment`=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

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
  CONSTRAINT `fk_retention_enrollment` FOREIGN KEY (`source_enrollment_id`) REFERENCES `dang_ky_hoc_phan` (`id`),
  CONSTRAINT `fk_retention_request` FOREIGN KEY (`source_request_id`) REFERENCES `yeu_cau_hoc_vien` (`id`),
  CONSTRAINT `fk_retention_student` FOREIGN KEY (`student_id`) REFERENCES `hoc_vien` (`id`),
  CONSTRAINT `chk_retention_amounts` CHECK (`original_paid`>=0 AND `original_value`>=0 AND `remaining_value`>=0 AND `remaining_value`<=`original_value`),
  CONSTRAINT `chk_retention_status` CHECK (`status` IN ('AVAILABLE','PARTIAL','EXHAUSTED','EXPIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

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
  CONSTRAINT `fk_retention_use_account` FOREIGN KEY (`retention_id`) REFERENCES `gia_tri_bao_luu` (`id`),
  CONSTRAINT `fk_retention_use_request` FOREIGN KEY (`request_id`) REFERENCES `yeu_cau_hoc_vien` (`id`),
  CONSTRAINT `fk_retention_use_enrollment` FOREIGN KEY (`target_enrollment_id`) REFERENCES `dang_ky_hoc_phan` (`id`),
  CONSTRAINT `fk_retention_use_invoice` FOREIGN KEY (`target_invoice_id`) REFERENCES `hoa_don` (`id`),
  CONSTRAINT `chk_retention_use_amount` CHECK (`amount`>0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
INSERT INTO `cau_hinh_bao_luu` (`id`,`max_elapsed_percent`,`validity_months`,`max_holds_per_enrollment`) VALUES (1,50,6,1);
ALTER TABLE `yeu_cau_hoc_vien` ADD CONSTRAINT `fk_student_request_retention`
  FOREIGN KEY (`retention_id`) REFERENCES `gia_tri_bao_luu` (`id`);

--
-- Dumping events for database 'english_center_verify_20261207001305'
--

--
-- Dumping routines for database 'english_center_verify_20261207001305'
--
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-07  0:13:13

-- MySQL dump 10.13  Distrib 8.0.46, for Win64 (x86_64)
--
-- Host: 127.0.0.1    Database: english_center_verify_20261207001305
-- ------------------------------------------------------
-- Server version	8.0.46

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Dumping data for table `vai_tro`
--

/*!40000 ALTER TABLE `vai_tro` DISABLE KEYS */;
INSERT INTO `vai_tro` VALUES ('ACCOUNTANT','Accountant',NULL),('ADMIN','Administrator',NULL),('STUDENT','Student',NULL),('TEACHER','Teacher',NULL),('TRAINING_STAFF','Training staff',NULL);
/*!40000 ALTER TABLE `vai_tro` ENABLE KEYS */;

--
-- Dumping data for table `khoa_hoc`
--

/*!40000 ALTER TABLE `khoa_hoc` DISABLE KEYS */;
INSERT INTO `khoa_hoc` VALUES ('catalog-2026-01','Tiếng Anh Mất Gốc & Căn Bản',NULL,'ACTIVE',NULL,NULL,NULL,NULL,NULL,1),('catalog-2026-04','Tiếng Anh Công Sở',NULL,'ACTIVE',NULL,NULL,NULL,NULL,NULL,1),('catalog-2026-06','Luyện Phát Âm',NULL,'ACTIVE',NULL,NULL,NULL,NULL,NULL,1),('catalog-2026-07','Tiếng Anh Trẻ Em',NULL,'ACTIVE',NULL,NULL,NULL,NULL,NULL,1),('catalog-2026-08','Luyện Thi PTE',NULL,'ACTIVE',NULL,NULL,NULL,NULL,NULL,1),('catalog-2026-09','Tiếng Anh CNTT',NULL,'ACTIVE',NULL,NULL,NULL,NULL,NULL,1),('catalog-2026-10','Phỏng Vấn & Viết CV',NULL,'ACTIVE',NULL,NULL,NULL,NULL,NULL,1),('demo-course','Tieng Anh giao tiep',NULL,'ACTIVE',1000000.00,NULL,NULL,NULL,NULL,1),('demo-ielts','Luyện thi IELTS','Phát triển bốn kỹ năng và làm quen cấu trúc đề IELTS.','ACTIVE',2000.00,NULL,NULL,NULL,NULL,1),('demo-toeic','Luyện thi TOEIC','Luyện nghe và đọc theo cấu trúc đề TOEIC.','ACTIVE',2900000.00,NULL,NULL,NULL,NULL,1);
/*!40000 ALTER TABLE `khoa_hoc` ENABLE KEYS */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-07  0:13:13

CREATE TABLE lich_su_xep_lop (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    enrollment_id VARCHAR(36) NOT NULL,
    from_class_id VARCHAR(36) NULL,
    to_class_id VARCHAR(36) NULL,
    employee_id VARCHAR(36) NOT NULL,
    action VARCHAR(12) NOT NULL CHECK (action IN ('ASSIGN','TRANSFER','UNASSIGN')),
    performed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_placement_history (enrollment_id,performed_at),
    FOREIGN KEY (enrollment_id) REFERENCES dang_ky_hoc_phan(id),
    FOREIGN KEY (from_class_id) REFERENCES lop_hoc(id),
    FOREIGN KEY (to_class_id) REFERENCES lop_hoc(id),
    FOREIGN KEY (employee_id) REFERENCES nhan_vien(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS deferred_course_order (
  order_code BIGINT NOT NULL,
  prerequisite_course_id VARCHAR(36) NOT NULL,
  PRIMARY KEY (order_code, prerequisite_course_id),
  FOREIGN KEY (order_code) REFERENCES don_thanh_toan(order_code) ON DELETE CASCADE
) ENGINE=InnoDB;

-- New accounts: normalized given name + creation year in Vietnam + sequence.
-- Existing account names, credentials and profile records are unchanged.
CREATE TABLE IF NOT EXISTS account_username_sequence (
    prefix VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    last_number BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (prefix),
    CONSTRAINT chk_username_sequence_nonnegative CHECK (last_number >= 0)
) ENGINE=InnoDB;
