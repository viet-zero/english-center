ALTER TABLE bien_nhan_thanh_toan
    ADD adjustment_refund DECIMAL(15,2) NOT NULL DEFAULT 0 CHECK (adjustment_refund >= 0),
    ADD adjustment_refund_reference VARCHAR(100) NULL,
    ADD UNIQUE KEY uq_review_adjustment_refund_reference (adjustment_refund_reference);
