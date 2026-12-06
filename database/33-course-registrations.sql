ALTER TABLE dang_ky_hoc_phan
    MODIFY class_id VARCHAR(36) NULL,
    ADD COLUMN course_id VARCHAR(36) NULL,
    ADD COLUMN preferred_sessions TINYINT NULL CHECK (preferred_sessions BETWEEN 1 AND 7),
    ADD CONSTRAINT fk_enrollment_course FOREIGN KEY (course_id) REFERENCES khoa_hoc(id),
    ADD CONSTRAINT chk_enrollment_class_or_course CHECK (class_id IS NOT NULL OR course_id IS NOT NULL);

ALTER TABLE don_thanh_toan
    MODIFY class_id VARCHAR(36) NULL,
    ADD COLUMN course_id VARCHAR(36) NULL,
    ADD CONSTRAINT fk_payment_order_course FOREIGN KEY (course_id) REFERENCES khoa_hoc(id),
    ADD CONSTRAINT chk_payment_order_class_or_counter_course
        CHECK (class_id IS NOT NULL OR (provider='COUNTER' AND course_id IS NOT NULL));
