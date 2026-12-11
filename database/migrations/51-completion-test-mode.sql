CREATE TABLE completion_test_mode (
    id TINYINT UNSIGNED NOT NULL PRIMARY KEY,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by VARCHAR(36) NULL,
    CONSTRAINT chk_completion_test_mode_singleton CHECK (id = 1),
    CONSTRAINT fk_completion_test_mode_employee FOREIGN KEY (updated_by) REFERENCES nhan_vien(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO completion_test_mode (id, enabled) VALUES (1, FALSE);
