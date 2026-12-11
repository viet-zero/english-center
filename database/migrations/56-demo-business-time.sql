-- No existing class, grade, payment or certificate is relabelled as demo.
CREATE TABLE IF NOT EXISTS demo_dataset (
 id VARCHAR(36) PRIMARY KEY, name VARCHAR(150) NOT NULL,
 created_by VARCHAR(36) NOT NULL, created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 FOREIGN KEY(created_by) REFERENCES nhan_vien(id)
);
CREATE TABLE IF NOT EXISTS demo_member (
 entity_type VARCHAR(16) NOT NULL, entity_id VARCHAR(36) NOT NULL, dataset_id VARCHAR(36) NOT NULL,
 PRIMARY KEY(entity_type,entity_id), KEY(dataset_id), FOREIGN KEY(dataset_id) REFERENCES demo_dataset(id),
 CHECK(entity_type IN ('ACCOUNT','STUDENT','EMPLOYEE','COURSE','CLASS','ROOM'))
);
CREATE TABLE IF NOT EXISTS demo_class_clock (
 class_id VARCHAR(36) PRIMARY KEY, dataset_id VARCHAR(36) NOT NULL,
 business_now DATETIME NOT NULL, stage VARCHAR(24) NOT NULL DEFAULT 'BEFORE', revision BIGINT NOT NULL DEFAULT 0,
 updated_by VARCHAR(36) NOT NULL, updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 FOREIGN KEY(class_id) REFERENCES lop_hoc(id), FOREIGN KEY(dataset_id) REFERENCES demo_dataset(id),
 FOREIGN KEY(updated_by) REFERENCES nhan_vien(id),
 CHECK(stage IN ('BEFORE','START','LEARNING','MIDPOINT','SCHEDULE_END','EXAMS_END'))
);
CREATE TABLE IF NOT EXISTS demo_stage_audit (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, class_id VARCHAR(36) NOT NULL, dataset_id VARCHAR(36) NOT NULL,
 previous_now DATETIME NOT NULL, business_now DATETIME NOT NULL, stage VARCHAR(24) NOT NULL,
 performed_by VARCHAR(36) NOT NULL, performed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 FOREIGN KEY(class_id) REFERENCES lop_hoc(id), FOREIGN KEY(dataset_id) REFERENCES demo_dataset(id),
 FOREIGN KEY(performed_by) REFERENCES nhan_vien(id)
);
CREATE OR REPLACE VIEW class_business_time AS
 SELECT c.id AS class_id,COALESCE(d.business_now,UTC_TIMESTAMP()+INTERVAL 7 HOUR) AS business_now,
        d.dataset_id,d.stage,d.revision
 FROM lop_hoc c LEFT JOIN demo_class_clock d ON d.class_id=c.id;
CREATE TABLE IF NOT EXISTS demo_payment_audit (
 order_code BIGINT PRIMARY KEY, performed_by VARCHAR(36) NOT NULL, reference VARCHAR(100) NOT NULL UNIQUE,
 performed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 FOREIGN KEY(order_code) REFERENCES don_thanh_toan(order_code), FOREIGN KEY(performed_by) REFERENCES nhan_vien(id)
);
CREATE OR REPLACE VIEW report_giao_dich AS
 SELECT g.* FROM giao_dich g JOIN hoa_don h ON h.id=g.invoice_id
 WHERE NOT EXISTS(SELECT 1 FROM demo_member d WHERE d.entity_type='STUDENT' AND d.entity_id=h.student_id)
 AND g.reference_code NOT LIKE 'SEPAY-DEMO-%' AND g.reference_code NOT LIKE 'DEMO-ADMIN-%';
CREATE OR REPLACE VIEW report_bien_nhan AS
 SELECT r.* FROM bien_nhan_thanh_toan r JOIN don_thanh_toan o ON o.order_code=r.order_code
 WHERE NOT EXISTS(SELECT 1 FROM demo_member d WHERE d.entity_type='STUDENT' AND d.entity_id=o.student_id)
 AND r.reference NOT LIKE 'SEPAY-DEMO-%' AND r.reference NOT LIKE 'DEMO-ADMIN-%';
CREATE OR REPLACE VIEW report_hoan_tien AS
 SELECT f.* FROM hoan_tien_demo f JOIN hoa_don h ON h.id=f.invoice_id
 WHERE NOT EXISTS(SELECT 1 FROM demo_member d WHERE d.entity_type='STUDENT' AND d.entity_id=h.student_id);
CREATE OR REPLACE VIEW report_sepay AS
 SELECT s.* FROM sepay_su_kien s WHERE s.reference NOT LIKE 'SEPAY-DEMO-%' AND s.reference NOT LIKE 'DEMO-ADMIN-%';

-- Reject mixed real/demo enrollment even through a different application path.
DROP TRIGGER IF EXISTS demo_enrollment_insert;
DROP TRIGGER IF EXISTS demo_enrollment_update;
DELIMITER $$
CREATE TRIGGER demo_enrollment_insert BEFORE INSERT ON dang_ky_hoc_phan FOR EACH ROW
BEGIN
 DECLARE ds VARCHAR(36); DECLARE dc VARCHAR(36); DECLARE dk VARCHAR(36); DECLARE course_key VARCHAR(36);
 SET ds=(SELECT dataset_id FROM demo_member WHERE entity_type='STUDENT' AND entity_id=NEW.student_id);
 SET dc=(SELECT dataset_id FROM demo_member WHERE entity_type='CLASS' AND entity_id=NEW.class_id);
 SET course_key=COALESCE(NEW.course_id,(SELECT m.course_id FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id WHERE c.id=NEW.class_id));
 SET dk=(SELECT dataset_id FROM demo_member WHERE entity_type='COURSE' AND entity_id=course_key);
 IF NOT(ds <=> dk) OR (NEW.class_id IS NOT NULL AND NOT(ds <=> dc)) THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Demo and real enrollments must remain isolated';
 END IF;
END$$
CREATE TRIGGER demo_enrollment_update BEFORE UPDATE ON dang_ky_hoc_phan FOR EACH ROW
BEGIN
 DECLARE ds VARCHAR(36); DECLARE dc VARCHAR(36); DECLARE dk VARCHAR(36); DECLARE course_key VARCHAR(36);
 SET ds=(SELECT dataset_id FROM demo_member WHERE entity_type='STUDENT' AND entity_id=NEW.student_id);
 SET dc=(SELECT dataset_id FROM demo_member WHERE entity_type='CLASS' AND entity_id=NEW.class_id);
 SET course_key=COALESCE(NEW.course_id,(SELECT m.course_id FROM lop_hoc c JOIN hoc_phan m ON m.id=c.module_id WHERE c.id=NEW.class_id));
 SET dk=(SELECT dataset_id FROM demo_member WHERE entity_type='COURSE' AND entity_id=course_key);
 IF NOT(ds <=> dk) OR (NEW.class_id IS NOT NULL AND NOT(ds <=> dc)) THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Demo and real enrollments must remain isolated';
 END IF;
END$$
DELIMITER ;
