ALTER TABLE yeu_cau_hoc_vien
    DROP CHECK yeu_cau_hoc_vien_chk_1,
    ADD CONSTRAINT chk_student_request_kind CHECK (kind IN ('CANCEL', 'HOLD', 'TRANSFER')),
    ADD COLUMN source_class_id VARCHAR(36),
    ADD COLUMN target_class_id VARCHAR(36),
    ADD CONSTRAINT fk_student_request_source FOREIGN KEY (source_class_id) REFERENCES lop_hoc(id),
    ADD CONSTRAINT fk_student_request_target FOREIGN KEY (target_class_id) REFERENCES lop_hoc(id);
