-- M61: retire simulation controls; preserve every business row and the existing report boundary.
-- Requires a completed production backup, isolated restore rehearsal, and application maintenance.
-- This is an UPGRADE, never run database/english-center.sql over an existing database.
-- Archive the seven retiring tables outside Git before execution. No business table is dropped.
DELIMITER $$
DROP PROCEDURE IF EXISTS release61_prepare$$
CREATE PROCEDURE release61_prepare()
BEGIN
  IF DATABASE()<>'railway' AND DATABASE() NOT LIKE 'red_english_release_%' THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='M61: unexpected target schema';
  END IF;
  IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='demo_member') THEN
    IF (SELECT COUNT(*) FROM `demo_member`) <> 0 THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='M61: non-empty demo_member; archive and account-scope review required';
    END IF;
  END IF;
  IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='demo_dataset') THEN
    IF (SELECT COUNT(*) FROM `demo_dataset`) <> 0 THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='M61: non-empty demo_dataset; archive and account-scope review required';
    END IF;
  END IF;
  IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='demo_class_clock') THEN
    IF (SELECT COUNT(*) FROM `demo_class_clock`) <> 0 THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='M61: non-empty demo_class_clock; archive and account-scope review required';
    END IF;
  END IF;
  IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='demo_stage_audit') THEN
    IF (SELECT COUNT(*) FROM `demo_stage_audit`) <> 0 THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='M61: non-empty demo_stage_audit; archive and account-scope review required';
    END IF;
  END IF;
  IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='demo_email_outbox') THEN
    IF (SELECT COUNT(*) FROM `demo_email_outbox`) <> 0 THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='M61: non-empty demo_email_outbox; archive and account-scope review required';
    END IF;
  END IF;
  DROP TEMPORARY TABLE IF EXISTS release61_excluded_students;
  CREATE TEMPORARY TABLE release61_excluded_students (id VARCHAR(36) PRIMARY KEY);
  INSERT INTO release61_excluded_students(id)
    SELECT DISTINCT h.student_id FROM giao_dich g JOIN hoa_don h ON h.id=g.invoice_id
      LEFT JOIN report_giao_dich visible_row ON visible_row.id=g.id WHERE visible_row.id IS NULL;
  IF EXISTS (SELECT 1 FROM release61_excluded_students hidden_student
      JOIN hoa_don h ON h.student_id=hidden_student.id JOIN giao_dich g ON g.invoice_id=h.id
      JOIN report_giao_dich visible_row ON visible_row.id=g.id) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='M61: mixed business/history learner; per-transaction preservation is required';
  END IF;
  DROP TEMPORARY TABLE IF EXISTS release61_excluded_events;
  CREATE TEMPORARY TABLE release61_excluded_events (`reference` VARCHAR(255) PRIMARY KEY);
  INSERT INTO release61_excluded_events(`reference`)
    SELECT source_event.`reference` FROM sepay_su_kien source_event
      LEFT JOIN report_sepay visible_event ON visible_event.`reference`=source_event.`reference`
      WHERE visible_event.`reference` IS NULL;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
      AND table_name='hoc_vien' AND column_name='reporting_excluded') THEN
    ALTER TABLE hoc_vien ADD COLUMN reporting_excluded TINYINT(1) NOT NULL DEFAULT 0;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
      AND table_name='sepay_su_kien' AND column_name='reporting_excluded') THEN
    ALTER TABLE sepay_su_kien ADD COLUMN reporting_excluded TINYINT(1) NOT NULL DEFAULT 0;
  END IF;
  UPDATE hoc_vien learner JOIN release61_excluded_students excluded ON excluded.id=learner.id
    SET learner.reporting_excluded=1;
  UPDATE sepay_su_kien source_event JOIN release61_excluded_events excluded
    ON excluded.`reference`=source_event.`reference` SET source_event.reporting_excluded=1;
END$$
CALL release61_prepare()$$
DROP PROCEDURE release61_prepare$$
DELIMITER ;
CREATE OR REPLACE SQL SECURITY INVOKER VIEW `class_business_time` AS select c.id AS class_id,(UTC_TIMESTAMP()+INTERVAL 7 HOUR) AS business_now FROM lop_hoc c;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW `report_bien_nhan` AS select `r`.`reference` AS `reference`,`r`.`order_code` AS `order_code`,`r`.`amount` AS `amount`,`r`.`reason` AS `reason`,`r`.`received_at` AS `received_at`,`r`.`resolution` AS `resolution`,`r`.`resolved_by` AS `resolved_by`,`r`.`resolved_at` AS `resolved_at`,`r`.`target_class_id` AS `target_class_id`,`r`.`resolved_invoice_id` AS `resolved_invoice_id`,`r`.`resolution_note` AS `resolution_note`,`r`.`adjustment_refund` AS `adjustment_refund`,`r`.`adjustment_refund_reference` AS `adjustment_refund_reference` FROM bien_nhan_thanh_toan r LEFT JOIN don_thanh_toan o ON o.order_code=r.order_code LEFT JOIN hoc_vien owner ON owner.id=o.student_id WHERE COALESCE(owner.reporting_excluded,FALSE)=FALSE;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW `report_giao_dich` AS select `g`.`id` AS `id`,`g`.`invoice_id` AS `invoice_id`,`g`.`collected_by` AS `collected_by`,`g`.`amount` AS `amount`,`g`.`paid_at` AS `paid_at`,`g`.`method` AS `method`,`g`.`reference_code` AS `reference_code`,`g`.`status` AS `status` FROM giao_dich g JOIN hoa_don h ON h.id=g.invoice_id JOIN hoc_vien owner ON owner.id=h.student_id WHERE owner.reporting_excluded=FALSE;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW `report_hoan_tien` AS select `f`.`id` AS `id`,`f`.`request_id` AS `request_id`,`f`.`invoice_id` AS `invoice_id`,`f`.`amount` AS `amount`,`f`.`employee_id` AS `employee_id`,`f`.`note` AS `note`,`f`.`created_at` AS `created_at`,`f`.`method` AS `method` FROM hoan_tien f JOIN hoa_don h ON h.id=f.invoice_id JOIN hoc_vien owner ON owner.id=h.student_id WHERE owner.reporting_excluded=FALSE;

CREATE OR REPLACE SQL SECURITY INVOKER VIEW `report_sepay` AS select `s`.`reference` AS `reference`,`s`.`transaction_id` AS `transaction_id`,`s`.`fingerprint` AS `fingerprint`,`s`.`receiving_account` AS `receiving_account`,`s`.`transfer_type` AS `transfer_type`,`s`.`amount` AS `amount`,`s`.`payment_code` AS `payment_code`,`s`.`content` AS `content`,`s`.`bank_reference` AS `bank_reference`,`s`.`status` AS `status`,`s`.`received_at` AS `received_at` FROM sepay_su_kien s WHERE s.reporting_excluded=FALSE;
DROP TRIGGER IF EXISTS demo_enrollment_insert;
DROP TRIGGER IF EXISTS demo_enrollment_update;
DROP TABLE IF EXISTS demo_stage_audit;
DROP TABLE IF EXISTS demo_class_clock;
DROP TABLE IF EXISTS demo_email_outbox;
DROP TABLE IF EXISTS demo_member;
DROP TABLE IF EXISTS demo_payment_audit;
DROP TABLE IF EXISTS demo_dataset;
DROP TABLE IF EXISTS completion_test_mode;
DROP TEMPORARY TABLE IF EXISTS release61_excluded_students;
DROP TEMPORARY TABLE IF EXISTS release61_excluded_events;
SELECT 'M61_NORMAL_OPERATION_APPLIED' AS migration_result;
