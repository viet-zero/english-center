ALTER TABLE nhan_vien ADD COLUMN qualifications VARCHAR(255) NULL;

CREATE TABLE ca_lam_viec_hang_tuan (
    id VARCHAR(36) PRIMARY KEY,
    employee_id VARCHAR(36) NOT NULL,
    weekday TINYINT NOT NULL CHECK (weekday BETWEEN 0 AND 6),
    effective_from DATE NOT NULL,
    starts TIME NOT NULL,
    ends TIME NOT NULL,
    note VARCHAR(150),
    CONSTRAINT fk_weekly_shift_employee FOREIGN KEY (employee_id) REFERENCES nhan_vien(id),
    CHECK (ends > starts),
    INDEX idx_weekly_shift_employee (employee_id, weekday, effective_from)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE ma_giam_gia
    MODIFY course_id VARCHAR(36) NULL,
    MODIFY max_uses INT NULL DEFAULT 1,
    ADD COLUMN all_courses BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE ma_giam_gia_khoa_hoc (
    coupon_id VARCHAR(36) NOT NULL,
    course_id VARCHAR(36) NOT NULL,
    PRIMARY KEY (coupon_id, course_id),
    FOREIGN KEY (coupon_id) REFERENCES ma_giam_gia(id) ON DELETE CASCADE,
    FOREIGN KEY (course_id) REFERENCES khoa_hoc(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
