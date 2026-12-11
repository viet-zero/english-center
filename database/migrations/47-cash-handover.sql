CREATE TABLE cash_handover (
 order_code BIGINT NOT NULL PRIMARY KEY,
 reported_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 received_by VARCHAR(36), received_at DATETIME,
 handed_to VARCHAR(36), handed_at DATETIME,
 FOREIGN KEY(order_code) REFERENCES don_thanh_toan(order_code),
 FOREIGN KEY(received_by) REFERENCES nhan_vien(id),
 FOREIGN KEY(handed_to) REFERENCES nhan_vien(id),
 CHECK ((received_by IS NULL AND received_at IS NULL) OR (received_by IS NOT NULL AND received_at IS NOT NULL)),
 CHECK ((handed_to IS NULL AND handed_at IS NULL) OR (handed_to IS NOT NULL AND handed_at IS NOT NULL AND received_by IS NOT NULL))
) ENGINE=InnoDB;
