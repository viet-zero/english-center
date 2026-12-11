CREATE TABLE cash_handover_batch (
  batch_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  created_by VARCHAR(36) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  declared_total DECIMAL(15,2) NOT NULL,
  actual_received_total DECIMAL(15,2) DEFAULT NULL,
  discrepancy_reason VARCHAR(1000) DEFAULT NULL,
  confirmed_by VARCHAR(36) DEFAULT NULL,
  confirmed_at DATETIME DEFAULT NULL,
  legacy_order_code BIGINT DEFAULT NULL,
  UNIQUE KEY uq_cash_batch_legacy_order (legacy_order_code),
  CONSTRAINT fk_cash_batch_creator FOREIGN KEY (created_by) REFERENCES nhan_vien(id),
  CONSTRAINT fk_cash_batch_confirmer FOREIGN KEY (confirmed_by) REFERENCES nhan_vien(id),
  CONSTRAINT chk_cash_batch_status CHECK (status IN ('PENDING','CONFIRMED')),
  CONSTRAINT chk_cash_batch_amounts CHECK (declared_total >= 0 AND (actual_received_total IS NULL OR actual_received_total >= 0)),
  CONSTRAINT chk_cash_batch_confirmation CHECK ((status='PENDING' AND confirmed_by IS NULL AND confirmed_at IS NULL AND actual_received_total IS NULL)
      OR (status='CONFIRMED' AND confirmed_by IS NOT NULL AND confirmed_at IS NOT NULL AND actual_received_total IS NOT NULL))
) ENGINE=InnoDB;

CREATE TABLE cash_handover_batch_item (
  batch_id BIGINT NOT NULL,
  order_code BIGINT NOT NULL,
  invoice_id VARCHAR(36) NOT NULL,
  amount DECIMAL(15,2) NOT NULL,
  PRIMARY KEY (batch_id, order_code),
  UNIQUE KEY uq_cash_batch_item_order (order_code),
  CONSTRAINT fk_cash_batch_item_batch FOREIGN KEY (batch_id) REFERENCES cash_handover_batch(batch_id),
  CONSTRAINT fk_cash_batch_item_order FOREIGN KEY (order_code) REFERENCES cash_handover(order_code),
  CONSTRAINT fk_cash_batch_item_invoice FOREIGN KEY (invoice_id) REFERENCES hoa_don(id),
  CONSTRAINT chk_cash_batch_item_amount CHECK (amount > 0)
) ENGINE=InnoDB;

-- The company cashbook records custody transfers separately from income receipts.
CREATE TABLE cash_handover_cashbook (
  entry_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  batch_id BIGINT NOT NULL,
  amount DECIMAL(15,2) NOT NULL,
  recorded_by VARCHAR(36) NOT NULL,
  recorded_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_cashbook_handover_batch (batch_id),
  CONSTRAINT fk_cashbook_handover_batch FOREIGN KEY (batch_id) REFERENCES cash_handover_batch(batch_id),
  CONSTRAINT fk_cashbook_recorder FOREIGN KEY (recorded_by) REFERENCES nhan_vien(id),
  CONSTRAINT chk_cashbook_handover_amount CHECK (amount >= 0)
) ENGINE=InnoDB;

-- Preserve eligible historic counter cash orders, but never import a VietQR/SePay order.
INSERT IGNORE INTO cash_handover(order_code)
SELECT o.order_code FROM don_thanh_toan o
WHERE o.provider='COUNTER' AND o.checkout_url IS NULL AND o.transfer_reported_at IS NULL
  AND NOT EXISTS (SELECT 1 FROM cash_handover c WHERE c.order_code=o.order_code)
  AND EXISTS (SELECT 1 FROM giao_dich g JOIN hoa_don h ON h.id=g.invoice_id
              WHERE g.invoice_id=o.invoice_id AND g.method='CASH' AND g.status='SUCCESS')
  ;

-- Restore the custody of historic cash receipts from their original receipt transaction.
UPDATE cash_handover c JOIN don_thanh_toan o ON o.order_code=c.order_code
JOIN giao_dich g ON g.invoice_id=o.invoice_id AND g.method='CASH' AND g.status='SUCCESS'
SET c.received_by=g.collected_by,c.received_at=g.paid_at
WHERE c.received_at IS NULL AND o.provider='COUNTER' AND o.checkout_url IS NULL AND g.collected_by IS NOT NULL;

-- Keep every original one-invoice handover while mirroring it into the new batch history.
INSERT INTO cash_handover_batch(created_by,created_at,status,declared_total,actual_received_total,
    discrepancy_reason,confirmed_by,confirmed_at,legacy_order_code)
SELECT c.received_by,c.received_at,'CONFIRMED',
       COALESCE((SELECT SUM(g.amount) FROM giao_dich g JOIN don_thanh_toan p ON p.invoice_id=g.invoice_id
                 WHERE p.order_code=c.order_code AND g.method='CASH' AND g.status='SUCCESS'),h.total_due),
       COALESCE((SELECT SUM(g.amount) FROM giao_dich g JOIN don_thanh_toan p ON p.invoice_id=g.invoice_id
                 WHERE p.order_code=c.order_code AND g.method='CASH' AND g.status='SUCCESS'),h.total_due),
       'Nhập từ lịch sử bàn giao cũ.',c.handed_to,c.handed_at,c.order_code
FROM cash_handover c JOIN don_thanh_toan o ON o.order_code=c.order_code
JOIN hoa_don h ON h.id=o.invoice_id
WHERE c.received_at IS NOT NULL AND c.handed_at IS NOT NULL AND c.received_by IS NOT NULL
  AND c.handed_to IS NOT NULL AND o.provider='COUNTER' AND o.checkout_url IS NULL;

INSERT IGNORE INTO cash_handover_batch_item(batch_id,order_code,invoice_id,amount)
SELECT b.batch_id,o.order_code,o.invoice_id,b.declared_total
FROM cash_handover_batch b JOIN don_thanh_toan o ON o.order_code=b.legacy_order_code
WHERE b.legacy_order_code IS NOT NULL;

INSERT IGNORE INTO cash_handover_cashbook(batch_id,amount,recorded_by,recorded_at)
SELECT b.batch_id,b.actual_received_total,b.confirmed_by,b.confirmed_at
FROM cash_handover_batch b WHERE b.legacy_order_code IS NOT NULL AND b.status='CONFIRMED';
