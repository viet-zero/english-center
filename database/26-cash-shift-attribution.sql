ALTER TABLE don_thanh_toan
    ADD COLUMN created_by_staff_id VARCHAR(36) NULL,
    ADD CONSTRAINT fk_cash_order_creator FOREIGN KEY (created_by_staff_id) REFERENCES nhan_vien(id),
    ADD INDEX idx_cash_order_creator (provider, status, created_at);

CREATE TABLE ma_ca_thu_tien (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY
);

ALTER TABLE ca_thu_tien ADD COLUMN shift_code VARCHAR(50) NULL UNIQUE;
