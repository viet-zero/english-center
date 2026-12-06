-- Existing orders keep their original deadlines and status.
ALTER TABLE don_thanh_toan
    ADD COLUMN checkout_expires_at DATETIME(6) NULL,
    ADD COLUMN transfer_reported_at DATETIME(6) NULL,
    ADD INDEX idx_checkout_expiry (status, checkout_expires_at);
