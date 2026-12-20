-- MySQL dump 10.13  Distrib 8.0.46, for Win64 (x86_64)
--
-- Host: 127.0.0.1    Database: red_english_refactor_20261212114623260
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
-- Table structure for table `bien_nhan_thanh_toan`
--

DROP TABLE IF EXISTS `bien_nhan_thanh_toan`;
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

DROP TABLE IF EXISTS `ca_lam_viec`;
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

DROP TABLE IF EXISTS `ca_lam_viec_hang_tuan`;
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
-- Table structure for table `cash_handover`
--

DROP TABLE IF EXISTS `cash_handover`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cau_hinh_bao_luu`
--

DROP TABLE IF EXISTS `cau_hinh_bao_luu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `chung_chi`
--

DROP TABLE IF EXISTS `chung_chi`;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Temporary view structure for view `class_business_time`
--

DROP TABLE IF EXISTS `class_business_time`;
/*!50001 DROP VIEW IF EXISTS `class_business_time`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `class_business_time` AS SELECT
 1 AS `class_id`,
 1 AS `business_now`,
 1 AS `dataset_id`,
 1 AS `stage`,
 1 AS `revision`*/;
SET character_set_client = @saved_cs_client;

--
-- Table structure for table `completion_test_mode`
--

DROP TABLE IF EXISTS `completion_test_mode`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `completion_test_mode` (
  `id` tinyint unsigned NOT NULL,
  `enabled` tinyint(1) NOT NULL DEFAULT '0',
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `updated_by` varchar(36) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_completion_test_mode_employee` (`updated_by`),
  CONSTRAINT `fk_completion_test_mode_employee` FOREIGN KEY (`updated_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `chk_completion_test_mode_singleton` CHECK ((`id` = 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dang_ky_hoc`
--

DROP TABLE IF EXISTS `dang_ky_hoc`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 */ /*!50003 TRIGGER `demo_enrollment_insert` BEFORE INSERT ON `dang_ky_hoc` FOR EACH ROW BEGIN
 DECLARE ds VARCHAR(36); DECLARE dc VARCHAR(36); DECLARE dk VARCHAR(36);
 SET ds=(SELECT dataset_id FROM demo_member WHERE entity_type='STUDENT' AND entity_id=NEW.student_id);
 SET dc=(SELECT dataset_id FROM demo_member WHERE entity_type='CLASS' AND entity_id=NEW.class_id);
 SET dk=(SELECT dataset_id FROM demo_member WHERE entity_type='COURSE' AND entity_id=COALESCE(NEW.course_id,(SELECT c.course_id FROM lop_hoc c WHERE c.id=NEW.class_id)));
 IF NOT(ds <=> dk) OR (NEW.class_id IS NOT NULL AND NOT(ds <=> dc)) THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Demo and real enrollments must remain isolated';
 END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 */ /*!50003 TRIGGER `demo_enrollment_update` BEFORE UPDATE ON `dang_ky_hoc` FOR EACH ROW BEGIN
 DECLARE ds VARCHAR(36); DECLARE dc VARCHAR(36); DECLARE dk VARCHAR(36);
 SET ds=(SELECT dataset_id FROM demo_member WHERE entity_type='STUDENT' AND entity_id=NEW.student_id);
 SET dc=(SELECT dataset_id FROM demo_member WHERE entity_type='CLASS' AND entity_id=NEW.class_id);
 SET dk=(SELECT dataset_id FROM demo_member WHERE entity_type='COURSE' AND entity_id=COALESCE(NEW.course_id,(SELECT c.course_id FROM lop_hoc c WHERE c.id=NEW.class_id)));
 IF NOT(ds <=> dk) OR (NEW.class_id IS NOT NULL AND NOT(ds <=> dc)) THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Demo and real enrollments must remain isolated';
 END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Table structure for table `dang_ky_thi_thu`
--

DROP TABLE IF EXISTS `dang_ky_thi_thu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `demo_class_clock`
--

DROP TABLE IF EXISTS `demo_class_clock`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `demo_class_clock` (
  `class_id` varchar(36) NOT NULL,
  `dataset_id` varchar(36) NOT NULL,
  `business_now` datetime NOT NULL,
  `stage` varchar(24) NOT NULL DEFAULT 'BEFORE',
  `revision` bigint NOT NULL DEFAULT '0',
  `updated_by` varchar(36) NOT NULL,
  `updated_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`class_id`),
  KEY `dataset_id` (`dataset_id`),
  KEY `updated_by` (`updated_by`),
  CONSTRAINT `demo_class_clock_ibfk_1` FOREIGN KEY (`class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `demo_class_clock_ibfk_2` FOREIGN KEY (`dataset_id`) REFERENCES `demo_dataset` (`id`),
  CONSTRAINT `demo_class_clock_ibfk_3` FOREIGN KEY (`updated_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `demo_class_clock_chk_1` CHECK ((`stage` in (_cp850'BEFORE',_cp850'START',_cp850'LEARNING',_cp850'MIDPOINT',_cp850'SCHEDULE_END',_cp850'EXAMS_END')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `demo_dataset`
--

DROP TABLE IF EXISTS `demo_dataset`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `demo_dataset` (
  `id` varchar(36) NOT NULL,
  `name` varchar(150) NOT NULL,
  `created_by` varchar(36) NOT NULL,
  `created_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `created_by` (`created_by`),
  CONSTRAINT `demo_dataset_ibfk_1` FOREIGN KEY (`created_by`) REFERENCES `nhan_vien` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `demo_email_outbox`
--

DROP TABLE IF EXISTS `demo_email_outbox`;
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
-- Table structure for table `demo_member`
--

DROP TABLE IF EXISTS `demo_member`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `demo_member` (
  `entity_type` varchar(16) NOT NULL,
  `entity_id` varchar(36) NOT NULL,
  `dataset_id` varchar(36) NOT NULL,
  PRIMARY KEY (`entity_type`,`entity_id`),
  KEY `dataset_id` (`dataset_id`),
  CONSTRAINT `demo_member_ibfk_1` FOREIGN KEY (`dataset_id`) REFERENCES `demo_dataset` (`id`),
  CONSTRAINT `demo_member_chk_1` CHECK ((`entity_type` in (_cp850'ACCOUNT',_cp850'STUDENT',_cp850'EMPLOYEE',_cp850'COURSE',_cp850'CLASS',_cp850'ROOM')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `demo_payment_audit`
--

DROP TABLE IF EXISTS `demo_payment_audit`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `demo_payment_audit` (
  `order_code` bigint NOT NULL,
  `performed_by` varchar(36) NOT NULL,
  `reference` varchar(100) NOT NULL,
  `performed_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`order_code`),
  UNIQUE KEY `reference` (`reference`),
  KEY `performed_by` (`performed_by`),
  CONSTRAINT `demo_payment_audit_ibfk_1` FOREIGN KEY (`order_code`) REFERENCES `don_thanh_toan` (`order_code`),
  CONSTRAINT `demo_payment_audit_ibfk_2` FOREIGN KEY (`performed_by`) REFERENCES `nhan_vien` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `demo_stage_audit`
--

DROP TABLE IF EXISTS `demo_stage_audit`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `demo_stage_audit` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `class_id` varchar(36) NOT NULL,
  `dataset_id` varchar(36) NOT NULL,
  `previous_now` datetime NOT NULL,
  `business_now` datetime NOT NULL,
  `stage` varchar(24) NOT NULL,
  `performed_by` varchar(36) NOT NULL,
  `performed_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `class_id` (`class_id`),
  KEY `dataset_id` (`dataset_id`),
  KEY `performed_by` (`performed_by`),
  CONSTRAINT `demo_stage_audit_ibfk_1` FOREIGN KEY (`class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `demo_stage_audit_ibfk_2` FOREIGN KEY (`dataset_id`) REFERENCES `demo_dataset` (`id`),
  CONSTRAINT `demo_stage_audit_ibfk_3` FOREIGN KEY (`performed_by`) REFERENCES `nhan_vien` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `diem_danh`
--

DROP TABLE IF EXISTS `diem_danh`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `diem_thi`
--

DROP TABLE IF EXISTS `diem_thi`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `don_thanh_toan`
--

DROP TABLE IF EXISTS `don_thanh_toan`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dot_thi_thu`
--

DROP TABLE IF EXISTS `dot_thi_thu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `gia_tri_bao_luu`
--

DROP TABLE IF EXISTS `gia_tri_bao_luu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
  CONSTRAINT `chk_retention_status` CHECK ((`status` in (_cp850'AVAILABLE',_cp850'PARTIAL',_cp850'EXHAUSTED',_cp850'EXPIRED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `giao_dich`
--

DROP TABLE IF EXISTS `giao_dich`;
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

DROP TABLE IF EXISTS `hoa_don`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `hoan_tien`
--

DROP TABLE IF EXISTS `hoan_tien`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `hoc_vien`
--

DROP TABLE IF EXISTS `hoc_vien`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `hoc_vien` (
  `id` varchar(36) NOT NULL,
  `user_id` varchar(36) NOT NULL,
  `student_code` varchar(30) NOT NULL,
  `entrance_score` decimal(5,2) DEFAULT NULL,
  `enrollment_date` date DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `entrance_grading_model` varchar(12) NOT NULL DEFAULT 'GENERAL_10',
  PRIMARY KEY (`id`),
  UNIQUE KEY `user_id` (`user_id`),
  UNIQUE KEY `student_code` (`student_code`),
  CONSTRAINT `hoc_vien_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `nguoi_dung` (`id`),
  CONSTRAINT `hoc_vien_chk_1` CHECK (((`entrance_score` is null) or (`entrance_score` >= 0))),
  CONSTRAINT `hoc_vien_chk_2` CHECK ((`status` in (_utf8mb4'ACTIVE',_utf8mb4'ON_HOLD',_utf8mb4'GRADUATED',_utf8mb4'INACTIVE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ket_qua_cuoi_khoa`
--

DROP TABLE IF EXISTS `ket_qua_cuoi_khoa`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `khoa_hoc`
--

DROP TABLE IF EXISTS `khoa_hoc`;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `legacy_coupon_scope_archive`
--

DROP TABLE IF EXISTS `legacy_coupon_scope_archive`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `legacy_coupon_scope_archive` (
  `coupon_id` varchar(36) NOT NULL,
  `source_kind` varchar(12) NOT NULL,
  `course_id` varchar(36) DEFAULT NULL,
  `all_courses` tinyint(1) DEFAULT NULL,
  `archived_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY `uq_legacy_coupon_scope` (`coupon_id`,`source_kind`,`course_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `lich_hoc`
--

DROP TABLE IF EXISTS `lich_hoc`;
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
-- Table structure for table `lich_su_xep_lop`
--

DROP TABLE IF EXISTS `lich_su_xep_lop`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `lich_thi`
--

DROP TABLE IF EXISTS `lich_thi`;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `lop_hoc`
--

DROP TABLE IF EXISTS `lop_hoc`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `lop_hoc_code_sequence`
--

DROP TABLE IF EXISTS `lop_hoc_code_sequence`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `lop_hoc_code_sequence` (
  `code_prefix` varchar(20) NOT NULL,
  `next_number` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`code_prefix`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `luot_dung_ma`
--

DROP TABLE IF EXISTS `luot_dung_ma`;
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

DROP TABLE IF EXISTS `ma_giam_gia`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ma_giam_gia_code_sequence`
--

DROP TABLE IF EXISTS `ma_giam_gia_code_sequence`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ma_giam_gia_code_sequence` (
  `sequence_id` tinyint unsigned NOT NULL,
  `last_code_number` bigint unsigned NOT NULL,
  PRIMARY KEY (`sequence_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ma_nhan_vien_tu_tang`
--

DROP TABLE IF EXISTS `ma_nhan_vien_tu_tang`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ma_nhan_vien_tu_tang` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=100007 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `nguoi_dung`
--

DROP TABLE IF EXISTS `nguoi_dung`;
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

DROP TABLE IF EXISTS `nhan_vien`;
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
-- Table structure for table `password_reset`
--

DROP TABLE IF EXISTS `password_reset`;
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

DROP TABLE IF EXISTS `phong_hoc`;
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
-- Temporary view structure for view `report_bien_nhan`
--

DROP TABLE IF EXISTS `report_bien_nhan`;
/*!50001 DROP VIEW IF EXISTS `report_bien_nhan`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `report_bien_nhan` AS SELECT
 1 AS `reference`,
 1 AS `order_code`,
 1 AS `amount`,
 1 AS `reason`,
 1 AS `received_at`,
 1 AS `resolution`,
 1 AS `resolved_by`,
 1 AS `resolved_at`,
 1 AS `target_class_id`,
 1 AS `resolved_invoice_id`,
 1 AS `resolution_note`,
 1 AS `adjustment_refund`,
 1 AS `adjustment_refund_reference`*/;
SET character_set_client = @saved_cs_client;

--
-- Temporary view structure for view `report_giao_dich`
--

DROP TABLE IF EXISTS `report_giao_dich`;
/*!50001 DROP VIEW IF EXISTS `report_giao_dich`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `report_giao_dich` AS SELECT
 1 AS `id`,
 1 AS `invoice_id`,
 1 AS `collected_by`,
 1 AS `amount`,
 1 AS `paid_at`,
 1 AS `method`,
 1 AS `reference_code`,
 1 AS `status`*/;
SET character_set_client = @saved_cs_client;

--
-- Temporary view structure for view `report_hoan_tien`
--

DROP TABLE IF EXISTS `report_hoan_tien`;
/*!50001 DROP VIEW IF EXISTS `report_hoan_tien`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `report_hoan_tien` AS SELECT
 1 AS `id`,
 1 AS `request_id`,
 1 AS `invoice_id`,
 1 AS `amount`,
 1 AS `employee_id`,
 1 AS `note`,
 1 AS `created_at`,
 1 AS `method`*/;
SET character_set_client = @saved_cs_client;

--
-- Temporary view structure for view `report_sepay`
--

DROP TABLE IF EXISTS `report_sepay`;
/*!50001 DROP VIEW IF EXISTS `report_sepay`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `report_sepay` AS SELECT
 1 AS `reference`,
 1 AS `transaction_id`,
 1 AS `fingerprint`,
 1 AS `receiving_account`,
 1 AS `transfer_type`,
 1 AS `amount`,
 1 AS `payment_code`,
 1 AS `content`,
 1 AS `bank_reference`,
 1 AS `status`,
 1 AS `received_at`*/;
SET character_set_client = @saved_cs_client;

--
-- Table structure for table `sepay_su_kien`
--

DROP TABLE IF EXISTS `sepay_su_kien`;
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
-- Table structure for table `su_dung_bao_luu`
--

DROP TABLE IF EXISTS `su_dung_bao_luu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tai_khoan`
--

DROP TABLE IF EXISTS `tai_khoan`;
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

DROP TABLE IF EXISTS `tai_khoan_vai_tro`;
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

DROP TABLE IF EXISTS `thong_bao`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `vai_tro`
--

DROP TABLE IF EXISTS `vai_tro`;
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

DROP TABLE IF EXISTS `yeu_cau_hoc_vien`;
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
  CONSTRAINT `fk_student_request_course` FOREIGN KEY (`target_course_id`) REFERENCES `khoa_hoc` (`id`),
  CONSTRAINT `fk_student_request_retention` FOREIGN KEY (`retention_id`) REFERENCES `gia_tri_bao_luu` (`id`),
  CONSTRAINT `fk_student_request_source` FOREIGN KEY (`source_class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `fk_student_request_target` FOREIGN KEY (`target_class_id`) REFERENCES `lop_hoc` (`id`),
  CONSTRAINT `yeu_cau_hoc_vien_ibfk_1` FOREIGN KEY (`enrollment_id`) REFERENCES `dang_ky_hoc` (`id`),
  CONSTRAINT `yeu_cau_hoc_vien_ibfk_2` FOREIGN KEY (`reviewed_by`) REFERENCES `nhan_vien` (`id`),
  CONSTRAINT `chk_student_request_kind` CHECK ((`kind` in (_utf8mb4'CANCEL',_utf8mb4'HOLD',_utf8mb4'TRANSFER',_utf8mb4'RESUME'))),
  CONSTRAINT `yeu_cau_hoc_vien_chk_2` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'APPROVED',_utf8mb4'REJECTED',_utf8mb4'REFUNDED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping events for database 'red_english_refactor_20261212114623260'
--

--
-- Dumping routines for database 'red_english_refactor_20261212114623260'
--

--
-- Final view structure for view `class_business_time`
--

/*!50001 DROP VIEW IF EXISTS `class_business_time`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = cp850 */;
/*!50001 SET character_set_results     = cp850 */;
/*!50001 SET collation_connection      = cp850_general_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 SQL SECURITY DEFINER */
/*!50001 VIEW `class_business_time` AS select `c`.`id` AS `class_id`,coalesce(`d`.`business_now`,(utc_timestamp() + interval 7 hour)) AS `business_now`,`d`.`dataset_id` AS `dataset_id`,`d`.`stage` AS `stage`,`d`.`revision` AS `revision` from (`lop_hoc` `c` left join `demo_class_clock` `d` on((`d`.`class_id` = `c`.`id`))) */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;

--
-- Final view structure for view `report_bien_nhan`
--

/*!50001 DROP VIEW IF EXISTS `report_bien_nhan`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 SQL SECURITY DEFINER */
/*!50001 VIEW `report_bien_nhan` AS select `r`.`reference` AS `reference`,`r`.`order_code` AS `order_code`,`r`.`amount` AS `amount`,`r`.`reason` AS `reason`,`r`.`received_at` AS `received_at`,`r`.`resolution` AS `resolution`,`r`.`resolved_by` AS `resolved_by`,`r`.`resolved_at` AS `resolved_at`,`r`.`target_class_id` AS `target_class_id`,`r`.`resolved_invoice_id` AS `resolved_invoice_id`,`r`.`resolution_note` AS `resolution_note`,`r`.`adjustment_refund` AS `adjustment_refund`,`r`.`adjustment_refund_reference` AS `adjustment_refund_reference` from (`bien_nhan_thanh_toan` `r` join `don_thanh_toan` `o` on((`o`.`order_code` = `r`.`order_code`))) where (exists(select 1 from `demo_member` `d` where ((`d`.`entity_type` = 'STUDENT') and (`d`.`entity_id` = `o`.`student_id`))) is false and (not((`r`.`reference` like 'SEPAY-DEMO-%'))) and (not((`r`.`reference` like 'DEMO-ADMIN-%')))) */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;

--
-- Final view structure for view `report_giao_dich`
--

/*!50001 DROP VIEW IF EXISTS `report_giao_dich`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 SQL SECURITY DEFINER */
/*!50001 VIEW `report_giao_dich` AS select `g`.`id` AS `id`,`g`.`invoice_id` AS `invoice_id`,`g`.`collected_by` AS `collected_by`,`g`.`amount` AS `amount`,`g`.`paid_at` AS `paid_at`,`g`.`method` AS `method`,`g`.`reference_code` AS `reference_code`,`g`.`status` AS `status` from (`giao_dich` `g` join `hoa_don` `h` on((`h`.`id` = `g`.`invoice_id`))) where (exists(select 1 from `demo_member` `d` where ((`d`.`entity_type` = 'STUDENT') and (`d`.`entity_id` = `h`.`student_id`))) is false and (not((`g`.`reference_code` like 'SEPAY-DEMO-%'))) and (not((`g`.`reference_code` like 'DEMO-ADMIN-%')))) */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;

--
-- Final view structure for view `report_hoan_tien`
--

/*!50001 DROP VIEW IF EXISTS `report_hoan_tien`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 SQL SECURITY DEFINER */
/*!50001 VIEW `report_hoan_tien` AS select `f`.`id` AS `id`,`f`.`request_id` AS `request_id`,`f`.`invoice_id` AS `invoice_id`,`f`.`amount` AS `amount`,`f`.`employee_id` AS `employee_id`,`f`.`note` AS `note`,`f`.`created_at` AS `created_at`,`f`.`method` AS `method` from (`hoan_tien` `f` join `hoa_don` `h` on((`h`.`id` = `f`.`invoice_id`))) where exists(select 1 from `demo_member` `d` where ((`d`.`entity_type` = 'STUDENT') and (`d`.`entity_id` = `h`.`student_id`))) is false */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;

--
-- Final view structure for view `report_sepay`
--

/*!50001 DROP VIEW IF EXISTS `report_sepay`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = cp850 */;
/*!50001 SET character_set_results     = cp850 */;
/*!50001 SET collation_connection      = cp850_general_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 SQL SECURITY DEFINER */
/*!50001 VIEW `report_sepay` AS select `s`.`reference` AS `reference`,`s`.`transaction_id` AS `transaction_id`,`s`.`fingerprint` AS `fingerprint`,`s`.`receiving_account` AS `receiving_account`,`s`.`transfer_type` AS `transfer_type`,`s`.`amount` AS `amount`,`s`.`payment_code` AS `payment_code`,`s`.`content` AS `content`,`s`.`bank_reference` AS `bank_reference`,`s`.`status` AS `status`,`s`.`received_at` AS `received_at` from `sepay_su_kien` `s` where ((not((`s`.`reference` like 'SEPAY-DEMO-%'))) and (not((`s`.`reference` like 'DEMO-ADMIN-%')))) */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-12 11:48:36

-- Minimal non-secret bootstrap rows for a clean empty database.
INSERT IGNORE INTO vai_tro(id,name,description) VALUES ('ADMIN','Administrator',NULL),('TRAINING_STAFF','Training staff',NULL),('ACCOUNTANT','Accountant',NULL),('TEACHER','Teacher',NULL),('STUDENT','Student',NULL);
INSERT IGNORE INTO cau_hinh_bao_luu(id,max_elapsed_percent,validity_months,max_holds_per_enrollment) VALUES (1,50,6,1);

-- New accounts: normalized given name + creation year in Vietnam + sequence.
-- Existing account names, credentials and profile records are unchanged.
CREATE TABLE IF NOT EXISTS account_username_sequence (
    prefix VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    last_number BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (prefix),
    CONSTRAINT chk_username_sequence_nonnegative CHECK (last_number >= 0)
) ENGINE=InnoDB;
