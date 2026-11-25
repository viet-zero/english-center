CREATE TABLE ma_nhan_vien_tu_tang (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY
) AUTO_INCREMENT=100000;

CREATE TABLE ca_lam_viec (
    id VARCHAR(36) PRIMARY KEY,
    employee_id VARCHAR(36) NOT NULL,
    work_day DATE NOT NULL,
    starts TIME NOT NULL,
    ends TIME NOT NULL,
    note VARCHAR(150),
    FOREIGN KEY(employee_id) REFERENCES nhan_vien(id),
    UNIQUE(employee_id,work_day,starts),
    INDEX(work_day),
    CHECK (ends>starts)
);

ALTER TABLE don_thanh_toan ADD COLUMN preferred_shift VARCHAR(10)
  CHECK (preferred_shift IN ('MORNING','AFTERNOON','EVENING'));
ALTER TABLE dang_ky_hoc_phan ADD COLUMN preferred_shift VARCHAR(10)
  CHECK (preferred_shift IN ('MORNING','AFTERNOON','EVENING'));

-- Chỉ gán số giả cho hồ sơ mẫu đã biết nếu chưa khai báo số.
UPDATE nguoi_dung
SET phone=CASE id
  WHEN 'demo-user-admin' THEN '000000001'
  WHEN 'demo-user-training' THEN '000000002'
  WHEN 'demo-user-accountant' THEN '000000003'
  WHEN 'demo-user-student' THEN '000000004'
  WHEN 'demo-user-teacher' THEN '000000005'
  WHEN 'demo-user-racer' THEN '000000006'
  WHEN 'demo-user-admin-test' THEN '000000000'
  WHEN 'sc-training' THEN '000000012'
  WHEN 'sc-cashier' THEN '000000013'
  WHEN 'sc-quan' THEN '000000014'
END
WHERE phone IS NULL AND id IN ('demo-user-admin','demo-user-training','demo-user-accountant',
  'demo-user-student','demo-user-teacher','demo-user-racer','demo-user-admin-test','sc-training','sc-cashier','sc-quan');

UPDATE nguoi_dung SET full_name='Đặng Minh Việt'
WHERE id='demo-user-student' AND full_name='Hoc vien Demo';
UPDATE nguoi_dung SET full_name='Trần Khánh Vy'
WHERE id='demo-user-racer' AND full_name='Hoc vien Demo 2';
