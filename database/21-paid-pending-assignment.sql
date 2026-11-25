-- class_id remains the preferred class until registration becomes CONFIRMED.
ALTER TABLE dang_ky_hoc_phan
    DROP CHECK chk_enrollment_status,
    MODIFY status VARCHAR(30) NOT NULL DEFAULT 'CONFIRMED',
    ADD CONSTRAINT chk_enrollment_status CHECK
        (status IN ('PENDING_PAYMENT','PAID_PENDING_ASSIGNMENT','CONFIRMED','CANCELLED',
                    'COMPLETED','ON_HOLD','FAILED'));

ALTER TABLE don_thanh_toan MODIFY status VARCHAR(30) NOT NULL DEFAULT 'PENDING';
