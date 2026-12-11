-- Mã đơn hiển thị; khóa số nội bộ tiếp tục dùng để đối soát SePay.
CREATE TABLE IF NOT EXISTS ma_don_hien_thi (
  display_number BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  order_code BIGINT NOT NULL UNIQUE,
  CONSTRAINT fk_ma_don_hien_thi_order FOREIGN KEY (order_code) REFERENCES don_thanh_toan(order_code)
) ENGINE=InnoDB;
