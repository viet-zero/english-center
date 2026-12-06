ALTER TABLE khoa_hoc
    ADD COLUMN course_code VARCHAR(30) NULL,
    ADD COLUMN duration_hours INT NULL CHECK (duration_hours > 0),
    ADD COLUMN entry_score DECIMAL(4,2) NULL CHECK (entry_score BETWEEN 0 AND 10),
    ADD COLUMN pass_score DECIMAL(4,2) NULL CHECK (pass_score BETWEEN 0 AND 10),
    ADD UNIQUE KEY uq_course_code (course_code);
