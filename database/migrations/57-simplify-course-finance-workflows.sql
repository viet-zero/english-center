-- Simplify the academic and finance core after migrations 39-56.
-- Run only against a verified backup/isolated schema before any production approval.
-- Destructive changes are blocked by preflight checks that protect financial and student history.

DROP PROCEDURE IF EXISTS preflight_simplify_red_english;
DELIMITER $$
CREATE PROCEDURE preflight_simplify_red_english()
BEGIN
  IF EXISTS (
    SELECT 1 FROM chi_tiet_hoa_don d
    JOIN hoa_don h ON h.id=d.invoice_id
    JOIN dang_ky_hoc_phan e ON e.id=d.enrollment_id
    WHERE h.student_id<>e.student_id OR h.total_paid>d.total
       OR h.total_due<>d.total OR h.discount<>d.discount
       OR h.retention_credit_applied<>d.retention_credit_applied
       OR d.total<>d.amount-d.discount-d.retention_credit_applied
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Invoice/detail/enrollment financial mismatch; reconcile before simplifying invoices';
  END IF;

  IF EXISTS (
    SELECT 1 FROM hoa_don h LEFT JOIN chi_tiet_hoa_don d ON d.invoice_id=h.id
    WHERE d.invoice_id IS NULL
  ) OR EXISTS (
    SELECT 1 FROM chi_tiet_hoa_don d LEFT JOIN hoa_don h ON h.id=d.invoice_id
    WHERE h.id IS NULL
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Every invoice must map to exactly one enrollment before merging invoice details';
  END IF;

  IF EXISTS (
    SELECT d.invoice_id FROM chi_tiet_hoa_don d
    GROUP BY d.invoice_id HAVING COUNT(*)<>1
  ) OR EXISTS (
    SELECT d.enrollment_id FROM chi_tiet_hoa_don d
    GROUP BY d.enrollment_id HAVING COUNT(*)<>1
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Invoice/detail mapping is not one-to-one';
  END IF;

  IF EXISTS (
    SELECT 1 FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id
    JOIN dang_ky_hoc_phan e ON e.class_id=c.id
    WHERE e.course_id IS NOT NULL AND e.course_id<>m.course_id
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Class and enrollment course ownership conflicts';
  END IF;

  IF EXISTS (
    SELECT 1 FROM hoc_phan m
    WHERE NOT EXISTS (SELECT 1 FROM lop_hoc c WHERE c.module_id=m.id)
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='An old course offering has no class to receive its descriptive, tuition, duration, and status values';
  END IF;

  IF EXISTS (
    SELECT 1 FROM ket_qua_cuoi_khoa r
    JOIN hoc_phan m ON m.id=r.module_id
    WHERE r.course_id<>m.course_id
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Final result course/module history conflicts';
  END IF;

  IF EXISTS (
    SELECT 1 FROM giam_thi_ky_thi GROUP BY exam_id HAVING COUNT(*)>1
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='An exam has multiple invigilators; resolve before reducing to one';
  END IF;

  IF EXISTS (
    SELECT 1 FROM lich_thi x JOIN giam_thi_ky_thi g ON g.exam_id=x.id
    WHERE x.invigilator_id IS NOT NULL AND x.invigilator_id<>g.employee_id
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Exam invigilator sources conflict';
  END IF;

  -- Existing online-content history is copied into legacy archives before the live tables are dropped.

  IF EXISTS (
    SELECT 1 FROM cash_handover_batch b
    LEFT JOIN cash_handover_batch_item i ON i.batch_id=b.batch_id
    GROUP BY b.batch_id HAVING COUNT(i.order_code)=0
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='A cash handover batch has no order items';
  END IF;

  IF EXISTS (
    SELECT b.batch_id FROM cash_handover_batch b
    JOIN cash_handover_batch_item i ON i.batch_id=b.batch_id
    GROUP BY b.batch_id,b.declared_total
    HAVING SUM(i.amount)<>b.declared_total
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Declared cash batch total differs from the sum of its per-order amounts';
  END IF;

  IF EXISTS (
    SELECT 1 FROM cash_handover_batch b
    JOIN cash_handover_batch_item i ON i.batch_id=b.batch_id
    GROUP BY b.batch_id,b.status,b.declared_total,b.actual_received_total
    HAVING COUNT(*)>1 AND (SUM(i.amount)<>b.declared_total
      OR (b.status='CONFIRMED' AND b.actual_received_total<>b.declared_total))
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='A multi-order cash batch contains a discrepancy that cannot be allocated safely';
  END IF;

  IF EXISTS (
    SELECT 1 FROM cash_handover_batch b
    JOIN cash_handover_cashbook cb ON cb.batch_id=b.batch_id
    WHERE b.status='CONFIRMED' AND cb.amount<>b.actual_received_total
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Cashbook and confirmed handover totals differ';
  END IF;

  IF EXISTS (
    SELECT 1 FROM cash_handover_batch_item i
    JOIN don_thanh_toan o ON o.order_code=i.order_code
    WHERE i.invoice_id<>o.invoice_id
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Cash handover order and invoice links differ';
  END IF;

  IF EXISTS (
    SELECT 1 FROM deferred_course_order d JOIN don_thanh_toan o ON o.order_code=d.order_code
    WHERE o.status NOT IN ('PAID','ENROLLED','EXPIRED','CANCELLED','FAILED','REFUNDED')
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Resolve active deferred-course orders before removing prerequisite ordering';
  END IF;

  IF EXISTS (
    SELECT 1 FROM information_schema.KEY_COLUMN_USAGE
    WHERE CONSTRAINT_SCHEMA=DATABASE() AND REFERENCED_TABLE_SCHEMA=DATABASE()
      AND REFERENCED_TABLE_NAME='hoc_phan'
      AND TABLE_NAME NOT IN ('lop_hoc','ket_qua_cuoi_khoa','noi_dung_lop')
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='An unexpected table still references course modules';
  END IF;

  IF EXISTS (
    SELECT 1 FROM information_schema.KEY_COLUMN_USAGE
    WHERE CONSTRAINT_SCHEMA=DATABASE() AND REFERENCED_TABLE_SCHEMA=DATABASE()
      AND REFERENCED_TABLE_NAME='chi_tiet_hoa_don'
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='An unexpected table references invoice details';
  END IF;

  IF EXISTS (
    SELECT 1 FROM information_schema.KEY_COLUMN_USAGE
    WHERE CONSTRAINT_SCHEMA=DATABASE() AND REFERENCED_TABLE_SCHEMA=DATABASE()
      AND REFERENCED_TABLE_NAME='ma_don_hien_thi'
      AND TABLE_NAME<>'ma_don_hien_thi'
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='An unexpected table references the legacy display-order mapping';
  END IF;

  IF EXISTS (
    SELECT 1 FROM information_schema.KEY_COLUMN_USAGE
    WHERE CONSTRAINT_SCHEMA=DATABASE()
      AND REFERENCED_TABLE_SCHEMA=DATABASE()
      AND REFERENCED_TABLE_NAME IN ('ca_thu_tien','ma_ca_thu_tien')
      AND TABLE_NAME NOT IN ('ca_thu_tien','ma_ca_thu_tien')
      AND NOT (
        (TABLE_NAME='bien_nhan_thanh_toan' AND COLUMN_NAME='refund_shift_id')
        OR (TABLE_NAME='giao_dich' AND COLUMN_NAME='shift_id')
        OR (TABLE_NAME='hoan_tien_demo' AND COLUMN_NAME='shift_id')
      )
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Unexpected table references cash shift history; inspect before simplifying';
  END IF;

  IF EXISTS (
    SELECT 1 FROM information_schema.TABLES
    WHERE TABLE_SCHEMA=DATABASE()
      AND TABLE_NAME IN ('legacy_ca_thu_tien_archive','legacy_ma_ca_thu_tien_archive')
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Cash shift archive table already exists; inspect the previous migration state';
  END IF;

END$$
DELIMITER ;
CALL preflight_simplify_red_english();
DROP PROCEDURE preflight_simplify_red_english;

DROP PROCEDURE IF EXISTS archive_optional_refactor_history;
DELIMITER $$
CREATE PROCEDURE archive_optional_refactor_history()
BEGIN
  IF EXISTS (SELECT 1 FROM noi_dung_lop LIMIT 1) THEN
    CREATE TABLE legacy_noi_dung_lop_archive AS SELECT * FROM noi_dung_lop WHERE 1=0;
    ALTER TABLE legacy_noi_dung_lop_archive ADD COLUMN archived_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
    INSERT INTO legacy_noi_dung_lop_archive SELECT n.*,CURRENT_TIMESTAMP FROM noi_dung_lop n;
  END IF;
  IF EXISTS (SELECT 1 FROM bai_nop LIMIT 1) THEN
    CREATE TABLE legacy_bai_nop_archive AS SELECT * FROM bai_nop WHERE 1=0;
    ALTER TABLE legacy_bai_nop_archive ADD COLUMN archived_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
    INSERT INTO legacy_bai_nop_archive SELECT b.*,CURRENT_TIMESTAMP FROM bai_nop b;
  END IF;
  IF EXISTS (SELECT 1 FROM deferred_course_order LIMIT 1) THEN
    CREATE TABLE legacy_deferred_course_order_archive AS SELECT * FROM deferred_course_order WHERE 1=0;
    ALTER TABLE legacy_deferred_course_order_archive ADD COLUMN archived_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;
    INSERT INTO legacy_deferred_course_order_archive SELECT d.*,CURRENT_TIMESTAMP FROM deferred_course_order d;
  END IF;
END$$
DELIMITER ;
CALL archive_optional_refactor_history();
DROP PROCEDURE archive_optional_refactor_history;

CREATE TABLE legacy_coupon_scope_archive (
  coupon_id VARCHAR(36) NOT NULL,
  source_kind VARCHAR(12) NOT NULL,
  course_id VARCHAR(36) NULL,
  all_courses TINYINT(1) NULL,
  archived_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_legacy_coupon_scope(coupon_id,source_kind,course_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
INSERT INTO legacy_coupon_scope_archive(coupon_id,source_kind,course_id,all_courses)
SELECT id,'BASE',course_id,all_courses FROM ma_giam_gia;
INSERT INTO legacy_coupon_scope_archive(coupon_id,source_kind,course_id)
SELECT coupon_id,'LINK',course_id FROM ma_giam_gia_khoa_hoc;

-- Keep the existing readable payment-order numbers while moving their sequence onto the order row.
ALTER TABLE don_thanh_toan ADD COLUMN display_number BIGINT UNSIGNED NULL AFTER order_code,
  ADD UNIQUE KEY uq_payment_display_number(display_number);
UPDATE don_thanh_toan o JOIN ma_don_hien_thi m ON m.order_code=o.order_code
SET o.display_number=m.display_number;
ALTER TABLE don_thanh_toan MODIFY display_number BIGINT UNSIGNED NOT NULL AUTO_INCREMENT;
DROP TABLE ma_don_hien_thi;

-- Remove cash-shift storage only when it is truly empty and its three incoming links are all NULL.
-- If any parent row or link has historical value, preserve the original tables and FK links as archives.
DROP PROCEDURE IF EXISTS simplify_cash_shift_storage;
DELIMITER $$
CREATE PROCEDURE simplify_cash_shift_storage()
BEGIN
  DECLARE shift_rows BIGINT DEFAULT 0;
  DECLARE linked_rows BIGINT DEFAULT 0;
  DECLARE has_ca TINYINT DEFAULT 0;
  DECLARE has_ma TINYINT DEFAULT 0;
  DECLARE done TINYINT DEFAULT 0;
  DECLARE child_table VARCHAR(64);
  DECLARE fk_name VARCHAR(64);
  DECLARE fk_cursor CURSOR FOR
    SELECT DISTINCT TABLE_NAME, CONSTRAINT_NAME
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE CONSTRAINT_SCHEMA=DATABASE() AND REFERENCED_TABLE_SCHEMA=DATABASE()
      AND REFERENCED_TABLE_NAME IN ('ca_thu_tien','ma_ca_thu_tien');
  DECLARE CONTINUE HANDLER FOR NOT FOUND SET done=1;

  SELECT COUNT(*) INTO has_ca FROM information_schema.TABLES
  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='ca_thu_tien' AND TABLE_TYPE='BASE TABLE';
  SELECT COUNT(*) INTO has_ma FROM information_schema.TABLES
  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='ma_ca_thu_tien' AND TABLE_TYPE='BASE TABLE';

  IF has_ca=1 THEN
    SET @cash_shift_count=0;
    PREPARE cash_shift_count_stmt FROM 'SELECT COUNT(*) INTO @cash_shift_count FROM ca_thu_tien';
    EXECUTE cash_shift_count_stmt; DEALLOCATE PREPARE cash_shift_count_stmt;
    SET shift_rows=shift_rows+@cash_shift_count;
  END IF;
  IF has_ma=1 THEN
    SET @cash_shift_count=0;
    PREPARE cash_shift_count_stmt FROM 'SELECT COUNT(*) INTO @cash_shift_count FROM ma_ca_thu_tien';
    EXECUTE cash_shift_count_stmt; DEALLOCATE PREPARE cash_shift_count_stmt;
    SET shift_rows=shift_rows+@cash_shift_count;
  END IF;

  IF EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='bien_nhan_thanh_toan' AND COLUMN_NAME='refund_shift_id') THEN
    SELECT COUNT(*) INTO linked_rows FROM bien_nhan_thanh_toan WHERE refund_shift_id IS NOT NULL;
  END IF;
  IF EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='giao_dich' AND COLUMN_NAME='shift_id') THEN
    SET @cash_shift_links=0;
    PREPARE cash_shift_link_stmt FROM 'SELECT COUNT(*) INTO @cash_shift_links FROM giao_dich WHERE shift_id IS NOT NULL';
    EXECUTE cash_shift_link_stmt; DEALLOCATE PREPARE cash_shift_link_stmt;
    SET linked_rows=linked_rows+@cash_shift_links;
  END IF;
  IF EXISTS (SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='hoan_tien_demo' AND COLUMN_NAME='shift_id') THEN
    SELECT COUNT(*) INTO @cash_shift_links FROM hoan_tien_demo WHERE shift_id IS NOT NULL;
    SET linked_rows=linked_rows+@cash_shift_links;
  END IF;

  IF shift_rows=0 AND linked_rows=0 THEN
    BEGIN
      DECLARE CONTINUE HANDLER FOR NOT FOUND SET done=1;
      OPEN fk_cursor;
      drop_fk_loop: LOOP
        FETCH fk_cursor INTO child_table,fk_name;
        IF done=1 THEN LEAVE drop_fk_loop; END IF;
        SET @drop_fk_sql=CONCAT('ALTER TABLE `',REPLACE(child_table,'`','``'),'` DROP FOREIGN KEY `',REPLACE(fk_name,'`','``'),'`');
        PREPARE drop_fk_stmt FROM @drop_fk_sql; EXECUTE drop_fk_stmt; DEALLOCATE PREPARE drop_fk_stmt;
      END LOOP;
      CLOSE fk_cursor;
    END;
    ALTER TABLE bien_nhan_thanh_toan DROP COLUMN refund_shift_id;
    ALTER TABLE giao_dich DROP COLUMN shift_id;
    ALTER TABLE hoan_tien_demo DROP COLUMN shift_id;
    DROP TABLE IF EXISTS ma_ca_thu_tien,ca_thu_tien;
  ELSE
    SET @legacy_ca_exists=has_ca;
    SET @legacy_ma_exists=has_ma;
    SET @legacy_sql=CASE
      WHEN @legacy_ca_exists=1 AND @legacy_ma_exists=1 THEN
        'RENAME TABLE ca_thu_tien TO legacy_ca_thu_tien_archive, ma_ca_thu_tien TO legacy_ma_ca_thu_tien_archive'
      WHEN @legacy_ca_exists=1 THEN 'RENAME TABLE ca_thu_tien TO legacy_ca_thu_tien_archive'
      WHEN @legacy_ma_exists=1 THEN 'RENAME TABLE ma_ca_thu_tien TO legacy_ma_ca_thu_tien_archive'
      ELSE 'SELECT 1'
    END;
    PREPARE legacy_stmt FROM @legacy_sql; EXECUTE legacy_stmt; DEALLOCATE PREPARE legacy_stmt;
  END IF;
END$$
DELIMITER ;
CALL simplify_cash_shift_storage();
DROP PROCEDURE simplify_cash_shift_storage;

-- Replace the multiple-invigilator bridge before deleting it.
UPDATE lich_thi x JOIN giam_thi_ky_thi g ON g.exam_id=x.id
SET x.invigilator_id=COALESCE(x.invigilator_id,g.employee_id);
ALTER TABLE lich_thi DROP FOREIGN KEY lich_thi_ibfk_2;
ALTER TABLE lich_thi ADD CONSTRAINT fk_exam_invigilator FOREIGN KEY (invigilator_id) REFERENCES nhan_vien(id);
DROP TABLE giam_thi_ky_thi;

-- One course owns each class. Transfer the old offering's descriptive and pricing attributes
-- to the class row, then remove the module identity and table entirely.
-- The v56 demo trigger references module_id, so remove it before the old class column disappears.
DROP TRIGGER IF EXISTS demo_enrollment_insert;
DROP TRIGGER IF EXISTS demo_enrollment_update;
ALTER TABLE lop_hoc ADD COLUMN course_id VARCHAR(36) NULL AFTER id;
ALTER TABLE lop_hoc
  ADD COLUMN class_name VARCHAR(150) NULL AFTER course_id,
  ADD COLUMN class_sequence INT NULL AFTER class_name,
  ADD COLUMN tuition DECIMAL(15,2) NULL AFTER class_sequence,
  ADD COLUMN duration_hours INT NULL AFTER tuition,
  ADD COLUMN offering_status VARCHAR(20) NULL AFTER duration_hours;
UPDATE lop_hoc c JOIN hoc_phan m ON m.id=c.module_id
SET c.course_id=m.course_id,c.class_name=m.name,c.class_sequence=m.sequence_number,
    c.tuition=m.tuition,c.duration_hours=m.duration_hours,c.offering_status=m.status;
ALTER TABLE lop_hoc MODIFY course_id VARCHAR(36) NOT NULL,
  ADD KEY idx_class_course (course_id),
  ADD CONSTRAINT fk_class_course FOREIGN KEY (course_id) REFERENCES khoa_hoc(id),
  DROP FOREIGN KEY lop_hoc_ibfk_1,
  DROP INDEX module_id,
  DROP COLUMN module_id;

-- Keep registration at course level before placement and synchronize existing class enrollments.
UPDATE dang_ky_hoc_phan e JOIN lop_hoc c ON c.id=e.class_id
SET e.course_id=c.course_id
WHERE e.course_id IS NULL;
UPDATE ket_qua_cuoi_khoa r
JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id
JOIN lop_hoc c ON c.id=e.class_id
SET r.course_id=c.course_id;
UPDATE ket_qua_cuoi_khoa r JOIN hoc_phan m ON m.id=r.module_id
SET r.course_id=m.course_id;
ALTER TABLE ket_qua_cuoi_khoa DROP FOREIGN KEY ket_qua_cuoi_khoa_ibfk_3,
  DROP INDEX module_id,
  DROP COLUMN module_id;

-- Move the one-to-one invoice line onto the invoice without changing the paid amount or transaction ledger.
ALTER TABLE hoa_don
  ADD COLUMN enrollment_id VARCHAR(36) NULL AFTER student_id,
  ADD COLUMN tuition_amount DECIMAL(15,2) NULL AFTER enrollment_id,
  ADD COLUMN legacy_detail_id VARCHAR(36) NULL AFTER tuition_amount;
UPDATE hoa_don h JOIN chi_tiet_hoa_don d ON d.invoice_id=h.id
SET h.enrollment_id=d.enrollment_id,h.tuition_amount=d.amount,h.legacy_detail_id=d.id,
    h.discount=d.discount,h.retention_credit_applied=d.retention_credit_applied,
    h.total_due=d.total;
ALTER TABLE hoa_don
  MODIFY enrollment_id VARCHAR(36) NOT NULL,
  MODIFY tuition_amount DECIMAL(15,2) NOT NULL,
  MODIFY legacy_detail_id VARCHAR(36) NULL,
  ADD UNIQUE KEY uq_invoice_enrollment (enrollment_id),
  ADD UNIQUE KEY uq_invoice_legacy_detail (legacy_detail_id),
  ADD CONSTRAINT fk_invoice_enrollment FOREIGN KEY (enrollment_id) REFERENCES dang_ky_hoc_phan(id),
  ADD CONSTRAINT chk_invoice_tuition_balance CHECK (tuition_amount=total_due+discount+retention_credit_applied);
DROP TABLE chi_tiet_hoa_don;

-- Change only the table name: every refund row and its original request, invoice and employee links remain intact.
RENAME TABLE hoan_tien_demo TO hoan_tien;
-- Recreate reporting views with explicit columns so dropping obsolete shift links cannot leave SELECT * views invalid.
CREATE OR REPLACE VIEW report_giao_dich AS
 SELECT g.id,g.invoice_id,g.collected_by,g.amount,g.paid_at,g.method,g.reference_code,g.status
 FROM giao_dich g JOIN hoa_don h ON h.id=g.invoice_id
 WHERE NOT EXISTS(SELECT 1 FROM demo_member d WHERE d.entity_type='STUDENT' AND d.entity_id=h.student_id)
 AND g.reference_code NOT LIKE 'SEPAY-DEMO-%' AND g.reference_code NOT LIKE 'DEMO-ADMIN-%';
CREATE OR REPLACE VIEW report_bien_nhan AS
 SELECT r.reference,r.order_code,r.amount,r.reason,r.received_at,r.resolution,r.resolved_by,r.resolved_at,
        r.target_class_id,r.resolved_invoice_id,r.resolution_note,r.adjustment_refund,r.adjustment_refund_reference
 FROM bien_nhan_thanh_toan r JOIN don_thanh_toan o ON o.order_code=r.order_code
 WHERE NOT EXISTS(SELECT 1 FROM demo_member d WHERE d.entity_type='STUDENT' AND d.entity_id=o.student_id)
 AND r.reference NOT LIKE 'SEPAY-DEMO-%' AND r.reference NOT LIKE 'DEMO-ADMIN-%';
CREATE OR REPLACE VIEW report_hoan_tien AS
 SELECT f.id,f.request_id,f.invoice_id,f.amount,f.employee_id,f.note,f.created_at,f.method
 FROM hoan_tien f JOIN hoa_don h ON h.id=f.invoice_id
 WHERE NOT EXISTS(SELECT 1 FROM demo_member d WHERE d.entity_type='STUDENT' AND d.entity_id=h.student_id);

-- A cash payment is handed over and confirmed per order. Carry batch history into the corresponding order rows.
ALTER TABLE cash_handover
  ADD COLUMN declared_amount DECIMAL(15,2) NULL,
  ADD COLUMN actual_handed_amount DECIMAL(15,2) NULL,
  ADD COLUMN legacy_actual_unrecorded BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN discrepancy_reason VARCHAR(1000) NULL,
  ADD COLUMN legacy_batch_id BIGINT NULL,
  ADD COLUMN legacy_cashbook_entry_id BIGINT NULL,
  ADD COLUMN cashbook_recorded_by VARCHAR(36) NULL,
  ADD COLUMN cashbook_recorded_at DATETIME NULL;
UPDATE cash_handover c
JOIN don_thanh_toan o ON o.order_code=c.order_code
SET c.declared_amount=o.amount,
    c.legacy_actual_unrecorded=(c.handed_at IS NOT NULL),
    c.actual_handed_amount=NULL,
    c.discrepancy_reason=CASE WHEN c.handed_at IS NOT NULL
      THEN 'Lịch sử cũ không lưu số tiền thực nhận.' ELSE NULL END;
UPDATE cash_handover c
JOIN cash_handover_batch_item i ON i.order_code=c.order_code
JOIN cash_handover_batch b ON b.batch_id=i.batch_id
LEFT JOIN cash_handover_cashbook cb ON cb.batch_id=b.batch_id
SET c.received_by=COALESCE(c.received_by,b.created_by),
    c.received_at=COALESCE(c.received_at,b.created_at),
    c.handed_to=COALESCE(c.handed_to,b.confirmed_by),
    c.handed_at=COALESCE(c.handed_at,b.confirmed_at),
    c.declared_amount=i.amount,
    c.legacy_actual_unrecorded=FALSE,
    c.legacy_batch_id=b.batch_id,
    c.legacy_cashbook_entry_id=cb.entry_id,
    c.cashbook_recorded_by=cb.recorded_by,
    c.cashbook_recorded_at=cb.recorded_at,
    c.actual_handed_amount=CASE WHEN b.status='CONFIRMED'
      THEN CASE WHEN (SELECT COUNT(*) FROM cash_handover_batch_item x WHERE x.batch_id=b.batch_id)=1
        THEN COALESCE(cb.amount,b.actual_received_total,i.amount) ELSE i.amount END
      ELSE NULL END,
    c.discrepancy_reason=b.discrepancy_reason;
ALTER TABLE cash_handover MODIFY declared_amount DECIMAL(15,2) NOT NULL,
  ADD CONSTRAINT chk_cash_handover_declared CHECK (declared_amount>=0),
  ADD CONSTRAINT chk_cash_handover_actual CHECK (actual_handed_amount IS NULL OR actual_handed_amount>=0);
DROP TABLE cash_handover_cashbook;
DROP TABLE cash_handover_batch_item;
DROP TABLE cash_handover_batch;

-- Keep the coupon usage ledger, but make all existing and new coupons course-independent.
ALTER TABLE ma_giam_gia DROP FOREIGN KEY ma_giam_gia_ibfk_1,
  DROP INDEX course_id,DROP COLUMN course_id,DROP COLUMN all_courses;
DROP TABLE ma_giam_gia_khoa_hoc;

-- Preserve prior student notifications in the shared user inbox, including their original read state and time.
INSERT IGNORE INTO app_notification(recipient_user_id,event_key,type,message,href,created_at,read_at)
SELECT s.user_id,CONCAT('legacy-',n.id),'ACTIVITY',n.message,NULL,n.created_at,n.read_at
FROM thong_bao n JOIN hoc_vien s ON s.id=n.student_id;
INSERT IGNORE INTO app_notification(recipient_user_id,event_key,type,message,href,created_at)
SELECT s.user_id,SHA2(CONCAT('attendance-warning:',e.id),256),'ATTENDANCE',
       'Đã có cảnh báo chuyên cần cho khóa học của bạn. Vui lòng xem lại lịch học.',
       'student/classes',CURRENT_TIMESTAMP
FROM canh_bao_chuyen_can w JOIN dang_ky_hoc_phan e ON e.id=w.enrollment_id
JOIN hoc_vien s ON s.id=e.student_id;
DROP TABLE thong_bao;
DROP TABLE canh_bao_chuyen_can;
RENAME TABLE app_notification TO thong_bao;

-- Online lesson content and homework rows were copied to non-live archives above.
DROP TABLE bai_nop;
DROP TABLE noi_dung_lop;
DROP TABLE hoc_phan;

-- Remove old prerequisite ordering. Cash-shift storage is either dropped when empty or archived when used.
DROP TABLE IF EXISTS deferred_course_order;

-- Rename the enrollment table only after all data transformations have referenced its old name.
RENAME TABLE dang_ky_hoc_phan TO dang_ky_hoc;

-- The column/course relationship is the sole demo isolation source after module removal.
DELIMITER $$
CREATE TRIGGER demo_enrollment_insert BEFORE INSERT ON dang_ky_hoc FOR EACH ROW
BEGIN
 DECLARE ds VARCHAR(36); DECLARE dc VARCHAR(36); DECLARE dk VARCHAR(36);
 SET ds=(SELECT dataset_id FROM demo_member WHERE entity_type='STUDENT' AND entity_id=NEW.student_id);
 SET dc=(SELECT dataset_id FROM demo_member WHERE entity_type='CLASS' AND entity_id=NEW.class_id);
 SET dk=(SELECT dataset_id FROM demo_member WHERE entity_type='COURSE' AND entity_id=COALESCE(NEW.course_id,(SELECT c.course_id FROM lop_hoc c WHERE c.id=NEW.class_id)));
 IF NOT(ds <=> dk) OR (NEW.class_id IS NOT NULL AND NOT(ds <=> dc)) THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Demo and real enrollments must remain isolated';
 END IF;
END$$
CREATE TRIGGER demo_enrollment_update BEFORE UPDATE ON dang_ky_hoc FOR EACH ROW
BEGIN
 DECLARE ds VARCHAR(36); DECLARE dc VARCHAR(36); DECLARE dk VARCHAR(36);
 SET ds=(SELECT dataset_id FROM demo_member WHERE entity_type='STUDENT' AND entity_id=NEW.student_id);
 SET dc=(SELECT dataset_id FROM demo_member WHERE entity_type='CLASS' AND entity_id=NEW.class_id);
 SET dk=(SELECT dataset_id FROM demo_member WHERE entity_type='COURSE' AND entity_id=COALESCE(NEW.course_id,(SELECT c.course_id FROM lop_hoc c WHERE c.id=NEW.class_id)));
 IF NOT(ds <=> dk) OR (NEW.class_id IS NOT NULL AND NOT(ds <=> dc)) THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Demo and real enrollments must remain isolated';
 END IF;
END$$
DELIMITER ;
