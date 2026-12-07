ALTER TABLE dang_ky_hoc_phan ADD COLUMN preference_note VARCHAR(500) NULL;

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
