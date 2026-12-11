CREATE TABLE IF NOT EXISTS deferred_course_order (
  order_code BIGINT NOT NULL,
  prerequisite_course_id VARCHAR(36) NOT NULL,
  PRIMARY KEY (order_code, prerequisite_course_id),
  FOREIGN KEY (order_code) REFERENCES don_thanh_toan(order_code) ON DELETE CASCADE
) ENGINE=InnoDB;
