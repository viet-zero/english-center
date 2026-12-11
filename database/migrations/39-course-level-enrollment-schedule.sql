ALTER TABLE don_thanh_toan
    ADD COLUMN preferred_days VARCHAR(13) NULL AFTER preferred_shift;

ALTER TABLE don_thanh_toan
    DROP CHECK chk_payment_order_class_or_counter_course,
    ADD CONSTRAINT chk_payment_order_class_or_counter_course
        CHECK (class_id IS NOT NULL OR (course_id IS NOT NULL AND provider IN ('COUNTER','SEPAY')));
