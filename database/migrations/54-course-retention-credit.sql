-- Course retention credit and resume policy. Apply only to a local/test database first.
CREATE TABLE IF NOT EXISTS cau_hinh_bao_luu (
  id TINYINT NOT NULL PRIMARY KEY,
  max_elapsed_percent TINYINT NOT NULL DEFAULT 50,
  validity_months SMALLINT NOT NULL DEFAULT 6,
  max_holds_per_enrollment TINYINT NOT NULL DEFAULT 1,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT chk_retention_policy_id CHECK (id=1),
  CONSTRAINT chk_retention_policy_values CHECK (max_elapsed_percent BETWEEN 1 AND 50 AND validity_months BETWEEN 1 AND 36 AND max_holds_per_enrollment=1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
INSERT IGNORE INTO cau_hinh_bao_luu(id,max_elapsed_percent,validity_months,max_holds_per_enrollment) VALUES (1,50,6,1);

CREATE TABLE IF NOT EXISTS gia_tri_bao_luu (
  id VARCHAR(36) NOT NULL PRIMARY KEY,
  source_enrollment_id VARCHAR(36) NOT NULL,
  source_request_id VARCHAR(36) NOT NULL,
  student_id VARCHAR(36) NOT NULL,
  original_paid DECIMAL(15,2) NOT NULL,
  original_value DECIMAL(15,2) NOT NULL,
  remaining_value DECIMAL(15,2) NOT NULL,
  expires_at DATETIME NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'AVAILABLE',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_retention_source_enrollment(source_enrollment_id),
  UNIQUE KEY uq_retention_source_request(source_request_id),
  KEY idx_retention_student_status(student_id,status,expires_at),
  CONSTRAINT fk_retention_enrollment FOREIGN KEY(source_enrollment_id) REFERENCES dang_ky_hoc_phan(id),
  CONSTRAINT fk_retention_request FOREIGN KEY(source_request_id) REFERENCES yeu_cau_hoc_vien(id),
  CONSTRAINT fk_retention_student FOREIGN KEY(student_id) REFERENCES hoc_vien(id),
  CONSTRAINT chk_retention_amounts CHECK(original_paid>=0 AND original_value>=0 AND remaining_value>=0 AND remaining_value<=original_value),
  CONSTRAINT chk_retention_status CHECK(status IN ('AVAILABLE','PARTIAL','EXHAUSTED','EXPIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Preserve the value of previously approved holds when upgrading an existing environment.
UPDATE yeu_cau_hoc_vien r JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id
SET r.source_class_id=e.class_id WHERE r.kind='HOLD' AND r.status='APPROVED' AND r.source_class_id IS NULL;
INSERT IGNORE INTO gia_tri_bao_luu
  (id,source_enrollment_id,source_request_id,student_id,original_paid,original_value,remaining_value,expires_at,status,created_at)
SELECT UUID(),r.enrollment_id,r.id,e.student_id,COALESCE(r.paid_amount,0),COALESCE(r.remaining_value,0),
       COALESCE(r.remaining_value,0),DATE_ADD(COALESCE(r.reviewed_at,r.created_at),INTERVAL 6 MONTH),
       CASE WHEN DATE_ADD(COALESCE(r.reviewed_at,r.created_at),INTERVAL 6 MONTH)<=CURRENT_TIMESTAMP THEN 'EXPIRED' ELSE 'AVAILABLE' END,
       COALESCE(r.reviewed_at,r.created_at)
FROM yeu_cau_hoc_vien r JOIN dang_ky_hoc_phan e ON e.id=r.enrollment_id
WHERE r.kind='HOLD' AND r.status='APPROVED' AND r.remaining_value>0;
UPDATE dang_ky_hoc_phan e JOIN yeu_cau_hoc_vien r ON r.enrollment_id=e.id
SET e.class_id=NULL WHERE r.kind='HOLD' AND r.status='APPROVED';
UPDATE don_thanh_toan o JOIN chi_tiet_hoa_don d ON d.invoice_id=o.invoice_id
JOIN yeu_cau_hoc_vien r ON r.enrollment_id=d.enrollment_id
SET o.class_id=NULL,o.status='CANCELLED'
WHERE r.kind='HOLD' AND r.status='APPROVED' AND o.status='ENROLLED';

ALTER TABLE yeu_cau_hoc_vien
  MODIFY kind VARCHAR(10) NOT NULL,
  ADD COLUMN retention_id VARCHAR(36) NULL,
  ADD COLUMN target_course_id VARCHAR(36) NULL,
  ADD KEY idx_student_request_retention(retention_id),
  ADD KEY idx_student_request_target_course(target_course_id);
ALTER TABLE yeu_cau_hoc_vien DROP CHECK chk_student_request_kind;
ALTER TABLE yeu_cau_hoc_vien ADD CONSTRAINT chk_student_request_kind CHECK(kind IN ('CANCEL','HOLD','TRANSFER','RESUME'));
ALTER TABLE yeu_cau_hoc_vien
  ADD CONSTRAINT fk_student_request_retention FOREIGN KEY(retention_id) REFERENCES gia_tri_bao_luu(id),
  ADD CONSTRAINT fk_student_request_course FOREIGN KEY(target_course_id) REFERENCES khoa_hoc(id);

ALTER TABLE hoa_don ADD COLUMN retention_credit_applied DECIMAL(15,2) NOT NULL DEFAULT 0.00;
ALTER TABLE hoa_don DROP CHECK hoa_don_chk_1;
ALTER TABLE hoa_don ADD CONSTRAINT hoa_don_chk_1 CHECK(discount>=0 AND retention_credit_applied>=0);
ALTER TABLE chi_tiet_hoa_don ADD COLUMN retention_credit_applied DECIMAL(15,2) NOT NULL DEFAULT 0.00;
ALTER TABLE chi_tiet_hoa_don DROP CHECK chi_tiet_hoa_don_chk_2;
ALTER TABLE chi_tiet_hoa_don DROP CHECK chi_tiet_hoa_don_chk_3;
ALTER TABLE chi_tiet_hoa_don ADD CONSTRAINT chi_tiet_hoa_don_chk_2 CHECK(discount>=0 AND retention_credit_applied>=0 AND discount+retention_credit_applied<=amount);
ALTER TABLE chi_tiet_hoa_don ADD CONSTRAINT chi_tiet_hoa_don_chk_3 CHECK(total=amount-discount-retention_credit_applied);
ALTER TABLE don_thanh_toan ADD COLUMN retention_credit_applied INT NOT NULL DEFAULT 0;
ALTER TABLE don_thanh_toan DROP CHECK don_thanh_toan_chk_1;
ALTER TABLE don_thanh_toan ADD CONSTRAINT don_thanh_toan_chk_1 CHECK(amount>=0 AND discount_amount>=0 AND retention_credit_applied>=0 AND tuition_amount>=discount_amount+retention_credit_applied AND amount=tuition_amount-discount_amount-retention_credit_applied);

CREATE TABLE IF NOT EXISTS su_dung_bao_luu (
  id VARCHAR(36) NOT NULL PRIMARY KEY,
  retention_id VARCHAR(36) NOT NULL,
  request_id VARCHAR(36) NOT NULL,
  target_enrollment_id VARCHAR(36) NOT NULL,
  target_invoice_id VARCHAR(36) NOT NULL,
  amount DECIMAL(15,2) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_retention_use_request(request_id),
  UNIQUE KEY uq_retention_use_enrollment(target_enrollment_id),
  KEY idx_retention_use_account(retention_id,created_at),
  CONSTRAINT fk_retention_use_account FOREIGN KEY(retention_id) REFERENCES gia_tri_bao_luu(id),
  CONSTRAINT fk_retention_use_request FOREIGN KEY(request_id) REFERENCES yeu_cau_hoc_vien(id),
  CONSTRAINT fk_retention_use_enrollment FOREIGN KEY(target_enrollment_id) REFERENCES dang_ky_hoc_phan(id),
  CONSTRAINT fk_retention_use_invoice FOREIGN KEY(target_invoice_id) REFERENCES hoa_don(id),
  CONSTRAINT chk_retention_use_amount CHECK(amount>0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
