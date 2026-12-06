ALTER TABLE ma_giam_gia
    ADD COLUMN discount_type ENUM('FIXED_AMOUNT','PERCENTAGE') NOT NULL DEFAULT 'FIXED_AMOUNT',
    ADD COLUMN max_discount INT NULL,
    ADD CONSTRAINT chk_coupon_discount_terms CHECK (
        (discount_type = 'FIXED_AMOUNT' AND max_discount IS NULL) OR
        (discount_type = 'PERCENTAGE' AND amount BETWEEN 1 AND 100 AND (max_discount IS NULL OR max_discount > 0))
    );
